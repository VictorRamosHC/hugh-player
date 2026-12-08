package com.hughdevelopment.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.hughdevelopment.player.ui.theme.LocalVaultTheme
import com.hughdevelopment.player.ui.theme.WireframeBorder

/**
 * CybersigilBackground
 *
 * High-performance Sacred Cyber Geometry & Neoclassical Astrolabe background.
 * Uses GPU-accelerated canvas draw calls with rotational infinite transitions
 * to evoke an ancient celestial observatory infused with corporate cold luxury.
 */
@Composable
fun CybersigilBackground(
    modifier: Modifier = Modifier,
    showHalo: Boolean = true,
    isRotating: Boolean = true
) {
    val theme = LocalVaultTheme.current
    val shouldRotate = showHalo && isRotating

    val orbitAngle1State: State<Float>
    val orbitAngle2State: State<Float>
    if (shouldRotate) {
        val transition = rememberInfiniteTransition(label = "CelestialSigilTransition")
        orbitAngle1State = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 32000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "OrbitAngle1"
        )
        orbitAngle2State = transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "OrbitAngle2"
        )
    } else {
        orbitAngle1State = remember { mutableFloatStateOf(0f) }
        orbitAngle2State = remember { mutableFloatStateOf(0f) }
    }

    val strokeFine = remember { Stroke(width = 1.0f) }
    val strokeDashed = remember {
        Stroke(
            width = 1.1f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
        )
    }
    val strokeDashedOuter = remember {
        Stroke(
            width = 0.9f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
        )
    }
    val strokeBold = remember { Stroke(width = 1.8f) }
    val cornerPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        val wireColor = WireframeBorder.copy(alpha = 0.45f)

        // 1. Neoclassical Hermetic Halo & Sacred Cyber Geometry (Center Background)
        if (showHalo) {
            val haloRadius = w * 0.42f

            // Inner Fixed Wire Ring
            drawCircle(wireColor.copy(alpha = 0.20f), radius = haloRadius * 0.70f, center = Offset(cx, cy), style = strokeFine)

            // Outer Orbit 1 (Clockwise)
            rotate(degrees = orbitAngle1State.value, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = theme.primaryAccent.copy(alpha = 0.22f),
                    radius = haloRadius,
                    center = Offset(cx, cy),
                    style = strokeDashed
                )
                // Celestial Cardinal Ticks
                val tickLen = 28f
                drawLine(
                    theme.primaryAccent.copy(alpha = 0.45f),
                    Offset(cx - haloRadius - tickLen, cy),
                    Offset(cx - haloRadius + tickLen, cy),
                    strokeWidth = 1.5f
                )
                drawLine(
                    theme.primaryAccent.copy(alpha = 0.45f),
                    Offset(cx + haloRadius - tickLen, cy),
                    Offset(cx + haloRadius + tickLen, cy),
                    strokeWidth = 1.5f
                )
            }

            // Outer Orbit 2 (Counter-Clockwise)
            rotate(degrees = orbitAngle2State.value, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = theme.secondaryAccent.copy(alpha = 0.16f),
                    radius = haloRadius * 1.18f,
                    center = Offset(cx, cy),
                    style = strokeDashedOuter
                )
                val tickLen = 18f
                drawLine(
                    theme.secondaryAccent.copy(alpha = 0.4f),
                    Offset(cx, cy - haloRadius * 1.18f - tickLen),
                    Offset(cx, cy - haloRadius * 1.18f + tickLen),
                    strokeWidth = 1.2f
                )
                drawLine(
                    theme.secondaryAccent.copy(alpha = 0.4f),
                    Offset(cx, cy + haloRadius * 1.18f - tickLen),
                    Offset(cx, cy + haloRadius * 1.18f + tickLen),
                    strokeWidth = 1.2f
                )
            }
        }

        // 2. Cybernetic HUD Corner Sigils (Precision Border Alignment)
        val cornerOffset = 20f
        val bracketSize = 36f

        // Top Left [ + ]
        cornerPath.reset()
        cornerPath.moveTo(cornerOffset, cornerOffset + bracketSize)
        cornerPath.lineTo(cornerOffset, cornerOffset)
        cornerPath.lineTo(cornerOffset + bracketSize, cornerOffset)
        drawPath(cornerPath, wireColor, style = strokeBold)
        drawLine(
            theme.primaryAccent.copy(alpha = 0.7f),
            Offset(cornerOffset, cornerOffset),
            Offset(cornerOffset + 14f, cornerOffset + 14f),
            strokeWidth = 1.5f
        )

        // Top Right
        cornerPath.reset()
        cornerPath.moveTo(w - cornerOffset - bracketSize, cornerOffset)
        cornerPath.lineTo(w - cornerOffset, cornerOffset)
        cornerPath.lineTo(w - cornerOffset, cornerOffset + bracketSize)
        drawPath(cornerPath, wireColor, style = strokeBold)
        drawLine(
            theme.secondaryAccent.copy(alpha = 0.7f),
            Offset(w - cornerOffset, cornerOffset),
            Offset(w - cornerOffset - 14f, cornerOffset + 14f),
            strokeWidth = 1.5f
        )

        // Bottom Left
        cornerPath.reset()
        cornerPath.moveTo(cornerOffset, h - cornerOffset - bracketSize)
        cornerPath.lineTo(cornerOffset, h - cornerOffset)
        cornerPath.lineTo(cornerOffset + bracketSize, h - cornerOffset)
        drawPath(cornerPath, wireColor, style = strokeBold)

        // Bottom Right
        cornerPath.reset()
        cornerPath.moveTo(w - cornerOffset - bracketSize, h - cornerOffset)
        cornerPath.lineTo(w - cornerOffset, h - cornerOffset)
        cornerPath.lineTo(w - cornerOffset, h - cornerOffset - bracketSize)
        drawPath(cornerPath, wireColor, style = strokeBold)
    }
}
