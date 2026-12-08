package com.hughdevelopment.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hughdevelopment.player.ui.theme.LocalVaultTheme
import com.hughdevelopment.player.ui.theme.VaultVisualizerStyle
import com.hughdevelopment.player.ui.theme.WireframeBorder
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AudioVisualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 28,
    height: Dp = 38.dp,
    fftMagnitudes: List<Float> = emptyList(),
    activeColor: Color = Color.Unspecified,
    secondaryColor: Color = Color.Unspecified
) {
    val theme = LocalVaultTheme.current
    val resolvedActiveColor = if (activeColor != Color.Unspecified) activeColor else theme.primaryAccent
    val resolvedSecondaryColor = if (secondaryColor != Color.Unspecified) secondaryColor else theme.secondaryAccent

    val needsProceduralAnim = isPlaying && fftMagnitudes.isEmpty()
    val phaseState: State<Float> = if (needsProceduralAnim) {
        val transition = rememberInfiniteTransition(label = "VisualizerTransition")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "PhaseAnimation"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val activeBrush = remember(resolvedActiveColor, resolvedSecondaryColor, isPlaying) {
        if (isPlaying) {
            Brush.verticalGradient(listOf(resolvedActiveColor, resolvedSecondaryColor))
        } else {
            SolidColor(WireframeBorder)
        }
    }
    val slashPath = remember { Path() }
    val archonHaloStroke = remember { Stroke(width = 1.4f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val phase = phaseState.value
        val totalWidth = size.width
        val canvasHeight = size.height
        val barSpacing = when (theme.visualizerStyle) {
            VaultVisualizerStyle.NULL_HAIRLINE -> 6f
            VaultVisualizerStyle.WIN95_PIXEL_BLOCKS -> 3f
            VaultVisualizerStyle.APOLLO_VU_METERS -> 3.5f
            VaultVisualizerStyle.KATANA_SLICES -> 5f
            else -> 4f
        }
        val totalSpacing = (barCount - 1) * barSpacing
        val barWidth = when (theme.visualizerStyle) {
            VaultVisualizerStyle.NULL_HAIRLINE -> 1.5f
            else -> ((totalWidth - totalSpacing) / barCount).coerceAtLeast(3f)
        }

        val hasRealFft = fftMagnitudes.isNotEmpty() && isPlaying

        for (i in 0 until barCount) {
            val normIndex = i.toFloat() / barCount
            val x = i * (barWidth + barSpacing)

            // Real Hardware FFT DSP spectrum with seamless smooth procedural fallback
            val heightFraction = if (hasRealFft) {
                val fftIndex = ((i.toFloat() / barCount) * (fftMagnitudes.size - 1)).toInt()
                    .coerceIn(0, fftMagnitudes.size - 1)
                fftMagnitudes[fftIndex].coerceIn(0.08f, 1.0f)
            } else if (isPlaying) {
                // Procedural harmonic waveform fallback when RECORD_AUDIO not granted
                val wave1 = sin(phase + normIndex * 4.2f)
                val wave2 = sin(phase * 1.8f + normIndex * 7.5f)
                (abs(wave1 * 0.6f + wave2 * 0.4f)).coerceIn(0.12f, 1.0f)
            } else {
                0.08f
            }

            val barHeight = (canvasHeight * heightFraction).coerceAtLeast(4f)
            val y = canvasHeight - barHeight
            val brush = activeBrush

            when (theme.visualizerStyle) {
                VaultVisualizerStyle.DOGE_PAWS_BUBBLE -> {
                    // Full rounded pill/capsule + cute golden paw bubble cap
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                    if (isPlaying && heightFraction > 0.35f) {
                        drawCircle(
                            color = resolvedActiveColor,
                            radius = (barWidth * 0.45f).coerceAtLeast(2f),
                            center = Offset(x + barWidth / 2f, y - 3f)
                        )
                    }
                }

                VaultVisualizerStyle.WIN95_PIXEL_BLOCKS -> {
                    // Chunky retro stepped square blocks with 2px vertical gap
                    val blockSize = 5f
                    val blockGap = 2f
                    var by = canvasHeight - blockSize
                    while (by >= y) {
                        drawRect(
                            brush = brush,
                            topLeft = Offset(x, by),
                            size = Size(barWidth, blockSize)
                        )
                        by -= (blockSize + blockGap)
                    }
                }

                VaultVisualizerStyle.ACID_GEIGER_SPIKES -> {
                    // Sharp Geiger radioactive spike needle with toxic gamma emitter head
                    drawLine(
                        brush = brush,
                        start = Offset(x + barWidth / 2f, canvasHeight),
                        end = Offset(x + barWidth / 2f, y),
                        strokeWidth = (barWidth * 0.7f).coerceAtLeast(2f)
                    )
                    drawCircle(
                        color = resolvedActiveColor,
                        radius = (barWidth * 0.6f).coerceAtLeast(2.5f),
                        center = Offset(x + barWidth / 2f, y)
                    )
                }

                VaultVisualizerStyle.APOLLO_VU_METERS -> {
                    // Vintage NASA Saturn-V analog VU meter: segmented blocks with peak needle tick
                    val segmentH = 4f
                    val segmentGap = 1.5f
                    var sy = canvasHeight - segmentH
                    while (sy >= y) {
                        val segmentFrac = (canvasHeight - sy) / canvasHeight
                        val segmentColor = when {
                            segmentFrac > 0.82f -> Color(0xFFEF4444) // Red overload peak
                            segmentFrac > 0.55f -> resolvedActiveColor // Apollo Amber
                            else -> resolvedSecondaryColor // Apollo VFD Green
                        }
                        drawRect(
                            color = if (isPlaying) segmentColor else WireframeBorder,
                            topLeft = Offset(x, sy),
                            size = Size(barWidth, segmentH)
                        )
                        sy -= (segmentH + segmentGap)
                    }
                    // Peak needle indicator line
                    if (isPlaying) {
                        drawLine(
                            color = Color(0xFFFFFBEB),
                            start = Offset(x - 1f, y - 2f),
                            end = Offset(x + barWidth + 1f, y - 2f),
                            strokeWidth = 1.8f
                        )
                    }
                }

                VaultVisualizerStyle.KATANA_SLICES -> {
                    // Cyber-samurai diagonal slanted razor blade cuts
                    val slantOffset = 3f
                    slashPath.reset()
                    slashPath.moveTo(x + slantOffset, y)
                    slashPath.lineTo(x + barWidth + slantOffset, y)
                    slashPath.lineTo(x + barWidth, canvasHeight)
                    slashPath.lineTo(x, canvasHeight)
                    slashPath.close()
                    drawPath(slashPath, brush)
                    if (isPlaying) {
                        // Razor sharp blade edge glow
                        drawLine(
                            color = Color.White.copy(alpha = 0.9f),
                            start = Offset(x + slantOffset, y),
                            end = Offset(x + barWidth + slantOffset, y),
                            strokeWidth = 2f
                        )
                    }
                }

                VaultVisualizerStyle.ARCHON_GOLDEN_HALO -> {
                    // Imperial columns in 24k gold with floating golden celestial halo rings
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    if (isPlaying && heightFraction > 0.25f) {
                        drawOval(
                            color = resolvedActiveColor,
                            topLeft = Offset(x - 2f, y - 5f),
                            size = Size(barWidth + 4f, 3.5f),
                            style = archonHaloStroke
                        )
                    }
                }

                VaultVisualizerStyle.NULL_HAIRLINE -> {
                    // Ultra-minimal 1.5px laser hairlines in pure obsidian void
                    drawLine(
                        brush = brush,
                        start = Offset(x, canvasHeight),
                        end = Offset(x, y),
                        strokeWidth = 1.5f
                    )
                }

                else -> {
                    // Neoclassical harmonic spectrum
                    val cornerRadius = when {
                        theme.isBrutalistSharp -> CornerRadius(1f, 1f)
                        theme.cardCornerRadius >= 16.dp -> CornerRadius(barWidth / 2f, barWidth / 2f)
                        else -> CornerRadius(3f, 3f)
                    }
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = cornerRadius
                    )
                }
            }
        }
    }
}
