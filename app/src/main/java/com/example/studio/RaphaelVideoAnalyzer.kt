package com.example.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class VideoInspectionResult(
    val ok: Boolean,
    val errorMessage: String? = null,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val hasAudio: Boolean = false,
    val mimeType: String = "",
    val bitrateKbps: Int = 0,
    val framesExtracted: Int = 0,
    val metadataSummary: String = "",
    val storyboardBitmap: Bitmap? = null
)

/**
 * Pure on-device video inspector that extracts real metadata and evenly-spaced keyframe
 * snapshots (start, middle, end) via [MediaMetadataRetriever], stitching them into a single
 * compact storyboard [Bitmap] for fast multimodal AI analysis on 32-bit and 64-bit devices.
 *
 * Uses Android's zero-permission Photo Picker / SAF URIs — no broad storage permissions needed.
 */
object RaphaelVideoAnalyzer {

    suspend fun inspectVideo(context: Context, uri: Uri): VideoInspectionResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context.applicationContext, uri)

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                ?.equals("yes", ignoreCase = true) == true
            val mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull() ?: 0L

            val (displayW, displayH) = if (rotation == 90 || rotation == 270) {
                rawHeight to rawWidth
            } else {
                rawWidth to rawHeight
            }

            // Pick 3 representative timeline moments: start (~12%), middle (~50%), end (~86%)
            val durationUs = durationMs * 1000L
            val timestampsUs = if (durationUs > 500_000L) {
                listOf(
                    (durationUs * 0.12).toLong(),
                    (durationUs * 0.50).toLong(),
                    (durationUs * 0.86).toLong()
                )
            } else {
                listOf(0L)
            }

            val frames = mutableListOf<Pair<String, Bitmap>>()
            val labels = listOf("INÍCIO", "MEIO", "FIM")
            for ((idx, tsUs) in timestampsUs.withIndex()) {
                val rawFrame = runCatching {
                    retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull() ?: continue
                val secLabel = "${labels.getOrElse(idx) { "CENA ${idx + 1}" }} (${formatDuration(tsUs / 1000L)})"
                frames.add(secLabel to scaleDown(rawFrame, maxSide = 420))
                if (rawFrame.width > 420 || rawFrame.height > 420) {
                    runCatching { rawFrame.recycle() }
                }
            }

            val storyboard = if (frames.isNotEmpty()) buildStoryboardBitmap(frames) else null
            frames.forEach { (_, bmp) -> if (!bmp.isRecycled) runCatching { bmp.recycle() } }

            val durText = formatDuration(durationMs)
            val audioText = if (hasAudio) "com áudio" else "sem áudio"
            val resText = if (displayW > 0 && displayH > 0) "${displayW}×${displayH}" else "resolução desconhecida"
            val brKbps = (bitrateBps / 1000L).toInt()
            val brText = if (brKbps > 0) "$brKbps kbps" else "bitrate automático"
            val summary = "Duração: $durText • Resolução: $resText • $audioText • $brText" +
                if (mimeType.isNotBlank()) " • $mimeType" else ""

            VideoInspectionResult(
                ok = storyboard != null || durationMs > 0L,
                durationMs = durationMs,
                width = displayW,
                height = displayH,
                hasAudio = hasAudio,
                mimeType = mimeType,
                bitrateKbps = brKbps,
                framesExtracted = frames.size,
                metadataSummary = summary,
                storyboardBitmap = storyboard
            )
        } catch (e: Exception) {
            VideoInspectionResult(
                ok = false,
                errorMessage = e.localizedMessage ?: "Não foi possível ler este ficheiro de vídeo."
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val largest = maxOf(src.width, src.height)
        if (largest <= maxSide) return src.copy(Bitmap.Config.ARGB_8888, false)
        val ratio = maxSide.toFloat() / largest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun buildStoryboardBitmap(frames: List<Pair<String, Bitmap>>): Bitmap {
        val cellW = 380
        val cellH = 300
        val headerH = 34
        val gap = 10
        val totalW = frames.size * cellW + (frames.size + 1) * gap
        val totalH = cellH + headerH + gap * 2

        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.parseColor("#0A0F1F"))

        val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11223E")
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00D9FF")
            textSize = 20f
            isFakeBoldText = true
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F4E78")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        frames.forEachIndexed { idx, (label, bmp) ->
            val left = gap + idx * (cellW + gap)
            val top = gap
            canvas.drawRect(left.toFloat(), top.toFloat(), (left + cellW).toFloat(), (top + headerH).toFloat(), labelBgPaint)
            canvas.drawText(label, left + 10f, top + 24f, textPaint)

            val imgTop = top + headerH
            val dst = fitCenterRect(bmp.width, bmp.height, left, imgTop, cellW, cellH)
            canvas.drawBitmap(bmp, null, dst, null)
            canvas.drawRect(left.toFloat(), top.toFloat(), (left + cellW).toFloat(), (imgTop + cellH).toFloat(), borderPaint)
        }
        return out
    }

    private fun fitCenterRect(srcW: Int, srcH: Int, left: Int, top: Int, boxW: Int, boxH: Int): Rect {
        val scale = minOf(boxW.toFloat() / srcW.coerceAtLeast(1), boxH.toFloat() / srcH.coerceAtLeast(1))
        val w = (srcW * scale).toInt()
        val h = (srcH * scale).toInt()
        val x = left + (boxW - w) / 2
        val y = top + (boxH - h) / 2
        return Rect(x, y, x + w, y + h)
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", mins, secs)
        }
    }
}
