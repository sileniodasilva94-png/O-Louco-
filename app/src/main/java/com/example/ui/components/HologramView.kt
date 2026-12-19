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
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bulletproof 32-bit Android rotating hologram core.
 *
 * Uses THREE separate hardware-accelerated `graphicsLayer { rotationZ = ... }` layers
 * driven by a single persistent `LaunchedEffect(Unit)` + `delay(33L)` clock:
 *  - ZERO `sweepGradient` shader issues on old Mali/Adreno/PowerVR GPUs
 *  - ZERO `withFrameMillis` freezing under Battery Saver or Animator Duration Scale = 0
 *  - ZERO `LaunchedEffect` cancellation when phase changes (`rememberUpdatedState`)
 */
@Composable
fun HologramView(
    phase: HologramPhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    onTapCore: () -> Unit = {}
) {
    val primaryAccent = MaterialTheme.colorScheme.primary

    val targetSpeed = when (phase) {
        HologramPhase.IDLE -> 1.0f
        HologramPhase.LISTENING -> 1.75f
        HologramPhase.PROCESSING -> 3.0f
        HologramPhase.SPEAKING -> 2.2f
        HologramPhase.SUSPENDED -> 0.5f
    }
    val speedState = rememberUpdatedState(targetSpeed)
    val audioState = rememberUpdatedState(audioLevel)

    var angleOuter by remember { mutableFloatStateOf(0f) }
    var angleMid by remember { mutableFloatStateOf(120f) }
    var angleInner by remember { mutableFloatStateOf(240f) }
    var pulseTime by remember { mutableFloatStateOf(0f) }

    // Never restarts when phase changes — guarantees continuous unbroken motion!
    LaunchedEffect(Unit) {
        while (true) {
            val s = speedState.value
            val dt = 0.033f
            angleOuter = (angleOuter + 55f * dt * s) % 360f
            angleMid = (angleMid - 95f * dt * s + 360f) % 360f
            angleInner = (angleInner + 145f * dt * s) % 360f
            pulseTime += dt * s
            delay(33L)
        }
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
        // LAYER 1: Ambient radial halo + pulsing energy sphere (no rotation needed)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val pulse = 0.90f + 0.10f * sin(pulseTime * 3.4f)
            val boost = when (phase) {
                HologramPhase.LISTENING -> audioState.value * 0.22f
                HologramPhase.SPEAKING -> 0.10f + 0.12f * abs(sin(pulseTime * 8.5f))
                HologramPhase.PROCESSING -> 0.08f
                else -> 0f
            }
            val coreR = minDim * 0.22f * (pulse + boost)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.42f),
                        secondaryColor.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.49f
                ),
                radius = minDim * 0.49f,
                center = center
            )

            // Spherical glowing core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        phaseColor.copy(alpha = 0.88f),
                        secondaryColor.copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - coreR * 0.20f, center.y - coreR * 0.20f),
                    radius = coreR * 1.18f
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = coreR * 0.72f,
                center = center,
                style = Stroke(width = 1.6f)
            )
        }

        // LAYER 2: OUTER HARDWARE-ROTATED RING (segmented thick arcs + bright orbiting comet beacons)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = angleOuter }
        ) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = minDim * 0.44f

            drawCircle(
                color = phaseColor.copy(alpha = 0.25f),
                radius = r,
                center = center,
                style = Stroke(width = 2.0f)
            )
            for (i in 0..2) {
                val start = i * 120f
                drawArc(
                    color = phaseColor,
                    startAngle = start,
                    sweepAngle = 52f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 6.5f, cap = StrokeCap.Round)
                )
                // Bright comet tip dot at leading edge of each arc
                val tipRad = Math.toRadians((start + 52f).toDouble())
                val tx = center.x + (cos(tipRad) * r).toFloat()
                val ty = center.y + (sin(tipRad) * r).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = 5.5f,
                    center = Offset(tx, ty)
                )
            }
        }

        // LAYER 3: MIDDLE COUNTER-ROTATING GYRO ORBITS
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = angleMid }
        ) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = minDim * 0.365f

            drawOval(
                color = secondaryColor.copy(alpha = 0.78f),
                topLeft = Offset(center.x - r, center.y - r * 0.48f),
                size = Size(r * 2f, r * 0.96f),
                style = Stroke(width = 3.2f)
            )
            for (i in 0..3) {
                val start = i * 90f
                drawArc(
                    color = if (i % 2 == 0) secondaryColor else Color.White.copy(alpha = 0.85f),
                    startAngle = start,
                    sweepAngle = 36f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 4.6f, cap = StrokeCap.Round)
                )
            }
            // Orbiting bright nodes
            drawCircle(color = Color.White, radius = 4.8f, center = Offset(center.x + r, center.y))
            drawCircle(color = phaseColor, radius = 4.8f, center = Offset(center.x - r, center.y))
        }

        // LAYER 4: INNER FAST-SPINNING CORE RINGS
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = angleInner }
        ) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = minDim * 0.27f

            drawOval(
                color = Color.White.copy(alpha = 0.65f),
                topLeft = Offset(center.x - r, center.y - r * 0.42f),
                size = Size(r * 2f, r * 0.84f),
                style = Stroke(width = 2.6f)
            )
            drawArc(
                color = Color.White,
                startAngle = 0f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 4.0f, cap = StrokeCap.Round)
            )
            drawArc(
                color = phaseColor,
                startAngle = 180f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 4.0f, cap = StrokeCap.Round)
            )
        }
    }
}
