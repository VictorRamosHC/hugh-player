package com.hughdevelopment.player.service

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.hughdevelopment.player.audio.AudioEffectManager
import com.hughdevelopment.player.data.model.Song
import com.hughdevelopment.player.data.settings.EqualizerPreset
import com.hughdevelopment.player.data.settings.SettingsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MusicPlayerController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onSongStarted: (Song) -> Unit,
    private val onSongProgressLogged: (Song, Long) -> Unit
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var fadeManager: AudioFadeManager? = null

    val audioEffectManager = AudioEffectManager.getInstance(context)

    var isFadeEnabled: Boolean = true
    var fadeDurationMs: Long = 800L

    private fun getEffectiveFadeDuration(): Long = if (isFadeEnabled) fadeDurationMs else 0L

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs = _playbackPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs = _durationMs.asStateFlow()

    private val _playlist = MutableStateFlow<List<Song>>(emptyList())
    val playlist = _playlist.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)

    // Reactive upcoming playback queue (Spotify-style)
    val queue: StateFlow<List<Song>> = combine(_playlist, _currentSong, _currentIndex) { playlist, current, currentIdx ->
        if (current == null) playlist
        else {
            val idx = if (currentIdx in playlist.indices && playlist[currentIdx].id == current.id) {
                currentIdx
            } else {
                playlist.indexOfFirst { it.id == current.id }
            }
            if (idx >= 0 && idx + 1 < playlist.size) {
                playlist.subList(idx + 1, playlist.size)
            } else {
                emptyList()
            }
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled = _isShuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode = _repeatMode.asStateFlow()

    // --- Audio DSP Equalizer & BassBoost Flows ---
    val equalizerEnabled: StateFlow<Boolean> = audioEffectManager.isEnabled
    val equalizerPreset: StateFlow<EqualizerPreset> = audioEffectManager.currentPreset
    val equalizerBandLevels: StateFlow<List<Int>> = audioEffectManager.bandLevels
    val bassBoostStrength: StateFlow<Int> = audioEffectManager.bassBoostStrength
    val equalizerCenterFrequencies: StateFlow<List<Int>> = audioEffectManager.centerFrequencies
    val equalizerBandLevelRange: StateFlow<IntRange> = audioEffectManager.bandLevelRange
    val isAudioEffectSupported: StateFlow<Boolean> = audioEffectManager.isSupported
    val fftBands: StateFlow<List<Float>> = audioEffectManager.fftBands

    private var progressTrackingJob: Job? = null
    private var secondsAccumulatedForCurrentSong = 0L
    private var isPlayIntended = false

    fun initialize() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicPlaybackService::class.java)
        )

        if (MusicPlaybackService.activeAudioSessionId > 0) {
            audioEffectManager.bindAudioSession(MusicPlaybackService.activeAudioSessionId)
        }

        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                mediaController = controllerFuture?.get()?.apply {
                    fadeManager = AudioFadeManager(scope, this)
                    addListener(playerListener)
                    _isShuffleEnabled.value = shuffleModeEnabled
                    _repeatMode.value = repeatMode
                    _isPlaying.value = isPlaying
                    _currentIndex.value = currentMediaItemIndex
                    currentMediaItem?.mediaId?.toLongOrNull()?.let { activeId ->
                        val song = _playlist.value.getOrNull(currentMediaItemIndex)?.takeIf { it.id == activeId }
                            ?: _playlist.value.find { it.id == activeId }
                        if (song != null) {
                            _currentSong.value = song
                            _durationMs.value = song.durationMs
                            _playbackPositionMs.value = currentPosition
                        } else {
                            val item = currentMediaItem
                            val metadata = item?.mediaMetadata
                            val reconstructedSong = Song(
                                id = activeId,
                                title = metadata?.title?.toString() ?: "Unknown Title",
                                artist = metadata?.artist?.toString() ?: "Unknown Artist",
                                album = metadata?.albumTitle?.toString() ?: "Unknown Album",
                                durationMs = if (duration > 0) duration else 0L,
                                contentUri = item?.localConfiguration?.uri ?: Uri.EMPTY,
                                albumArtUri = metadata?.artworkUri,
                                dataPath = "",
                                sizeBytes = 0L,
                                dateAdded = System.currentTimeMillis()
                            )
                            _currentSong.value = reconstructedSong
                            _durationMs.value = reconstructedSong.durationMs
                            _playbackPositionMs.value = currentPosition
                            if (_playlist.value.isEmpty()) {
                                _playlist.value = listOf(reconstructedSong)
                            }
                        }
                    }
                    if (isPlaying) {
                        startPositionTracker()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, MoreExecutors.directExecutor())
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            isPlayIntended = isPlaying
            if (isPlaying) {
                startPositionTracker()
            } else {
                stopPositionTracker()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                val controller = mediaController
                if (controller?.repeatMode == Player.REPEAT_MODE_OFF) {
                    isPlayIntended = false
                    _isPlaying.value = false
                    stopPositionTracker()
                } else {
                    skipNextWithFade()
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val currentIdx = mediaController?.currentMediaItemIndex ?: -1
            _currentIndex.value = currentIdx
            mediaItem?.mediaId?.toLongOrNull()?.let { songId ->
                val playlistSnapshot = _playlist.value
                val song = playlistSnapshot.getOrNull(currentIdx)?.takeIf { it.id == songId }
                    ?: playlistSnapshot.find { it.id == songId }
                if (song != null) {
                    if (song.isHidden) {
                        val hasPlayableSong = playlistSnapshot.any { !it.isHidden }
                        val hasRemainingPlayable = if (mediaController?.repeatMode == Player.REPEAT_MODE_OFF && currentIdx >= 0) {
                            playlistSnapshot.drop(currentIdx + 1).any { !it.isHidden }
                        } else {
                            hasPlayableSong
                        }
                        if (!hasPlayableSong || !hasRemainingPlayable) {
                            isPlayIntended = false
                            _isPlaying.value = false
                            mediaController?.pause()
                            stopPositionTracker()
                            return
                        }
                        skipNextWithFade()
                        return
                    }
                    flushAccumulatedListenStats()
                    _currentSong.value = song
                    _durationMs.value = song.durationMs
                    onSongStarted(song)
                    saveSessionState(song.id, 0L)
                } else {
                    val metadata = mediaItem.mediaMetadata
                    val reconstructed = Song(
                        id = songId,
                        title = metadata.title?.toString() ?: "Unknown Title",
                        artist = metadata.artist?.toString() ?: "Unknown Artist",
                        album = metadata.albumTitle?.toString() ?: "Unknown Album",
                        durationMs = mediaController?.duration?.takeIf { it > 0 } ?: 0L,
                        contentUri = mediaItem.localConfiguration?.uri ?: Uri.EMPTY,
                        albumArtUri = metadata.artworkUri,
                        dataPath = "",
                        sizeBytes = 0L,
                        dateAdded = System.currentTimeMillis()
                    )
                    flushAccumulatedListenStats()
                    _currentSong.value = reconstructed
                    _durationMs.value = reconstructed.durationMs
                    if (_playlist.value.isEmpty()) {
                        _playlist.value = listOf(reconstructed)
                    }
                    onSongStarted(reconstructed)
                    saveSessionState(reconstructed.id, 0L)
                }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _isShuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(newRepeatMode: Int) {
            _repeatMode.value = newRepeatMode
        }
    }

    /**
     * Restore last played song & position seamlessly from persistent storage on cold boot.
     */
    fun restoreLastPlayedSession(song: Song, positionMs: Long, newPlaylist: List<Song>) {
        val controller = mediaController ?: return
        _playlist.value = newPlaylist
        _currentSong.value = song
        _durationMs.value = song.durationMs
        _playbackPositionMs.value = positionMs
        isPlayIntended = false
        _isPlaying.value = false

        val mediaItems = newPlaylist.map { toMediaItem(it) }
        val targetIndex = newPlaylist.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        _currentIndex.value = targetIndex
        controller.setMediaItems(mediaItems, targetIndex, positionMs)
        controller.prepare()
        controller.volume = 1.0f
    }

    fun playSong(song: Song, newPlaylist: List<Song> = _playlist.value) {
        val controller = mediaController ?: return
        flushAccumulatedListenStats()

        _playlist.value = newPlaylist
        _currentSong.value = song
        _durationMs.value = song.durationMs
        secondsAccumulatedForCurrentSong = 0L
        isPlayIntended = true
        _isPlaying.value = true

        // Trigger instantaneous play recording in DB and persistent session state
        onSongStarted(song)
        saveSessionState(song.id, 0L)

        val mediaItems = newPlaylist.map { toMediaItem(it) }
        val targetIndex = newPlaylist.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        _currentIndex.value = targetIndex

        controller.setMediaItems(mediaItems, targetIndex, 0L)
        controller.prepare()

        val fadeDur = getEffectiveFadeDuration()
        if (fadeDur > 50L) {
            fadeManager?.fadeIn(fadeDur)
        } else {
            fadeManager?.cancel()
            controller.volume = 1.0f
            controller.play()
        }
    }

    fun togglePlayPauseWithFade() {
        val controller = mediaController ?: return
        val currentlyPlaying = isPlayIntended || controller.isPlaying

        if (currentlyPlaying) {
            // Intended action: PAUSE
            isPlayIntended = false
            _isPlaying.value = false
            flushAccumulatedListenStats()
            _currentSong.value?.let { saveSessionState(it.id, _playbackPositionMs.value) }

            val fadeDur = getEffectiveFadeDuration()
            if (fadeDur > 50L) {
                // Responsive yet audible pause fade (between 500ms and 2500ms)
                val pauseFadeDur = if (fadeDur > 2000L) (fadeDur * 0.4f).toLong().coerceIn(500L, 2500L) else fadeDur
                fadeManager?.fadeOutAndPause(pauseFadeDur)
            } else {
                fadeManager?.cancel()
                controller.pause()
                controller.volume = 1.0f
            }
        } else {
            // Intended action: PLAY
            isPlayIntended = true
            _isPlaying.value = true

            val fadeDur = getEffectiveFadeDuration()
            if (fadeDur > 50L) {
                fadeManager?.fadeIn(fadeDur)
            } else {
                fadeManager?.cancel()
                controller.volume = 1.0f
                controller.play()
            }
        }
    }

    fun skipNextWithFade() {
        val controller = mediaController ?: return
        flushAccumulatedListenStats()
        val shouldPlay = isPlayIntended || controller.isPlaying

        if (shouldPlay) {
            isPlayIntended = true
            _isPlaying.value = true
            val fadeDur = getEffectiveFadeDuration()
            if (fadeDur > 50L) {
                val skipFadeOut = (fadeDur * 0.35f).toLong().coerceIn(250L, 1200L)
                fadeManager?.fadeOut(skipFadeOut) {
                    if (controller.hasNextMediaItem()) {
                        controller.seekToNextMediaItem()
                    } else {
                        controller.seekTo(0, 0L)
                    }
                    fadeManager?.fadeIn(fadeDur)
                }
            } else {
                fadeManager?.cancel()
                if (controller.hasNextMediaItem()) {
                    controller.seekToNextMediaItem()
                } else {
                    controller.seekTo(0, 0L)
                }
                controller.volume = 1.0f
                controller.play()
            }
        } else {
            // Respect paused state
            isPlayIntended = false
            _isPlaying.value = false
            fadeManager?.cancel()
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
            } else {
                controller.seekTo(0, 0L)
            }
            controller.volume = 1.0f
            controller.pause()
        }
    }

    fun skipPreviousWithFade() {
        val controller = mediaController ?: return
        flushAccumulatedListenStats()
        val shouldPlay = isPlayIntended || controller.isPlaying

        val executeSeek = {
            if (controller.currentPosition > 3000L || !controller.hasPreviousMediaItem()) {
                controller.seekTo(0L)
            } else {
                controller.seekToPreviousMediaItem()
            }
        }

        if (shouldPlay) {
            isPlayIntended = true
            _isPlaying.value = true
            val fadeDur = getEffectiveFadeDuration()
            if (fadeDur > 50L) {
                val skipFadeOut = (fadeDur * 0.35f).toLong().coerceIn(250L, 1200L)
                fadeManager?.fadeOut(skipFadeOut) {
                    executeSeek()
                    fadeManager?.fadeIn(fadeDur)
                }
            } else {
                fadeManager?.cancel()
                executeSeek()
                controller.volume = 1.0f
                controller.play()
            }
        } else {
            // Respect paused state
            isPlayIntended = false
            _isPlaying.value = false
            fadeManager?.cancel()
            executeSeek()
            controller.volume = 1.0f
            controller.pause()
        }
    }

    fun updateSongFavorite(songId: Long, isFavorite: Boolean) {
        if (_currentSong.value?.id == songId) {
            _currentSong.value = _currentSong.value?.copy(isFavorite = isFavorite)
        }
        _playlist.value = _playlist.value.map {
            if (it.id == songId) it.copy(isFavorite = isFavorite) else it
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
        _playbackPositionMs.value = positionMs
        _currentSong.value?.let { saveSessionState(it.id, positionMs) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val newShuffle = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newShuffle
        _isShuffleEnabled.value = newShuffle
    }

    fun toggleRepeat() {
        val controller = mediaController ?: return
        val nextMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextMode
        _repeatMode.value = nextMode
    }

    private fun startPositionTracker() {
        progressTrackingJob?.cancel()
        progressTrackingJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                mediaController?.let { c ->
                    _playbackPositionMs.value = c.currentPosition
                    _durationMs.value = if (c.duration > 0) c.duration else _currentSong.value?.durationMs ?: 0L
                    secondsAccumulatedForCurrentSong += 1

                    // Auto-flush every 5 seconds to continuously guarantee statistics and session persistence
                    if (secondsAccumulatedForCurrentSong >= 5) {
                        flushAccumulatedListenStats()
                        _currentSong.value?.let { song ->
                            saveSessionState(song.id, c.currentPosition)
                        }
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun stopPositionTracker() {
        progressTrackingJob?.cancel()
        progressTrackingJob = null
        flushAccumulatedListenStats()
        _currentSong.value?.let { song ->
            saveSessionState(song.id, _playbackPositionMs.value)
        }
    }

    private fun flushAccumulatedListenStats() {
        val song = _currentSong.value
        if (song != null && secondsAccumulatedForCurrentSong > 0) {
            onSongProgressLogged(song, secondsAccumulatedForCurrentSong)
            secondsAccumulatedForCurrentSong = 0L
        }
    }

    private fun saveSessionState(songId: Long, positionMs: Long) {
        try {
            SettingsManager.getInstance(context).saveLastPlaybackSession(songId, positionMs)
        } catch (e: Exception) {
            // Ignore if context is unbinding
        }
    }

    private fun toMediaItem(s: Song): MediaItem {
        return MediaItem.Builder()
            .setMediaId(s.id.toString())
            .setUri(s.contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(s.title)
                    .setArtist(s.artist)
                    .setAlbumTitle(s.album)
                    .setArtworkUri(s.albumArtUri)
                    .build()
            )
            .build()
    }

    // --- Spotify-Style Playback Queue Operations ---

    fun playNext(song: Song) {
        playNext(listOf(song))
    }

    fun playNext(songs: List<Song>) {
        if (songs.isEmpty()) return
        val controller = mediaController
        val current = _currentSong.value
        val currentPlaylist = _playlist.value
        if (controller == null || current == null || currentPlaylist.isEmpty()) {
            playSong(songs.first(), songs)
            return
        }
        val currentIdx = controller.currentMediaItemIndex
        val insertIdx = if (currentIdx in currentPlaylist.indices) currentIdx + 1 else currentPlaylist.size
        val newPlaylist = currentPlaylist.toMutableList().apply {
            addAll(insertIdx, songs)
        }
        _playlist.value = newPlaylist
        val mediaItems = songs.map { toMediaItem(it) }
        controller.addMediaItems(insertIdx, mediaItems)
    }

    fun addToQueue(song: Song) {
        addToQueue(listOf(song))
    }

    fun addToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val controller = mediaController
        val currentPlaylist = _playlist.value
        if (controller == null || _currentSong.value == null || currentPlaylist.isEmpty()) {
            playSong(songs.first(), songs)
            return
        }
        val newPlaylist = currentPlaylist.toMutableList().apply {
            addAll(songs)
        }
        _playlist.value = newPlaylist
        val mediaItems = songs.map { toMediaItem(it) }
        controller.addMediaItems(mediaItems)
    }

    fun moveQueueItem(fromQueueIdx: Int, toQueueIdx: Int) {
        val controller = mediaController ?: return
        val currentPlaylist = _playlist.value
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx !in currentPlaylist.indices) return

        val fromPlaylistIdx = currentIdx + 1 + fromQueueIdx
        val toPlaylistIdx = currentIdx + 1 + toQueueIdx
        if (fromPlaylistIdx !in currentPlaylist.indices || toPlaylistIdx !in currentPlaylist.indices) return

        val mutable = currentPlaylist.toMutableList()
        val item = mutable.removeAt(fromPlaylistIdx)
        mutable.add(toPlaylistIdx, item)
        _playlist.value = mutable

        controller.moveMediaItem(fromPlaylistIdx, toPlaylistIdx)
    }

    fun removeFromQueue(queueIdx: Int) {
        val controller = mediaController ?: return
        val currentPlaylist = _playlist.value
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx !in currentPlaylist.indices) return

        val targetIdx = currentIdx + 1 + queueIdx
        if (targetIdx in currentPlaylist.indices) {
            val mutable = currentPlaylist.toMutableList()
            mutable.removeAt(targetIdx)
            _playlist.value = mutable
            controller.removeMediaItem(targetIdx)
        }
    }

    fun clearQueue() {
        val controller = mediaController ?: return
        val currentPlaylist = _playlist.value
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx !in currentPlaylist.indices) return

        val itemsToRemove = currentPlaylist.size - (currentIdx + 1)
        if (itemsToRemove > 0) {
            _playlist.value = currentPlaylist.take(currentIdx + 1)
            for (i in (currentPlaylist.size - 1) downTo (currentIdx + 1)) {
                controller.removeMediaItem(i)
            }
        }
    }

    // --- Audio DSP Controls ---
    fun setEqualizerEnabled(enabled: Boolean) {
        audioEffectManager.setEnabled(enabled)
    }

    fun setEqualizerPreset(preset: EqualizerPreset) {
        audioEffectManager.setPreset(preset)
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMillibels: Int) {
        audioEffectManager.setBandLevel(bandIndex, levelMillibels)
    }

    fun setEqualizerBandLevels(levels: List<Int>) {
        audioEffectManager.setBandLevels(levels)
    }

    fun setBassBoostStrength(strength: Int) {
        audioEffectManager.setBassBoost(strength)
    }

    fun release() {
        flushAccumulatedListenStats()
        progressTrackingJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }
}
