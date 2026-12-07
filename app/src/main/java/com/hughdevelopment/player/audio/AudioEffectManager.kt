package com.hughdevelopment.player.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Visualizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.hughdevelopment.player.data.settings.EqualizerPreset
import com.hughdevelopment.player.data.settings.SettingsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot

/**
 * Manages native Android hardware audio effects (Equalizer and BassBoost)
 * coupled to the active playback audioSessionId.
 *
 * Implements R1 requirements:
 * - 5 parametric frequency bands (~60Hz, ~230Hz, ~910Hz, ~3.6kHz, ~14kHz)
 * - Safe millibel clamping between [-1500, 1500] and hardware bandLevelRange
 * - BassBoost strength 0 to 1000
 * - Anti-pop smoothing: applies settings before enabling, caches states, avoids redundant HAL calls
 * - Seamless integration with PlayerSettings persistence and MusicPlayerController flows
 */
class AudioEffectManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val settingsManager = SettingsManager.getInstance(appContext)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var visualizer: Visualizer? = null
    private var activeSessionId: Int = 0

    // Reactive StateFlows
    private val _isEnabled = MutableStateFlow(false)
    val isEnabled = _isEnabled.asStateFlow()

    private val _currentPreset = MutableStateFlow(EqualizerPreset.FLAT)
    val currentPreset = _currentPreset.asStateFlow()

    private val _bandLevels = MutableStateFlow(EqualizerPreset.FLAT.bandLevels)
    val bandLevels = _bandLevels.asStateFlow()

    private val _bassBoostStrength = MutableStateFlow(0)
    val bassBoostStrength = _bassBoostStrength.asStateFlow()

    private val _centerFrequencies = MutableStateFlow(DEFAULT_CENTER_FREQS)
    val centerFrequencies = _centerFrequencies.asStateFlow()

    private val _bandLevelRange = MutableStateFlow(DEFAULT_MIN_MB..DEFAULT_MAX_MB)
    val bandLevelRange = _bandLevelRange.asStateFlow()

    private val _isSupported = MutableStateFlow(true)
    val isSupported = _isSupported.asStateFlow()

    // Real Hardware FFT DSP Spectrum Data Flow
    private val _fftBands = MutableStateFlow<List<Float>>(emptyList())
    val fftBands = _fftBands.asStateFlow()

    private val smoothedFftBands = FloatArray(NUM_FFT_BANDS) { 0f }

    init {
        // Initialize state from persisted settings
        val initialSettings = settingsManager.settings.value
        _isEnabled.value = initialSettings.equalizerEnabled
        _currentPreset.value = initialSettings.equalizerPreset
        _bandLevels.value = initialSettings.equalizerBandLevels
        _bassBoostStrength.value = initialSettings.bassBoostStrength
    }

    /**
     * Binds native AudioFx instances to the player's active audioSessionId.
     * Prevents audio pops by configuring band levels and bass boost prior to enabling.
     */
    @Synchronized
    fun bindAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) {
            Log.d(TAG, "Skipping invalid audioSessionId: $audioSessionId")
            return
        }

        if (audioSessionId == activeSessionId && equalizer != null && bassBoost != null) {
            Log.d(TAG, "Audio session $audioSessionId already bound.")
            return
        }

        Log.i(TAG, "Binding audio effects to audioSessionId: $audioSessionId")
        releaseEffects()
        activeSessionId = audioSessionId

        try {
            // Instantiate Equalizer with priority 0 (standard app priority)
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq

            // Query hardware range and center frequencies
            try {
                val range = eq.bandLevelRange
                if (range != null && range.size >= 2) {
                    val minMb = range[0].toInt().coerceAtLeast(DEFAULT_MIN_MB)
                    val maxMb = range[1].toInt().coerceAtMost(DEFAULT_MAX_MB)
                    _bandLevelRange.value = minMb..maxMb
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not query bandLevelRange, using defaults", e)
            }

            try {
                val numBands = eq.numberOfBands.toInt()
                val freqs = mutableListOf<Int>()
                for (b in 0 until minOf(5, numBands)) {
                    val centerFreqHz = eq.getCenterFreq(b.toShort()) / 1000
                    freqs.add(centerFreqHz)
                }
                while (freqs.size < 5) {
                    freqs.add(DEFAULT_CENTER_FREQS[freqs.size])
                }
                _centerFrequencies.value = freqs
            } catch (e: Exception) {
                Log.w(TAG, "Could not query center frequencies, using defaults", e)
                _centerFrequencies.value = DEFAULT_CENTER_FREQS
            }

            // Apply current band levels smoothly before enabling to prevent acoustic pops
            val currentLevels = _bandLevels.value
            applyBandLevelsInternal(eq, currentLevels)

            // Instantiate BassBoost
            val bb = BassBoost(0, audioSessionId)
            bassBoost = bb
            val currentBass = _bassBoostStrength.value
            applyBassBoostInternal(bb, currentBass)

            // Enable effects according to active state
            val shouldEnable = _isEnabled.value
            eq.enabled = shouldEnable
            bb.enabled = shouldEnable && currentBass > 0

            _isSupported.value = true
            Log.i(TAG, "Audio effects bound successfully to session $audioSessionId (enabled=$shouldEnable)")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to initialize native audiofx for session $audioSessionId", e)
            _isSupported.value = false
            releaseEffects()
        }

        // Bind native FFT Visualizer independently so it works even if Equalizer/BassBoost are unsupported
        attachVisualizer(audioSessionId)
    }

    /**
     * Re-attempts attaching the hardware FFT Visualizer to the active session
     * (e.g. immediately after RECORD_AUDIO runtime permission is granted).
     */
    @Synchronized
    fun refreshVisualizer() {
        if (activeSessionId > 0 && visualizer == null) {
            attachVisualizer(activeSessionId)
        }
    }

    /**
     * Attaches the native android.media.audiofx.Visualizer to capture real hardware FFT data.
     * Gracefully falls back when RECORD_AUDIO permission is not granted or hardware is unsupported.
     */
    private fun attachVisualizer(audioSessionId: Int) {
        if (audioSessionId <= 0) return

        val hasPermission = try {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }

        if (!hasPermission) {
            Log.d(TAG, "RECORD_AUDIO permission not granted; Visualizer will use smooth procedural fallback")
            _fftBands.value = emptyList()
            return
        }

        try {
            val vis = Visualizer(audioSessionId)
            val range = Visualizer.getCaptureSizeRange()
            val captureSize = if (range != null && range.size >= 2) {
                256.coerceIn(range[0], range[1])
            } else {
                128
            }
            vis.captureSize = captureSize
            vis.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    processFftData(fft)
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true)
            vis.enabled = true
            visualizer = vis
            Log.i(TAG, "Native Hardware FFT Visualizer bound to session $audioSessionId (captureSize=$captureSize)")
        } catch (e: Throwable) {
            Log.w(TAG, "Hardware Visualizer initialization error, smooth procedural fallback active", e)
            visualizer = null
            _fftBands.value = emptyList()
        }
    }

    /**
     * Transforms raw native Android FFT byte output into 28 smoothed frequency bands
     * categorized across Bass/Graves (~20-250Hz), Mids/Médios (~250-4000Hz), and Treble/Agudos (~4000-16000Hz).
     */
    private fun processFftData(fft: ByteArray?) {
        val result = computeFftBands(fft, smoothedFftBands)
        _fftBands.value = result
    }

    /**
     * Unbinds active audio session without clearing user configuration state.
     */
    @Synchronized
    fun unbindAudioSession() {
        Log.i(TAG, "Unbinding audio session $activeSessionId")
        releaseEffects()
        activeSessionId = 0
    }

    /**
     * Enables or disables the DSP equalizer and bass boost.
     */
    @Synchronized
    fun setEnabled(enabled: Boolean) {
        if (_isEnabled.value == enabled) return
        _isEnabled.value = enabled
        settingsManager.setEqualizerEnabled(enabled)

        try {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled && _bassBoostStrength.value > 0
        } catch (e: Throwable) {
            Log.e(TAG, "Error setting effect enabled: $enabled", e)
        }
    }

    /**
     * Applies a tactile preset (Flat, Vocal Clarity, Sub-Bass Brutalist, Acoustic Worship, Podcast Enhancer, Custom).
     */
    @Synchronized
    fun setPreset(preset: EqualizerPreset) {
        _currentPreset.value = preset
        settingsManager.setEqualizerPreset(preset)

        if (preset != EqualizerPreset.CUSTOM) {
            _bandLevels.value = preset.bandLevels
            _bassBoostStrength.value = preset.bassBoost

            equalizer?.let { eq ->
                applyBandLevelsInternal(eq, preset.bandLevels)
            }

            bassBoost?.let { bb ->
                applyBassBoostInternal(bb, preset.bassBoost)
                if (_isEnabled.value) {
                    try {
                        bb.enabled = preset.bassBoost > 0
                    } catch (e: Throwable) {
                        Log.e(TAG, "Error enabling bass boost for preset ${preset.id}", e)
                    }
                }
            }
        }
    }

    /**
     * Updates an individual band level (index 0..4) in millibels [-1500, 1500].
     * Marks the active preset as CUSTOM.
     */
    @Synchronized
    fun setBandLevel(bandIndex: Int, levelMillibels: Int) {
        if (bandIndex !in 0..4) return
        val current = _bandLevels.value.toMutableList()
        val clamped = clampMillibels(levelMillibels)
        if (current[bandIndex] == clamped && _currentPreset.value == EqualizerPreset.CUSTOM) return

        current[bandIndex] = clamped
        _bandLevels.value = current
        _currentPreset.value = EqualizerPreset.CUSTOM
        settingsManager.setEqualizerBandLevel(bandIndex, clamped)

        equalizer?.let { eq ->
            try {
                val numBands = eq.numberOfBands.toInt()
                if (bandIndex < numBands) {
                    eq.setBandLevel(bandIndex.toShort(), clamped.toShort())
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Error setting band $bandIndex to $clamped mB", e)
            }
        }
    }

    /**
     * Updates all 5 band levels simultaneously in millibels.
     * Marks preset as CUSTOM.
     */
    @Synchronized
    fun setBandLevels(levels: List<Int>) {
        if (levels.size != 5) return
        val clamped = levels.map { clampMillibels(it) }
        _bandLevels.value = clamped
        _currentPreset.value = EqualizerPreset.CUSTOM
        settingsManager.setEqualizerBandLevels(clamped)

        equalizer?.let { eq ->
            applyBandLevelsInternal(eq, clamped)
        }
    }

    /**
     * Updates BassBoost strength (0 to 1000).
     */
    @Synchronized
    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        if (_bassBoostStrength.value == clamped) return
        _bassBoostStrength.value = clamped
        settingsManager.setBassBoostStrength(clamped)

        bassBoost?.let { bb ->
            applyBassBoostInternal(bb, clamped)
            if (_isEnabled.value) {
                try {
                    bb.enabled = clamped > 0
                } catch (e: Throwable) {
                    Log.e(TAG, "Error updating bass boost enabled state", e)
                }
            }
        }
    }

    /**
     * Internal helper to apply band levels to an Equalizer instance safely.
     */
    private fun applyBandLevelsInternal(eq: Equalizer, levels: List<Int>) {
        try {
            val numBands = eq.numberOfBands.toInt()
            for (i in 0 until minOf(levels.size, numBands)) {
                val clamped = clampMillibels(levels[i])
                eq.setBandLevel(i.toShort(), clamped.toShort())
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Error applying band levels internally", e)
        }
    }

    /**
     * Internal helper to apply BassBoost strength safely.
     */
    private fun applyBassBoostInternal(bb: BassBoost, strength: Int) {
        try {
            if (bb.strengthSupported) {
                val clamped = strength.coerceIn(0, 1000).toShort()
                bb.setStrength(clamped)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Error applying bass boost internally", e)
        }
    }

    /**
     * Safely clamps millibel values within hardware capability and [-1500, 1500].
     */
    private fun clampMillibels(value: Int): Int {
        val range = _bandLevelRange.value
        return value.coerceIn(range.first, range.last).coerceIn(DEFAULT_MIN_MB, DEFAULT_MAX_MB)
    }

    /**
     * Releases active hardware AudioFx instances cleanly.
     */
    private fun releaseEffects() {
        try {
            equalizer?.enabled = false
            equalizer?.release()
        } catch (e: Throwable) {
            Log.w(TAG, "Error releasing equalizer", e)
        } finally {
            equalizer = null
        }

        try {
            bassBoost?.enabled = false
            bassBoost?.release()
        } catch (e: Throwable) {
            Log.w(TAG, "Error releasing bassBoost", e)
        } finally {
            bassBoost = null
        }

        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (e: Throwable) {
            Log.w(TAG, "Error releasing visualizer", e)
        } finally {
            visualizer = null
            _fftBands.value = emptyList()
        }
    }

    /**
     * Full teardown of AudioEffectManager resources.
     */
    @Synchronized
    fun release() {
        releaseEffects()
        activeSessionId = 0
    }

    companion object {
        private const val TAG = "AudioEffectManager"

        const val DEFAULT_MIN_MB = -1500
        const val DEFAULT_MAX_MB = 1500
        const val NUM_FFT_BANDS = 28

        /**
         * Pure DSP helper converting raw Android Visualizer FFT bytes into 28 perceptually weighted
         * frequency bands in [0f, 1f] (Bass -> Mids -> Treble), with optional attack/decay smoothing.
         */
        fun computeFftBands(fft: ByteArray?, smoothedState: FloatArray? = null): List<Float> {
            if (fft == null || fft.isEmpty()) return emptyList()

            val n = fft.size
            val halfN = n / 2
            if (halfN <= 0) return emptyList()

            val magnitudes = FloatArray(halfN)
            magnitudes[0] = Math.abs(fft[0].toInt()).toFloat()
            if (halfN > 1) {
                magnitudes[halfN - 1] = Math.abs(fft[1].toInt()).toFloat()
            }
            for (k in 1 until halfN - 1) {
                val r = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                magnitudes[k] = hypot(r, im)
            }

            val bandMagnitudes = FloatArray(NUM_FFT_BANDS)
            for (i in 0 until NUM_FFT_BANDS) {
                val startRatio = Math.pow(i.toDouble() / NUM_FFT_BANDS, 1.8)
                val endRatio = Math.pow((i + 1).toDouble() / NUM_FFT_BANDS, 1.8)
                val startBin = (startRatio * (halfN - 1)).toInt().coerceIn(0, halfN - 1)
                val endBin = (endRatio * (halfN - 1)).toInt().coerceIn(startBin, halfN - 1)

                var sum = 0f
                var count = 0
                for (b in startBin..endBin) {
                    sum += magnitudes[b]
                    count++
                }
                val avg = if (count > 0) sum / count else magnitudes[startBin]
                val freqWeight = 1.0f + (i.toFloat() / NUM_FFT_BANDS) * 0.85f
                bandMagnitudes[i] = ((avg * freqWeight) / 55f).coerceIn(0f, 1f)
            }

            if (smoothedState != null && smoothedState.size == NUM_FFT_BANDS) {
                for (i in 0 until NUM_FFT_BANDS) {
                    val target = bandMagnitudes[i]
                    smoothedState[i] = if (target > smoothedState[i]) {
                        target * 0.70f + smoothedState[i] * 0.30f
                    } else {
                        smoothedState[i] * 0.82f + target * 0.18f
                    }
                }
                return smoothedState.toList()
            }

            return bandMagnitudes.toList()
        }

        // Standard 5-band approximate center frequencies in Hz
        val DEFAULT_CENTER_FREQS = listOf(60, 230, 910, 3600, 14000)

        @Volatile
        private var instance: AudioEffectManager? = null

        fun getInstance(context: Context): AudioEffectManager {
            return instance ?: synchronized(this) {
                instance ?: AudioEffectManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
