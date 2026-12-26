package com.example.workshop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class HitTarget(
    val part: CarSystemPart,
    val center: Offset,
    val radius: Float
)

/**
 * Interactive Iron-Man style 3D mechanical car builder canvas.
 * Supports:
 * - Touch drag rotation in all directions & pinch zoom
 * - External hand-gesture rotation / zoom / pinch-click deltas
 * - Animated assembly/disassembly (explodedFactor 0f..1f)
 * - X-Ray translucent interior view
 * - All 9 separate mechanical systems clickable directly on the 3D model
 */
@Composable
fun MechanicalCar3DCanvas(
    carColorHex: String,
    wheelStyle: WheelStyleOption,
    engineType: EngineTypeOption,
    explodedFactor: Float,
    xRayEnabled: Boolean,
    selectedPart: CarSystemPart?,
    autoSpin: Boolean,
    externalYawDelta: Float = 0f,
    externalPitchDelta: Float = 0f,
    externalZoomDelta: Float = 0f,
    onSelectPart: (CarSystemPart) -> Unit,
    modifier: Modifier = Modifier
) {
    var yaw by remember { mutableFloatStateOf(0.62f) }
    var pitch by remember { mutableFloatStateOf(0.28f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var floatPhase by remember { mutableFloatStateOf(0f) }

    val hitTargets = remember { mutableStateListOf<HitTarget>() }
    val bodyColor = remember(carColorHex) { Car3DMath.parseCarColor(carColorHex) }

    // Apply live camera hand-gesture deltas smoothly
    LaunchedEffect(externalYawDelta, externalPitchDelta, externalZoomDelta) {
        if (externalYawDelta != 0f || externalPitchDelta != 0f || externalZoomDelta != 0f) {
            yaw += externalYawDelta
            pitch = (pitch + externalPitchDelta).coerceIn(-0.85f, 1.05f)
            zoom = (zoom + externalZoomDelta).coerceIn(0.65f, 1.85f)
        }
    }

    // Gentle Iron-Man turntable spin & floating hover animation when disassembled
    LaunchedEffect(autoSpin, explodedFactor) {
        while (true) {
            kotlinx.coroutines.delay(32L)
            floatPhase += 0.06f
            if (autoSpin) {
                yaw += 0.0085f
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    yaw += pan.x * 0.0085f
                    pitch = (pitch + pan.y * 0.007f).coerceIn(-0.85f, 1.05f)
                    zoom = (zoom * gestureZoom).coerceIn(0.65f, 1.85f)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    yaw += dragAmount.x * 0.01f
                    pitch = (pitch + dragAmount.y * 0.008f).coerceIn(-0.85f, 1.05f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val hit = hitTargets
                        .filter { hypot(it.center.x - tapOffset.x, it.center.y - tapOffset.y) <= it.radius }
                        .minByOrNull { hypot(it.center.x - tapOffset.x, it.center.y - tapOffset.y) }
                    if (hit != null) {
                        onSelectPart(hit.part)
                    }
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f + size.height * 0.04f
        val scale = minOf(size.width, size.height) * 0.255f * zoom

        // Glowing Iron-Man holographic platform grid beneath the car
        drawPlatformRings(cx, cy + scale * 0.68f, scale * 1.45f, bodyColor)

        // Outer translucent aerodynamic car shell (fades smoothly in X-Ray or Disassembled mode!)
        val shellAlpha = when {
            xRayEnabled -> 0.22f
            explodedFactor > 0.2f -> (0.72f - explodedFactor * 0.48f).coerceAtLeast(0.16f)
            else -> 0.72f
        }
        drawCarShell(
            yaw = yaw,
            pitch = pitch,
            scale = scale,
            cx = cx,
            cy = cy,
            bodyColor = bodyColor,
            shellAlpha = shellAlpha,
            xRay = xRayEnabled,
            explodedFactor = explodedFactor
        )

        // Build sortable 3D render entries for all 9 mechanical systems
        val computedHitTargets = mutableListOf<HitTarget>()
        data class PartRenderItem(
            val part: CarSystemPart,
            val center3d: Vec3,
            val proj: Triple<Float, Float, Float>,
            val isMirrorSide: Boolean = false
        )
        val renderItems = mutableListOf<PartRenderItem>()

        CarSystemPart.entries.forEachIndexed { idx, part ->
            val bob = sin(floatPhase + idx * 0.75f) * 0.09f
            val c = Car3DMath.explodedCenter(part, explodedFactor, bob)
            val p = Car3DMath.project(c, yaw, pitch, scale, cx, cy)
            renderItems.add(PartRenderItem(part, c, p))

            // Draw symmetrical opposite-side wheels / brakes / suspension / doors
            if (part == CarSystemPart.RODAS || part == CarSystemPart.FREIOS || part == CarSystemPart.SUSPENSAO || part == CarSystemPart.PORTAS) {
                val mirrorZ = -c.z
                if (part == CarSystemPart.PORTAS) {
                    val mc = Vec3(c.x, c.y, mirrorZ)
                    renderItems.add(PartRenderItem(part, mc, Car3DMath.project(mc, yaw, pitch, scale, cx, cy), true))
                } else {
                    val xPairs = if (part == CarSystemPart.RODAS) listOf(1.25f, -1.25f) else listOf(c.x, -c.x)
                    xPairs.forEach { xPos ->
                        listOf(c.z, -c.z).forEach { zPos ->
                            val mc = Vec3(xPos, c.y, zPos)
                            renderItems.add(PartRenderItem(part, mc, Car3DMath.project(mc, yaw, pitch, scale, cx, cy), true))
                        }
                    }
                }
            }
        }

        // Depth-sort back-to-front so overlapping parts look genuinely 3D
        renderItems.sortedByDescending { it.proj.third }.forEach { item ->
            val isSelected = selectedPart == item.part
            val accent = if (item.part == CarSystemPart.MOTOR) {
                Color(engineType.accentHex)
            } else {
                Color(item.part.accentColorHex)
            }
            val screenCenter = Offset(item.proj.first, item.proj.second)

            when (item.part) {
                CarSystemPart.RODAS -> {
                    draw3DWheel(item.center3d, yaw, pitch, scale, cx, cy, wheelStyle, accent, isSelected)
                }
                CarSystemPart.FREIOS -> {
                    val r = scale * 0.14f
                    drawCircle(color = accent.copy(alpha = if (isSelected) 0.95f else 0.78f), radius = r, center = screenCenter)
                    drawCircle(color = Color.White, radius = r * 0.52f, center = screenCenter, style = Stroke(width = 3f))
                }
                CarSystemPart.SUSPENSAO -> {
                    val top = Car3DMath.project(Vec3(item.center3d.x, item.center3d.y + 0.28f, item.center3d.z), yaw, pitch, scale, cx, cy)
                    val bot = Car3DMath.project(Vec3(item.center3d.x, item.center3d.y - 0.22f, item.center3d.z), yaw, pitch, scale, cx, cy)
                    drawLine(
                        color = accent,
                        start = Offset(top.first, top.second),
                        end = Offset(bot.first, bot.second),
                        strokeWidth = if (isSelected) 11f else 7f
                    )
                    // Coil spring notches
                    for (s in 1..4) {
                        val f = s / 5f
                        val sy = top.second + (bot.second - top.second) * f
                        val sx = top.first + (bot.first - top.first) * f
                        drawLine(
                            color = Color.White.copy(alpha = 0.9f),
                            start = Offset(sx - 8f, sy - 2f),
                            end = Offset(sx + 8f, sy + 2f),
                            strokeWidth = 3f
                        )
                    }
                }
                else -> {
                    draw3DBox(
                        center = item.center3d,
                        hw = item.part.halfW,
                        hh = item.part.halfH,
                        hd = item.part.halfD,
                        yaw = yaw,
                        pitch = pitch,
                        scale = scale,
                        cx = cx,
                        cy = cy,
                        fillColor = accent.copy(alpha = if (isSelected) 0.65f else if (xRayEnabled) 0.42f else 0.34f),
                        edgeColor = if (isSelected) Color.White else accent,
                        strokeWidth = if (isSelected) 5.5f else 2.8f
                    )
                }
            }

            // Glowing connector line back to chassis when exploded / disassembled
            if (explodedFactor > 0.12f && !item.isMirrorSide) {
                val basePt = Car3DMath.project(Vec3(item.part.baseX, item.part.baseY, item.part.baseZ), yaw, pitch, scale, cx, cy)
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(basePt.first, basePt.second),
                    end = screenCenter,
                    strokeWidth = 2.2f
                )
            }

            // Highlight ring for selected part + clickable node
            if (!item.isMirrorSide) {
                val hitR = (scale * maxOf(item.part.halfW, item.part.halfH, 0.25f) * 0.95f).coerceIn(34f, 92f)
                drawCircle(
                    color = if (isSelected) Color.White else accent,
                    radius = if (isSelected) 12f else 8f,
                    center = screenCenter
                )
                if (isSelected) {
                    drawCircle(
                        color = accent.copy(alpha = 0.55f),
                        radius = hitR * 0.65f,
                        center = screenCenter,
                        style = Stroke(width = 4f)
                    )
                }
                computedHitTargets.add(HitTarget(item.part, screenCenter, hitR))
            }
        }

        hitTargets.clear()
        hitTargets.addAll(computedHitTargets)
    }
}

private fun DrawScope.drawPlatformRings(cx: Float, cy: Float, radius: Float, accent: Color) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
            center = Offset(cx, cy),
            radius = radius
        ),
        topLeft = Offset(cx - radius, cy - radius * 0.26f),
        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 0.52f)
    )
    listOf(0.55f, 0.82f, 1.05f).forEachIndexed { idx, mult ->
        val r = radius * mult
        drawOval(
            color = accent.copy(alpha = 0.35f - idx * 0.08f),
            topLeft = Offset(cx - r, cy - r * 0.22f),
            size = androidx.compose.ui.geometry.Size(r * 2f, r * 0.44f),
            style = Stroke(width = 2.2f)
        )
    }
}

