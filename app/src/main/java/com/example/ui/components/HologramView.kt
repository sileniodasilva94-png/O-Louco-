package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloSapphire
import com.example.ui.theme.HoloViolet
import com.example.voice.HologramPhase
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight, always-animated 3D-style holographic core built with
 * LaunchedEffect + withFrameMillis so it NEVER freezes on 32-bit Android phones
 * even when Battery Saver or Animator Duration Scale = 0 is enabled.
 */
@Composable
fun HologramView(
    phase: HologramPhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    onTapCore: () -> Unit = {}
) {
    val primaryAccent = MaterialTheme.colorScheme.primary

    var rotationSlow by remember { mutableFloatStateOf(0f) }
    var rotationFast by remember { mutableFloatStateOf(360f) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    val speedFactor = when (phase) {
        HologramPhase.IDLE -> 1.0f
        HologramPhase.LISTENING -> 1.65f
        HologramPhase.PROCESSING -> 2.8f
        HologramPhase.SPEAKING -> 2.1f
        HologramPhase.SUSPENDED -> 0.4f
    }

    LaunchedEffect(speedFactor) {
        while (true) {
            val dt = 0.033f
            elapsedSec += dt * speedFactor
            rotationSlow = (rotationSlow + 46f * dt * speedFactor) % 360f
            rotationFast = (rotationFast - 96f * dt * speedFactor + 360f) % 360f
            delay(33L)
        }
    }

    val dashEffect = remember {
        PathEffect.dashPathEffect(floatArrayOf(18f, 12f, 6f, 12f), 0f)
    }

    val phaseColor = when (phase) {
        HologramPhase.IDLE -> primaryAccent
        HologramPhase.LISTENING -> HoloEmerald
        HologramPhase.PROCESSING -> HoloViolet
        HologramPhase.SPEAKING -> primaryAccent
        HologramPhase.SUSPENDED -> HoloAmber
    }
    val secondaryColor = when (phase) {
        HologramPhase.SUSPENDED -> HoloCrimson
        HologramPhase.PROCESSING -> primaryAccent
        else -> HoloSapphire
    }

    val statusDesc = when (phase) {
        HologramPhase.IDLE -> "Núcleo holográfico em espera. Toque para falar."
        HologramPhase.LISTENING -> "Núcleo holográfico a escutar. Toque para pausar."
        HologramPhase.PROCESSING -> "Núcleo holográfico a processar instrução."
        HologramPhase.SPEAKING -> "Núcleo holográfico a falar. Toque para interromper."
        HologramPhase.SUSPENDED -> "Escuta suspensa pelo sistema. Toque para reativar."
    }

    Box(
        modifier = modifier
            .semantics { contentDescription = statusDesc }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false),
                role = Role.Button,
                onClick = onTapCore
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val pulse = 0.92f + 0.08f * sin(elapsedSec * 3.1f)
            val wavePhase = (elapsedSec * 2.4f) % (2f * PI).toFloat()

            val reactiveBoost = when (phase) {
                HologramPhase.LISTENING -> audioLevel * 0.24f
                HologramPhase.SPEAKING -> 0.12f + 0.14f * abs(sin(elapsedSec * 8f))
                HologramPhase.PROCESSING -> 0.10f
                else -> 0.03f * sin(elapsedSec * 2f)
            }
            val baseRadius = minDim * 0.24f * (pulse + reactiveBoost)

            // 1. Volumetric halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.40f),
                        secondaryColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.48f
                ),
                radius = minDim * 0.48f,
                center = center
            )

            // 2. Expanding sonar / vocal ripples
            val rippleCount = if (phase == HologramPhase.LISTENING || phase == HologramPhase.SPEAKING) 3 else 1
            for (i in 0 until rippleCount) {
                val progress = ((wavePhase / (2f * PI).toFloat()) + i / rippleCount.toFloat()) % 1f
                val ringRadius = baseRadius + progress * (minDim * 0.22f)
                val baseAlpha = when (phase) {
                    HologramPhase.SPEAKING -> 0.58f
                    HologramPhase.LISTENING -> 0.44f + audioLevel * 0.35f
                    else -> 0.20f
                }
                val alpha = (1f - progress) * baseAlpha
                drawCircle(
                    color = phaseColor.copy(alpha = alpha.coerceIn(0f, 0.8f)),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = (3.4f - progress * 2.0f).coerceAtLeast(1f))
                )
            }

            // 3. Unmistakable sweeping glowing radar wedge + thick counter-rotating HUD arcs
            val outerRingR = minDim * 0.43f
            rotate(degrees = rotationSlow, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        0.92f to phaseColor.copy(alpha = 0.30f),
                        1f to phaseColor.copy(alpha = 0.72f),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(center.x - outerRingR, center.y - outerRingR),
                    size = Size(outerRingR * 2f, outerRingR * 2f)
                )
                drawCircle(
                    color = phaseColor.copy(alpha = 0.55f),
                    radius = outerRingR,
                    center = center,
                    style = Stroke(width = 2.6f, pathEffect = dashEffect)
                )
                // Bright rotating arc markers
                for (a in 0..2) {
                    drawArc(
                        color = phaseColor,
                        startAngle = a * 120f,
                        sweepAngle = 46f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerRingR, center.y - outerRingR),
                        size = Size(outerRingR * 2f, outerRingR * 2f),
                        style = Stroke(width = 5.0f, cap = StrokeCap.Round)
                    )
                }
            }
            val innerArcR = minDim * 0.365f
            rotate(degrees = rotationFast, pivot = center) {
                for (a in 0..3) {
                    drawArc(
                        color = if (a % 2 == 0) secondaryColor.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.7f),
                        startAngle = a * 90f,
                        sweepAngle = 34f,
                        useCenter = false,
                        topLeft = Offset(center.x - innerArcR, center.y - innerArcR),
                        size = Size(innerArcR * 2f, innerArcR * 2f),
                        style = Stroke(width = 4.2f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. 3D-tilted gyroscopic orbital ellipses
            val orbitRadius = minDim * 0.36f
            drawTiltedOrbit(
                center = center,
                rx = orbitRadius,
                ry = orbitRadius * 0.42f,
                tiltDeg = rotationSlow,
                color = phaseColor.copy(alpha = 0.78f),
                strokeWidth = 2.8f
            )
            drawTiltedOrbit(
                center = center,
                rx = orbitRadius * 0.94f,
                ry = orbitRadius * 0.38f,
                tiltDeg = (rotationFast + 60f) % 360f,
                color = secondaryColor.copy(alpha = 0.68f),
                strokeWidth = 2.4f
            )
            drawTiltedOrbit(
                center = center,
                rx = orbitRadius * 0.86f,
                ry = orbitRadius * 0.52f,
                tiltDeg = (rotationSlow * 0.7f + 125f) % 360f,
                color = Color.White.copy(alpha = 0.38f),
                strokeWidth = 1.6f
            )

            // 5. Spherical 3D core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        phaseColor.copy(alpha = 0.86f),
                        secondaryColor.copy(alpha = 0.58f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - baseRadius * 0.22f, center.y - baseRadius * 0.22f),
                    radius = baseRadius * 1.15f
                ),
                radius = baseRadius,
                center = center
            )

            // Meridians giving 3D rotating sphere illusion
            for (m in 0..2) {
                val angle = (rotationSlow * 0.85f + m * 60f) % 180f
                val squeeze = cos(Math.toRadians(angle.toDouble())).toFloat()
                drawOval(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(center.x - baseRadius * abs(squeeze), center.y - baseRadius),
                    size = Size(baseRadius * 2f * abs(squeeze).coerceAtLeast(0.08f), baseRadius * 2f),
                    style = Stroke(width = 1.4f)
                )
            }
            drawOval(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = Offset(center.x - baseRadius, center.y - baseRadius * 0.32f),
                size = Size(baseRadius * 2f, baseRadius * 0.64f),
                style = Stroke(width = 1.4f)
            )

            // 6. Luminous orbiting particles
            val particleCount = if (phase == HologramPhase.PROCESSING) 14 else 10
            for (i in 0 until particleCount) {
                val theta = Math.toRadians((rotationSlow * 1.15f + i * (360.0 / particleCount)))
                val orbitDist = minDim * (0.31f + (i % 3) * 0.055f)
                val px = center.x + (cos(theta) * orbitDist).toFloat()
                val py = center.y + (sin(theta) * orbitDist * (0.65f + (i % 2) * 0.35f)).toFloat()
                val dotRadius = if (i % 3 == 0) 4.6f else 2.6f
                drawCircle(
                    color = if (i % 2 == 0) phaseColor else Color.White.copy(alpha = 0.88f),
                    radius = dotRadius,
                    center = Offset(px, py)
                )
            }
        }
    }
}

private fun DrawScope.drawTiltedOrbit(
    center: Offset,
    rx: Float,
    ry: Float,
    tiltDeg: Float,
    color: Color,
    strokeWidth: Float
) {
    rotate(degrees = tiltDeg, pivot = center) {
        drawOval(
            color = color,
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = strokeWidth)
        )
    }
}
