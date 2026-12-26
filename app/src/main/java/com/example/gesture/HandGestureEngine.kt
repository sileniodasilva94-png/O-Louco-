package com.example.gesture

import android.graphics.ImageFormat
import androidx.camera.core.ImageProxy
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class HandGestureType(val label: String) {
    NONE("Sem mão visível"),
    POINT("Apontar (mover cursor)"),
    PINCH_GRAB("Pinça (clicar / pegar)"),
    OPEN_RELEASE("Mão aberta (soltar)"),
    ROTATE("Girar mão (rodar 3D)"),
    ZOOM("Duas mãos (zoom)")
}

data class TrackedHandPoint(
    val normX: Float, // 0..1 mirrored for natural front-camera control
    val normY: Float, // 0..1
    val boxLeft: Float,
    val boxTop: Float,
    val boxRight: Float,
    val boxBottom: Float,
    val compactness: Float,
    val areaFraction: Float
)

data class HandTrackingState(
    val active: Boolean = false,
    val hands: List<TrackedHandPoint> = emptyList(),
    val cursorX: Float = 0.5f,
    val cursorY: Float = 0.5f,
    val gesture: HandGestureType = HandGestureType.NONE,
    val rotateDeltaX: Float = 0f,
    val rotateDeltaY: Float = 0f,
    val zoomDelta: Float = 0f,
    val clickTriggered: Boolean = false
)

/**
 * Lightweight, 32-bit-safe, 100% offline YCrCb skin-region dual-hand tracker for CameraX ImageAnalysis.
 * Works smoothly on armeabi-v7a devices without crashing or downloading heavy native .so bundles.
 */
class HandGestureProcessor {
    private var prevPrimaryX: Float? = null
    private var prevPrimaryY: Float? = null
    private var prevTwoHandDist: Float? = null
    private var prevGesture: HandGestureType = HandGestureType.NONE
    private var smoothedX: Float = 0.5f
    private var smoothedY: Float = 0.5f

    fun reset() {
        prevPrimaryX = null
        prevPrimaryY = null
        prevTwoHandDist = null
        prevGesture = HandGestureType.NONE
    }

    /**
     * Pure testable classifier from 0, 1, or 2 detected hand blobs to cursor/gesture deltas.
     */
    fun classifyFromHands(rawHands: List<TrackedHandPoint>): HandTrackingState {
        if (rawHands.isEmpty()) {
            prevPrimaryX = null
            prevPrimaryY = null
            prevTwoHandDist = null
            prevGesture = HandGestureType.NONE
            return HandTrackingState(active = true, cursorX = smoothedX, cursorY = smoothedY, gesture = HandGestureType.NONE)
        }

        val sorted = rawHands.sortedByDescending { it.areaFraction }.take(2)
        val primary = sorted.first()

        // Smooth cursor so hand jitter never makes buttons hard to tap
        smoothedX = smoothedX * 0.62f + primary.normX * 0.38f
        smoothedY = smoothedY * 0.62f + primary.normY * 0.38f

        var rotDx = 0f
        var rotDy = 0f
        var zoomDelta = 0f
        var click = false

        val gesture = if (sorted.size >= 2) {
            val h2 = sorted[1]
            val dist = hypot(primary.normX - h2.normX, primary.normY - h2.normY)
            val prevD = prevTwoHandDist
            if (prevD != null) {
                val delta = dist - prevD
                if (abs(delta) > 0.015f) {
                    zoomDelta = delta * 2.2f
                }
            }
            prevTwoHandDist = dist
            prevPrimaryX = primary.normX
            prevPrimaryY = primary.normY
            HandGestureType.ZOOM
        } else {
            prevTwoHandDist = null
            val px = prevPrimaryX
            val py = prevPrimaryY
            val moveX = if (px != null) primary.normX - px else 0f
            val moveY = if (py != null) primary.normY - py else 0f
            prevPrimaryX = primary.normX
            prevPrimaryY = primary.normY

            val speed = hypot(moveX, moveY)
            when {
                primary.compactness >= 0.56f && primary.areaFraction in 0.015f..0.11f -> {
                    click = prevGesture != HandGestureType.PINCH_GRAB
                    if (speed > 0.018f) {
                        rotDx = moveX * 3.8f
                        rotDy = moveY * 2.4f
                    }
                    HandGestureType.PINCH_GRAB
                }
                primary.areaFraction > 0.115f -> HandGestureType.OPEN_RELEASE
                speed > 0.032f -> {
                    rotDx = moveX * 4.4f
                    rotDy = moveY * 2.8f
                    HandGestureType.ROTATE
                }
                else -> HandGestureType.POINT
            }
        }

        prevGesture = gesture
        return HandTrackingState(
            active = true,
            hands = sorted,
            cursorX = smoothedX.coerceIn(0.03f, 0.97f),
            cursorY = smoothedY.coerceIn(0.03f, 0.97f),
            gesture = gesture,
            rotateDeltaX = rotDx,
            rotateDeltaY = rotDy,
            zoomDelta = zoomDelta,
            clickTriggered = click
        )
    }