private fun DrawScope.draw3DWheel(
    center: Vec3,
    yaw: Float,
    pitch: Float,
    scale: Float,
    cx: Float,
    cy: Float,
    wheelStyle: WheelStyleOption,
    accent: Color,
    isSelected: Boolean
) {
    val p = Car3DMath.project(center, yaw, pitch, scale, cx, cy)
    val screen = Offset(p.first, p.second)
    val r = scale * 0.31f * (5.6f / (5.6f + p.third).coerceAtLeast(1.8f))
    // Tire outer ring
    drawCircle(color = Color(0xFF0E1726), radius = r, center = screen)
    drawCircle(color = if (isSelected) Color.White else accent, radius = r, center = screen, style = Stroke(width = if (isSelected) 6f else 4f))
    // Rim inner ring
    drawCircle(color = accent.copy(alpha = 0.28f), radius = r * 0.68f, center = screen)
    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.64f, center = screen, style = Stroke(width = 2.4f))
    // Dynamic spoke pattern based on chosen WheelStyleOption
    for (i in 0 until wheelStyle.spokeCount) {
        val ang = (2.0 * PI * i) / wheelStyle.spokeCount
        val end = Offset(screen.x + (cos(ang) * r * 0.62f).toFloat(), screen.y + (sin(ang) * r * 0.62f).toFloat())
        drawLine(color = if (isSelected) Color.White else accent, start = screen, end = end, strokeWidth = 3f)
    }
    drawCircle(color = Color(0xFFFFD60A), radius = r * 0.14f, center = screen)
}

