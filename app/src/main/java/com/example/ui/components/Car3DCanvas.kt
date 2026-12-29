package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.openjarvis.CarPartSpec
import com.example.openjarvis.OpenJarvisCatalog
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive 3D-projected colored mechanical car rendered on Compose Canvas.
 * Supports smooth rotation (touch drag or hand gestures), zoom, MONTAR/DESMONTAR
 * exploded view animation, Raio-X wireframe mode, and direct tap selection of all 9 systems.
 */
@Composable
fun Car3DCanvas(
    carColor: Color,
    explodedTarget: Float,
    xRayEnabled: Boolean,
    rotYDeg: Float,
    rotXDeg: Float,
    zoom: Float,
    selectedPartId: String,
    onRotateDelta: (dx: Float, dy: Float) -> Unit,
    onPartTapped: (CarPartSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val exploded by animateFloatAsState(
        targetValue = explodedTarget.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 200f),
        label = "carExplode"
    )
    val textMeasurer = rememberTextMeasurer()
    val partScreenCenters = remember { mutableStateMapOf<String, Offset>() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E1D3B), Color(0xFF050A16))
                )
            )
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onRotateDelta(drag.x * 0.55f, drag.y * 0.35f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val hit = OpenJarvisCatalog.carParts.minByOrNull { spec ->
                        val p = partScreenCenters[spec.id] ?: Offset(-9999f, -9999f)
                        hypot(p.x - tapOffset.x, p.y - tapOffset.y)
                    }
                    if (hit != null) {
                        val center = partScreenCenters[hit.id]
                        if (center != null && hypot(center.x - tapOffset.x, center.y - tapOffset.y) < 110f) {
                            onPartTapped(hit)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f + 10f
            val scale = (minOf(w, h) * 0.32f) * zoom.coerceIn(0.65f, 1.8f)

            val radY = Math.toRadians(rotYDeg.toDouble())
            val radX = Math.toRadians(rotXDeg.toDouble())
            val cosY = cos(radY); val sinY = sin(radY)
            val cosX = cos(radX); val sinX = sin(radX)

            fun project(x: Float, y: Float, z: Float): Pair<Offset, Float> {
                val rx = x * cosY - z * sinY
                val rz1 = x * sinY + z * cosY
                val ry = y * cosX - rz1 * sinX
                val rz = y * sinX + rz1 * cosX
                val persp = 4.2f / (4.2f + rz.toFloat() * 0.55f)
                return Offset(cx + (rx * persp * scale).toFloat(), cy + (ry * persp * scale).toFloat()) to rz.toFloat()
            }

            // Blueprint floor grid
            for (g in -3..3) {
                val p1 = project(g * 0.65f, 0.72f, -2.0f).first
                val p2 = project(g * 0.65f, 0.72f, 2.0f).first
                drawLine(Color(0xFF1E3A5F).copy(alpha = 0.45f), p1, p2, strokeWidth = 1.2f)
                val q1 = project(-2.0f, 0.72f, g * 0.65f).first
                val q2 = project(2.0f, 0.72f, g * 0.65f).first
                drawLine(Color(0xFF1E3A5F).copy(alpha = 0.45f), q1, q2, strokeWidth = 1.2f)
            }

            // Outer car body chassis wireframe / silhouette
            val bodyAlpha = if (xRayEnabled) 0.20f else 0.72f
            val chassisCorners = listOf(
                Triple(-0.85f, 0.35f, -1.65f), Triple(0.85f, 0.35f, -1.65f),
                Triple(0.85f, 0.35f, 1.65f), Triple(-0.85f, 0.35f, 1.65f),
                Triple(-0.82f, -0.15f, -1.55f), Triple(0.82f, -0.15f, -1.55f),
                Triple(0.78f, -0.15f, 1.55f), Triple(-0.78f, -0.15f, 1.55f),
                Triple(-0.62f, -0.68f, -0.85f), Triple(0.62f, -0.68f, -0.85f),
                Triple(0.62f, -0.68f, 0.35f), Triple(-0.62f, -0.68f, 0.35f)
            ).map { project(it.first, it.second, it.third).first }

            val roofPath = Path().apply {
                moveTo(chassisCorners[8].x, chassisCorners[8].y)
                lineTo(chassisCorners[9].x, chassisCorners[9].y)
                lineTo(chassisCorners[10].x, chassisCorners[10].y)
                lineTo(chassisCorners[11].x, chassisCorners[11].y)
                close()
            }
            drawPath(roofPath, color = carColor.copy(alpha = bodyAlpha * 0.55f))
            drawPath(roofPath, color = carColor.copy(alpha = if (xRayEnabled) 0.95f else 0.85f), style = Stroke(2.2f))

            val edges = listOf(
                0 to 1, 1 to 2, 2 to 3, 3 to 0,
                4 to 5, 5 to 6, 6 to 7, 7 to 4,
                0 to 4, 1 to 5, 2 to 6, 3 to 7,
                4 to 8, 5 to 9, 6 to 10, 7 to 11,
                8 to 9, 9 to 10, 10 to 11, 11 to 8
            )
            edges.forEach { (a, b) ->
                drawLine(
                    color = carColor.copy(alpha = if (xRayEnabled) 0.90f else 0.65f),
                    start = chassisCorners[a],
                    end = chassisCorners[b],
                    strokeWidth = if (xRayEnabled) 2.6f else 2.0f
                )
            }

            // Draw the 4 wheels
            val wheelOffset = exploded * 0.95f
            listOf(
                Triple(-0.92f - wheelOffset, 0.42f, 1.05f),
                Triple(0.92f + wheelOffset, 0.42f, 1.05f),
                Triple(-0.92f - wheelOffset, 0.42f, -1.05f),
                Triple(0.92f + wheelOffset, 0.42f, -1.05f)
            ).forEach { (wx, wy, wz) ->
                val p = project(wx, wy, wz).first
                drawCircle(Color(0xFF1E293B), radius = scale * 0.25f, center = p)
                drawCircle(Color(0xFF38BDF8), radius = scale * 0.25f, center = p, style = Stroke(3.2f))
                drawCircle(carColor.copy(alpha = 0.85f), radius = scale * 0.11f, center = p)
            }

            // Depth-sorted interactive mechanical systems
            val baseCoords = mapOf(
                "motor" to Triple(0f, -0.05f, 1.05f),
                "rodas" to Triple(0.92f, 0.42f, 1.05f),
                "freios" to Triple(-0.80f, 0.40f, 0.95f),
                "suspensao" to Triple(0f, 0.42f, 0.95f),
                "cambio" to Triple(0f, 0.12f, 0.05f),
                "direcao" to Triple(-0.35f, -0.22f, 0.45f),
                "bateria" to Triple(0.42f, -0.10f, 0.72f),
                "portas" to Triple(0.88f, -0.12f, -0.15f),
                "interior" to Triple(0f, -0.35f, -0.20f)
            )

            val projectedParts = OpenJarvisCatalog.carParts.map { spec ->
                val b = baseCoords[spec.id] ?: Triple(0f, 0f, 0f)
                val px = b.first + spec.explodeOffsetX * exploded
                val py = b.second + spec.explodeOffsetY * exploded
                val pz = b.third + spec.explodeOffsetZ * exploded
                val (pt, depth) = project(px, py, pz)
                partScreenCenters[spec.id] = pt
                Triple(spec, pt, depth)
            }.sortedByDescending { it.third }

            projectedParts.forEach { (spec, pt, _) ->
                val isSelected = spec.id == selectedPartId
                val color = Color(spec.colorHex)
                val nodeRadius = if (isSelected) scale * 0.22f else scale * 0.16f

                // Connecting leader line when exploded
                if (exploded > 0.12f) {
                    val b = baseCoords[spec.id] ?: Triple(0f, 0f, 0f)
                    val origin = project(b.first, b.second, b.third).first
                    drawLine(color.copy(alpha = 0.55f), origin, pt, strokeWidth = 1.6f)
                }

                // Glowing module box
                drawRoundRect(
                    color = color.copy(alpha = if (isSelected) 0.92f else if (xRayEnabled) 0.80f else 0.62f),
                    topLeft = Offset(pt.x - nodeRadius, pt.y - nodeRadius * 0.7f),
                    size = Size(nodeRadius * 2f, nodeRadius * 1.4f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = if (isSelected) Color.White else color,
                    topLeft = Offset(pt.x - nodeRadius, pt.y - nodeRadius * 0.7f),
                    size = Size(nodeRadius * 2f, nodeRadius * 1.4f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(if (isSelected) 3.2f else 1.5f)
                )

                if (exploded > 0.28f || isSelected || xRayEnabled) {
                    val measured = textMeasurer.measure(
                        text = spec.name,
                        style = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                    drawText(
                        measured,
                        topLeft = Offset(pt.x - measured.size.width / 2f, pt.y - nodeRadius * 0.7f - measured.size.height - 2f)
                    )
                }
            }
        }
    }
}