    /**
     * Analyzes a YUV_420_888 CameraX frame on a coarse grid (ultra-fast, <8ms on 32-bit Android).
     * Separates left and right screen regions when two hands are raised for pinch-to-zoom.
     */
    fun analyzeFrame(image: ImageProxy): HandTrackingState {
        if (image.format != ImageFormat.YUV_420_888 || image.planes.size < 3) {
            return classifyFromHands(emptyList())
        }
        val width = image.width
        val height = image.height
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val gridW = 24
        val gridH = 18
        val stepX = max(1, width / gridW)
        val stepY = max(1, height / gridH)

        // Track up to two clusters (left half & right half) for dual-hand zoom
        var lCount = 0; var lSumX = 0f; var lSumY = 0f
        var lMinX = 1f; var lMaxX = 0f; var lMinY = 1f; var lMaxY = 0f

        var rCount = 0; var rSumX = 0f; var rSumY = 0f
        var rMinX = 1f; var rMaxX = 0f; var rMinY = 1f; var rMaxY = 0f

        for (gy in 0 until gridH) {
            val y = gy * stepY
            val uvRow = (y / 2) * uPlane.rowStride
            val yRow = y * yPlane.rowStride
            for (gx in 0 until gridW) {
                val x = gx * stepX
                val yIdx = yRow + x * yPlane.pixelStride
                val uvIdx = uvRow + (x / 2) * uPlane.pixelStride
                if (yIdx >= yBuf.limit() || uvIdx >= uBuf.limit() || uvIdx >= vBuf.limit()) continue

                val lum = yBuf.get(yIdx).toInt() and 0xFF
                val cb = uBuf.get(uvIdx).toInt() and 0xFF
                val cr = vBuf.get(uvIdx).toInt() and 0xFF

                // Standard YCbCr skin-tone cluster (works broadly across skin tones in indoor lighting)
                val isSkin = lum in 55..245 && cb in 77..127 && cr in 133..175
                if (isSkin) {
                    // Mirror X for natural front-camera cursor movement
                    val nx = 1f - (gx.toFloat() / gridW)
                    val ny = gy.toFloat() / gridH
                    if (nx < 0.5f) {
                        lCount++
                        lSumX += nx; lSumY += ny
                        lMinX = min(lMinX, nx); lMaxX = max(lMaxX, nx)
                        lMinY = min(lMinY, ny); lMaxY = max(lMaxY, ny)
                    } else {
                        rCount++
                        rSumX += nx; rSumY += ny
                        rMinX = min(rMinX, nx); rMaxX = max(rMaxX, nx)
                        rMinY = min(rMinY, ny); rMaxY = max(rMaxY, ny)
                    }
                }
            }
        }

        val totalCells = (gridW * gridH).toFloat()
        val detected = mutableListOf<TrackedHandPoint>()
        if (lCount >= 6) {
            val boxArea = max(0.01f, (lMaxX - lMinX) * (lMaxY - lMinY))
            val frac = lCount / totalCells
            detected.add(
                TrackedHandPoint(
                    normX = lSumX / lCount,
                    normY = lSumY / lCount,
                    boxLeft = lMinX, boxTop = lMinY, boxRight = lMaxX, boxBottom = lMaxY,
                    compactness = (frac / boxArea).coerceIn(0f, 1f),
                    areaFraction = frac
                )
            )
        }
        if (rCount >= 6) {
            val boxArea = max(0.01f, (rMaxX - rMinX) * (rMaxY - rMinY))
            val frac = rCount / totalCells
            detected.add(
                TrackedHandPoint(
                    normX = rSumX / rCount,
                    normY = rSumY / rCount,
                    boxLeft = rMinX, boxTop = rMinY, boxRight = rMaxX, boxBottom = rMaxY,
                    compactness = (frac / boxArea).coerceIn(0f, 1f),
                    areaFraction = frac
                )
            )
        }
        return classifyFromHands(detected)
    }
}
