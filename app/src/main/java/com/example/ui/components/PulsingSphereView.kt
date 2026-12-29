package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SphereState(val label: String) {
    IDLE("Em espera"),
    LISTENING("Escutando"),
    THINKING("Pensando"),
    SPEAKING("Falando")
}

@Composable
fun PulsingSphereView(
    state: SphereState,
    audioLevel: Float = 0f,
    wakeWordActive: Boolean = false,
    size: Dp = 210.dp,
    modifier: Modifier = Modifier
) {
    val primaryTarget = when {
        state == SphereState.SPEAKING -> HoloCyan
        state == SphereState.LISTENING -> HoloEmerald
        state == SphereState.THINKING -> HoloViolet
        wakeWordActive -> MaterialTheme.colorScheme.primary
        else -> HoloCyan
    }
    val secondaryTarget = when (state) {
        SphereState.SPEAKING -> Color(0xFF38BDF8)
        SphereState.LISTENING -> Color(0xFF00F5D4)
        SphereState.THINKING -> HoloAmber
        SphereState.IDLE -> HoloViolet
    }
    val primaryColor by animateColorAsState(primaryTarget, tween(350), label = "spherePrimary")
    val secondaryColor by animateColorAsState(secondaryTarget, tween(350), label = "sphereSecondary")

    val inf = rememberInfiniteTransition(label = "sphereLoop")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = if (state == SphereState.THINKING) 3200 else 7500, easing = LinearEasing)
        ),
        label = "spin"
    )
    val heartbeat by inf.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            tween(
                durationMillis = when (state) {
                    SphereState.SPEAKING -> 420
                    SphereState.LISTENING -> 850
                    SphereState.THINKING -> 620
                    SphereState.IDLE -> 1650
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heartbeat"
    )
    val voiceBoost = (audioLevel.coerceIn(0f, 1f)) * 0.16f
    val pulseScale = heartbeat + if (state == SphereState.SPEAKING) voiceBoost else voiceBoost * 0.4f

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseR = (this.size.minDimension / 2f) * 0.62f * pulseScale

                // Outer breathing halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.42f),
                            secondaryColor.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseR * 1.55f
                    ),
                    radius = baseR * 1.55f,
                    center = center
                )

                // Rotating orbital ribbons
                rotate(degrees = spin, pivot = center) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.85f),
                        startAngle = 0f,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = Offset(center.x - baseR * 1.18f, center.y - baseR * 0.56f),
                        size = androidx.compose.ui.geometry.Size(baseR * 2.36f, baseR * 1.12f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                rotate(degrees = -spin * 0.85f + 58f, pivot = center) {
                    drawArc(
                        color = secondaryColor.copy(alpha = 0.78f),
                        startAngle = 40f,
                        sweepAngle = 225f,
                        useCenter = false,
                        topLeft = Offset(center.x - baseR * 1.12f, center.y - baseR * 0.65f),
                        size = androidx.compose.ui.geometry.Size(baseR * 2.24f, baseR * 1.30f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Core glossy 3D orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            primaryColor.copy(alpha = 0.92f),
                            secondaryColor.copy(alpha = 0.85f),
                            Color(0xFF0A1024)
                        ),
                        center = Offset(center.x - baseR * 0.28f, center.y - baseR * 0.28f),
                        radius = baseR * 1.25f
                    ),
                    radius = baseR,
                    center = center
                )

                // Orbiting energy particles
                val count = if (state == SphereState.SPEAKING) 14 else 9
                for (i in 0 until count) {
                    val angle = ((spin * 1.2f + i * (360f / count)) * PI / 180.0).toFloat()
                    val dist = baseR * (1.12f + 0.14f * sin(angle * 2f))
                    val px = center.x + cos(angle) * dist
                    val py = center.y + sin(angle) * dist * 0.72f
                    drawCircle(
                        color = if (i % 2 == 0) primaryColor else secondaryColor,
                        radius = if (state == SphereState.SPEAKING) 3.5.dp.toPx() else 2.5.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = primaryColor.copy(alpha = 0.16f)
        ) {
            Text(
                text = "● ${state.label}",
                color = primaryColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}
