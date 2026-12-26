package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.voice.HologramPhase
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Raphael Simões 4 — Glowing, Breathing, Spinning 3D Energy Sphere.
 * Replaces the old flat hologram rings with a true volumetric-looking rotating 3D orb:
 * - Continuously breathes/pulses like a living heartbeat
 * - Spins endlessly across 3D latitude & longitude plasma meridians + orbiting sparks
 * - SPEAKING: pulses strongly to the voice rhythm ([audioLevel] + fast harmonic beat)
 * - LISTENING: shifts vividly to electric emerald-aqua
 * - PROCESSING: spins rapidly in vibrant magenta-violet & gold
 * - Tap sphere to listen; tap again to stop.
 */
@Composable
fun HologramView(
    phase: HologramPhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    onTapCore: () -> Unit = {}
) {
    val targetSpinSpeed = when (phase) {
        HologramPhase.IDLE -> 1.0f
        HologramPhase.LISTENING -> 1.75f
        HologramPhase.PROCESSING -> 3.6f
        HologramPhase.SPEAKING -> 2.3f
        HologramPhase.SUSPENDED -> 0.55f
    }
    val speedState = rememberUpdatedState(targetSpinSpeed)
    val audioState = rememberUpdatedState(audioLevel)

    var rotY by remember { mutableFloatStateOf(0f) }
    var rotX by remember { mutableFloatStateOf(0.32f) }
    var pulseTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            val s = speedState.value
            val dt = 0.033f
            rotY = (rotY + 1.15f * dt * s) % (2f * PI.toFloat())
            rotX = 0.30f + 0.22f * sin(pulseTime * 0.85f)
            pulseTime += dt * s
            delay(33L)
        }
    }

    val corePrimary = when (phase) {
        HologramPhase.IDLE -> Color(0xFF00E5FF)      // Electric Cyan
        HologramPhase.LISTENING -> Color(0xFF00F5A0) // Vivid Emerald Aqua
        HologramPhase.PROCESSING -> Color(0xFFD946EF)// Neon Magenta-Violet
        HologramPhase.SPEAKING -> Color(0xFFFFB703)  // Iron Man Solar Gold
        HologramPhase.SUSPENDED -> Color(0xFFFF595E) // Warm Coral Alert
    }
    val coreSecondary = when (phase) {
        HologramPhase.IDLE -> Color(0xFF7C3AED)
        HologramPhase.LISTENING -> Color(0xFF00B4D8)
        HologramPhase.PROCESSING -> Color(0xFF06B6D4)
        HologramPhase.SPEAKING -> Color(0xFFFF006E)
        HologramPhase.SUSPENDED -> Color(0xFFFF9F1C)
    }
    val coreHighlight = Color.White

    val statusDesc = when (phase) {
        HologramPhase.IDLE -> "Esfera Raphael em espera. Toque para falar."
        HologramPhase.LISTENING -> "Esfera Raphael a ouvir. Toque para parar."
        HologramPhase.PROCESSING -> "Esfera Raphael a pensar e pesquisar."
        HologramPhase.SPEAKING -> "Esfera Raphael a falar no ritmo da voz."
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

            // Double-beat "heartbeat / breathing" curve
            val breathWave = 0.5f + 0.5f * sin(pulseTime * 2.7f)
            val heartbeatPeak = Math.pow((0.5 + 0.5 * sin(pulseTime * 5.4)).coerceIn(0.0, 1.0), 4.0).toFloat()
            val liveVoiceBoost = when (phase) {
                HologramPhase.SPEAKING -> 0.14f + 0.22f * abs(sin(pulseTime * 9.5f)) + audioState.value * 0.18f
                HologramPhase.LISTENING -> audioState.value * 0.24f + 0.05f * breathWave
                HologramPhase.PROCESSING -> 0.08f * heartbeatPeak + 0.04f
                else -> 0.04f * breathWave + 0.03f * heartbeatPeak
            }
            val sphereR = minDim * (0.31f + liveVoiceBoost * 0.22f)

            // 1. Wide multi-color outer aura halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        corePrimary.copy(alpha = 0.45f),
                        coreSecondary.copy(alpha = 0.26f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.52f
                ),
                radius = minDim * 0.52f,
                center = center
            )

            // 2. Volumetric 3D sphere body (off-center specular radial shading)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreHighlight.copy(alpha = 0.96f),
                        corePrimary.copy(alpha = 0.88f),
                        coreSecondary.copy(alpha = 0.72f),
                        Color(0xFF0A0F24).copy(alpha = 0.60f)
                    ),
                    center = Offset(center.x - sphereR * 0.28f, center.y - sphereR * 0.28f),
                    radius = sphereR * 1.45f
                ),
                radius = sphereR,
                center = center
            )

            // 3. Soft pulsing energy shell ring around the sphere
            drawCircle(
                color = corePrimary.copy(alpha = 0.55f),
                radius = sphereR * (1.10f + liveVoiceBoost * 0.28f),
                center = center,
                style = Stroke(width = 3.2f)
            )
            drawCircle(
                color = coreSecondary.copy(alpha = 0.35f),
                radius = sphereR * (1.24f + breathWave * 0.06f),
                center = center,
                style = Stroke(width = 1.8f)
            )

            // Helper: project 3D point on sphere to 2D with rotY & rotX
            fun project(x: Float, y: Float, z: Float, radius: Float): Triple<Float, Float, Float> {
                val x1 = x * cos(rotY) + z * sin(rotY)
                val z1 = -x * sin(rotY) + z * cos(rotY)
                val y2 = y * cos(rotX) - z1 * sin(rotX)
                val z2 = y * sin(rotX) + z1 * cos(rotX)
                return Triple(center.x + x1 * radius, center.y + y2 * radius, z2)
            }

            // 4. Spinning 3D Latitude Rings (glowing neon grid lines on sphere surface)
            val latAngles = listOf(-0.62f, -0.22f, 0.22f, 0.62f)
            latAngles.forEachIndexed { idx, lat ->
                val ringY = sin(lat)
                val ringR = cos(lat)
                val path = Path()
                val steps = 28
                for (i in 0..steps) {
                    val lon = (i.toFloat() / steps) * 2f * PI.toFloat()
                    val (px, py, _) = project(cos(lon) * ringR, ringY, sin(lon) * ringR, sphereR * 0.99f)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = if (idx % 2 == 0) Color.White.copy(alpha = 0.42f) else corePrimary.copy(alpha = 0.50f),
                    style = Stroke(width = 1.8f)
                )
            }

            // 5. Spinning 3D Longitude Meridians
            for (m in 0 until 4) {
                val lon = (m * PI.toFloat() / 4f)
                val path = Path()
                val steps = 28
                for (i in 0..steps) {
                    val phi = (i.toFloat() / steps) * 2f * PI.toFloat()
                    val (px, py, _) = project(cos(phi) * cos(lon), sin(phi), cos(phi) * sin(lon), sphereR * 0.99f)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.30f),
                    style = Stroke(width = 1.5f)
                )
            }

            // 6. Bright orbiting plasma nodes around the sphere surface
            for (n in 0 until 14) {
                val phi = (n * 1.37f) + pulseTime * 0.5f
                val theta = (n * 0.91f) - rotY * 0.6f
                val sx = cos(phi) * cos(theta)
                val sy = sin(phi)
                val sz = cos(phi) * sin(theta)
                val (px, py, pz) = project(sx, sy, sz, sphereR * (1.06f + (n % 3) * 0.08f))
                if (pz > -0.35f) {
                    val nodeAlpha = ((pz + 0.5f) / 1.5f).coerceIn(0.25f, 1f)
                    val nodeColor = when (n % 3) {
                        0 -> Color.White
                        1 -> corePrimary
                        else -> coreSecondary
                    }
                    drawCircle(
                        color = nodeColor.copy(alpha = nodeAlpha),
                        radius = (2.8f + (n % 3) * 1.5f) * (1f + liveVoiceBoost * 0.4f),
                        center = Offset(px, py)
                    )
                }
            }

            // 7. Glossy inner plasma reflection highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.38f),
                radius = sphereR * 0.24f,
                center = Offset(center.x - sphereR * 0.32f, center.y - sphereR * 0.32f)
            )
        }
    }
}