private fun DrawScope.drawCarShell(
    yaw: Float,
    pitch: Float,
    scale: Float,
    cx: Float,
    cy: Float,
    bodyColor: Color,
    shellAlpha: Float,
    xRay: Boolean,
    explodedFactor: Float
) {
    val lift = explodedFactor * 0.18f
    // Sleek coupe profile in 3D space (left & right rails)
    val profile = listOf(
        Vec3(-1.82f, -0.18f + lift, 0.78f),
        Vec3(-1.72f, 0.22f + lift, 0.76f),
        Vec3(-1.10f, 0.36f + lift, 0.74f),
        Vec3(-0.55f, 0.78f + lift, 0.62f),
        Vec3(0.45f, 0.76f + lift, 0.62f),
        Vec3(1.05f, 0.28f + lift, 0.74f),
        Vec3(1.82f, 0.12f + lift, 0.76f),
        Vec3(1.88f, -0.22f + lift, 0.78f)
    )

    val leftPts = profile.map { Car3DMath.project(it, yaw, pitch, scale, cx, cy) }
    val rightPts = profile.map { Car3DMath.project(Vec3(it.x, it.y, -it.z), yaw, pitch, scale, cx, cy) }

    // Side body fills
    val sidePathL = Path().apply {
        leftPts.forEachIndexed { i, pt ->
            if (i == 0) moveTo(pt.first, pt.second) else lineTo(pt.first, pt.second)
        }
        close()
    }
    val sidePathR = Path().apply {
        rightPts.forEachIndexed { i, pt ->
            if (i == 0) moveTo(pt.first, pt.second) else lineTo(pt.first, pt.second)
        }
        close()
    }
    drawPath(sidePathR, color = bodyColor.copy(alpha = shellAlpha * 0.30f))
    drawPath(sidePathL, color = bodyColor.copy(alpha = shellAlpha * 0.36f))

    val edgeColor = if (xRay) Color(0xFF00F5FF) else bodyColor
    val edgeWidth = if (xRay) 2.5f else 4f
    drawPath(sidePathR, color = edgeColor.copy(alpha = if (xRay) 0.55f else 0.90f), style = Stroke(width = edgeWidth))
    drawPath(sidePathL, color = edgeColor.copy(alpha = if (xRay) 0.65f else 0.96f), style = Stroke(width = edgeWidth))

    // Cross-ribs connecting left and right body contour
    leftPts.indices.forEach { i ->
        drawLine(
            color = edgeColor.copy(alpha = if (xRay) 0.45f else 0.80f),
            start = Offset(leftPts[i].first, leftPts[i].second),
            end = Offset(rightPts[i].first, rightPts[i].second),
            strokeWidth = 2.4f
        )
    }

    // Glowing LED headlights & taillights
    val headL = Car3DMath.project(Vec3(1.86f, 0.04f + lift, 0.55f), yaw, pitch, scale, cx, cy)
    val headR = Car3DMath.project(Vec3(1.86f, 0.04f + lift, -0.55f), yaw, pitch, scale, cx, cy)
    drawCircle(color = Color(0xFFE0F7FA), radius = 8f, center = Offset(headL.first, headL.second))
    drawCircle(color = Color(0xFFE0F7FA), radius = 8f, center = Offset(headR.first, headR.second))

    val tailL = Car3DMath.project(Vec3(-1.80f, 0.12f + lift, 0.56f), yaw, pitch, scale, cx, cy)
    val tailR = Car3DMath.project(Vec3(-1.80f, 0.12f + lift, -0.56f), yaw, pitch, scale, cx, cy)
    drawCircle(color = Color(0xFFFF1744), radius = 8f, center = Offset(tailL.first, tailL.second))
    drawCircle(color = Color(0xFFFF1744), radius = 8f, center = Offset(tailR.first, tailR.second))
}

