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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.voice.HologramPhase
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Classic holographic concentric gyroscope core for RAPHAEL AI v4.0.
 * Reacts smoothly to voice state and live audio amplitude.
 */
@Composable
fun HologramView(
    phase: HologramPhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    onTapCore: () -> Unit = {}
) {
    val palettePrimary = MaterialTheme.colorScheme.primary
    val targetSpeed = when (phase) {
        HologramPhase.IDLE -> 1.0f
        HologramPhase.LISTENING -> 1.85f
        HologramPhase.PROCESSING -> 3.4f
        HologramPhase.SPEAKING -> 2.2f
        HologramPhase.SUSPENDED -> 0.45f
    }
    val speedState = rememberUpdatedState(targetSpeed)
    val audioState = rememberUpdatedState(audioLevel)

    var angle by remember { mutableFloatStateOf(0f) }
    var time by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            val dt = 0.033f
            val s = speedState.value
            angle = (angle + 42f * dt * s) % 360f
            time += dt * s
            delay(33L)
        }
    }

    val coreColor = when (phase) {
        HologramPhase.IDLE -> palettePrimary
        HologramPhase.LISTENING -> Color(0xFF10B981)
        HologramPhase.PROCESSING -> Color(0xFF8B5CF6)
        HologramPhase.SPEAKING -> Color(0xFF38BDF8)
        HologramPhase.SUSPENDED -> Color(0xFFEF4444)
    }
    val ringSecondary = when (phase) {
        HologramPhase.IDLE -> Color(0xFF38BDF8)
        HologramPhase.LISTENING -> Color(0xFF00D9FF)
        HologramPhase.PROCESSING -> Color(0xFFF59E0B)
        HologramPhase.SPEAKING -> palettePrimary
        HologramPhase.SUSPENDED -> Color(0xFFF59E0B)
    }

    val statusDesc = when (phase) {
        HologramPhase.IDLE -> "Núcleo holográfico Raphael em espera. Toque para falar."
        HologramPhase.LISTENING -> "Núcleo holográfico Raphael a ouvir. Toque para parar."
        HologramPhase.PROCESSING -> "Núcleo holográfico Raphael a processar."
        HologramPhase.SPEAKING -> "Núcleo holográfico Raphael a falar."
        HologramPhase.SUSPENDED -> "Escuta suspensa. Toque para reativar."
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
            val pulse = 0.5f + 0.5f * sin(time * 2.4f)
            val levelBoost = (audioState.value * 0.14f).coerceIn(0f, 0.22f)
            val baseR = minDim * (0.34f + levelBoost * 0.4f + pulse * 0.015f)

            // Outer ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.26f),
                        ringSecondary.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.50f
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // Outer graduated reticle ring
            rotate(degrees = angle * 0.35f, pivot = center) {
                val outerR = baseR * 1.24f
                val arcTopLeft = Offset(center.x - outerR, center.y - outerR)
                val arcSize = Size(outerR * 2f, outerR * 2f)
                for (i in 0 until 6) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.50f),
                        startAngle = i * 60f + 8f,
                        sweepAngle = 40f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                    )
                }
                for (t in 0 until 24) {
                    val rad = (t * 15.0) * PI / 180.0
                    val innerTick = outerR * (if (t % 3 == 0) 0.90f else 0.94f)
                    drawLine(
                        color = ringSecondary.copy(alpha = if (t % 3 == 0) 0.65f else 0.32f),
                        start = Offset(
                            center.x + (cos(rad) * innerTick).toFloat(),
                            center.y + (sin(rad) * innerTick).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(rad) * outerR * 0.98f).toFloat(),
                            center.y + (sin(rad) * outerR * 0.98f).toFloat()
                        ),
                        strokeWidth = if (t % 3 == 0) 2.2f else 1.2f
                    )
                }
            }

            // Counter-rotating segmented mid ring
            rotate(degrees = -angle * 0.85f, pivot = center) {
                val midR = baseR * 0.96f
                val topLeft = Offset(center.x - midR, center.y - midR)
                val arcSize = Size(midR * 2f, midR * 2f)
                for (i in 0 until 3) {
                    drawArc(
                        color = ringSecondary.copy(alpha = 0.78f),
                        startAngle = i * 120f + 12f,
                        sweepAngle = 78f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.2f, cap = StrokeCap.Round)
                    )
                }
            }

            // Inner gyroscope arcs
            rotate(degrees = angle * 1.45f, pivot = center) {
                val innerR = baseR * 0.70f
                val topLeft = Offset(center.x - innerR, center.y - innerR)
                val arcSize = Size(innerR * 2f, innerR * 2f)
                drawArc(
                    color = coreColor.copy(alpha = 0.88f),
                    startAngle = 0f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = coreColor.copy(alpha = 0.88f),
                    startAngle = 180f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }

            // Glowing central iris
            val irisR = baseR * (0.44f + pulse * 0.05f + levelBoost * 0.3f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        coreColor.copy(alpha = 0.80f),
                        ringSecondary.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = irisR
                ),
                radius = irisR,
                center = center
            )

            // Fine central ring
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = irisR * 0.56f,
                center = center,
                style = Stroke(width = 1.6f)
            )
        }
    }
}