private fun DrawScope.draw3DBox(
    center: Vec3,
    hw: Float,
    hh: Float,
    hd: Float,
    yaw: Float,
    pitch: Float,
    scale: Float,
    cx: Float,
    cy: Float,
    fillColor: Color,
    edgeColor: Color,
    strokeWidth: Float
) {
    val corners = listOf(
        Vec3(center.x - hw, center.y - hh, center.z - hd),
        Vec3(center.x + hw, center.y - hh, center.z - hd),
        Vec3(center.x + hw, center.y + hh, center.z - hd),
        Vec3(center.x - hw, center.y + hh, center.z - hd),
        Vec3(center.x - hw, center.y - hh, center.z + hd),
        Vec3(center.x + hw, center.y - hh, center.z + hd),
        Vec3(center.x + hw, center.y + hh, center.z + hd),
        Vec3(center.x - hw, center.y + hh, center.z + hd)
    ).map {
        val p = Car3DMath.project(it, yaw, pitch, scale, cx, cy)
        Offset(p.first, p.second)
    }
    val edges = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 0,
        4 to 5, 5 to 6, 6 to 7, 7 to 4,
        0 to 4, 1 to 5, 2 to 6, 3 to 7
    )
    // Soft translucent top face fill
    val frontFace = Path().apply {
        moveTo(corners[4].x, corners[4].y)
        lineTo(corners[5].x, corners[5].y)
        lineTo(corners[6].x, corners[6].y)
        lineTo(corners[7].x, corners[7].y)
        close()
    }
    drawPath(frontFace, color = fillColor)
    edges.forEach { (a, b) ->
        drawLine(color = edgeColor, start = corners[a], end = corners[b], strokeWidth = strokeWidth)
    }
}
