package com.example.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pure on-device MP4 (H.264) video reel creator using Android MediaCodec + MediaMuxer.
 * Fetches a real AI keyframe image from Pollinations when online (or renders a clean sci-fi
 * procedural background when offline), animates smooth zoom + waveform bars + captions,
 * and saves directly to Movies/RaphaelAI for instant in-app playback.
 */
object RaphaelVideoMaker {

    private const val MIME_TYPE = "video/avc"
    private const val FPS = 15
    private const val IFRAME_INTERVAL = 2

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .build()

    suspend fun generateVideoMp4(
        context: Context,
        title: String,
        style: String,
        aspectRatio: String,
        durationSeconds: Int = 8
    ): Result<GeneratedMediaResult> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        runCatching {
            val (width, height) = when {
                aspectRatio.contains("16:9") -> 640 to 360
                aspectRatio.contains("1:1") -> 480 to 480
                else -> 360 to 640 // 9:16 vertical reel (fast & reliable on 32-bit Android!)
            }
            val safeDuration = durationSeconds.coerceIn(5, 14)
            val totalFrames = safeDuration * FPS

            val bgBitmap = fetchKeyframeBitmap(title, style, width, height)
                ?: createProceduralBackdrop(width, height, style)

            tempFile = File(context.cacheDir, "raphael_vid_${System.currentTimeMillis()}.mp4")

            val format = MediaFormat.createVideoFormat(MIME_TYPE, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, 900_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, IFRAME_INTERVAL)
            }

            codec = MediaCodec.createEncoderByType(MIME_TYPE)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(tempFile!!.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var trackIndex = -1

            val frameBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frameBmp)
            val argb = IntArray(width * height)
            val nv12 = ByteArray(width * height * 3 / 2)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (width * 0.068f).coerceAtLeast(22f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(8f, 0f, 3f, Color.BLACK)
            }
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00D9FF")
                textSize = (width * 0.036f).coerceAtLeast(13f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#10B981")
            }

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    val inIdx = codec!!.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        codec!!.queueInputBuffer(
                            inIdx, 0, 0,
                            totalFrames * 1_000_000L / FPS,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                    }
                }
                while (true) {
                    val outIdx = codec!!.dequeueOutputBuffer(bufferInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer!!.addTrack(codec!!.outputFormat)
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec!!.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 && muxerStarted) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer!!.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                            codec!!.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (f in 0 until totalFrames) {
                val progress = f.toFloat() / totalFrames.coerceAtLeast(1)
                renderFrame(
                    canvas = canvas,
                    bg = bgBitmap,
                    w = width,
                    h = height,
                    progress = progress,
                    title = title,
                    style = style,
                    overlayPaint = overlayPaint,
                    badgePaint = badgePaint,
                    titlePaint = titlePaint,
                    wavePaint = wavePaint
                )
                frameBmp.getPixels(argb, 0, width, 0, 0, width, height)
                encodeArgbToNV12(nv12, argb, width, height)

                val inIdx = codec.dequeueInputBuffer(15_000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        inBuf.clear()
                        val copyLen = minOf(nv12.size, inBuf.remaining())
                        inBuf.put(nv12, 0, copyLen)
                        val ptsUs = f * 1_000_000L / FPS
                        codec.queueInputBuffer(inIdx, 0, copyLen, ptsUs, 0)
                    }
                }
                drainEncoder(endOfStream = false)
            }
            drainEncoder(endOfStream = true)

            codec.stop()
            codec.release()
            codec = null
            if (muxerStarted) {
                muxer.stop()
            }
            muxer.release()
            muxer = null
            frameBmp.recycle()
            bgBitmap.recycle()

            val safeName = title.replace(Regex("[^a-zA-Z0-9_]"), "_").take(24).ifBlank { "Video" }
            val fileName = "Raphael_${safeName}_${System.currentTimeMillis()}.mp4"
            val savedUri = saveMp4(context, fileName, tempFile!!)
            tempFile?.delete()

            GeneratedMediaResult(
                uriString = savedUri.toString(),
                displayName = "$title ($style)",
                summary = "Vídeo MP4 real criado (${safeDuration}s • ${width}x${height}) e guardado em Filmes/RaphaelAI.",
                isVideo = true
            )
        }.onFailure {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { tempFile?.delete() }
        }
    }

    private fun renderFrame(
        canvas: Canvas,
        bg: Bitmap,
        w: Int,
        h: Int,
        progress: Float,
        title: String,
        style: String,
        overlayPaint: Paint,
        badgePaint: Paint,
        titlePaint: TextPaint,
        wavePaint: Paint
    ) {
        canvas.drawColor(Color.parseColor("#050811"))
        val scale = 1.0f + progress * 0.14f
        val drawW = w * scale
        val drawH = h * scale
        val dx = (w - drawW) / 2f
        val dy = (h - drawH) / 2f
        canvas.drawBitmap(bg, null, RectF(dx, dy, dx + drawW, dy + drawH), null)

        // Cinematic dark gradient overlay for crisp text legibility
        overlayPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(Color.argb(120, 4, 8, 18), Color.argb(40, 4, 8, 18), Color.argb(215, 4, 8, 18)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), overlayPaint)
        overlayPaint.shader = null

        val pad = w * 0.07f
        canvas.drawText("RAPHAEL AI • ${style.uppercase()}", pad, h * 0.10f, badgePaint)

        // Wrapped title fading in smoothly
        val alpha = ((progress * 4.5f).coerceIn(0f, 1f) * 255).toInt()
        titlePaint.alpha = alpha
        val textWidth = (w - pad * 2).toInt().coerceAtLeast(100)
        val layout = StaticLayout.Builder.obtain(title.take(110), 0, title.take(110).length, titlePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(4)
            .build()
        canvas.save()
        canvas.translate(pad, h * 0.62f)
        layout.draw(canvas)
        canvas.restore()

        // Animated audio-style energy bars along bottom
        val barCount = 16
        val barSpace = (w - pad * 2) / barCount
        val baseY = h * 0.90f
        for (i in 0 until barCount) {
            val amp = abs(sin((progress * 10.0 + i * 0.55).toDouble())).toFloat()
            val bh = (h * 0.015f) + amp * (h * 0.055f)
            val bx = pad + i * barSpace
            canvas.drawRoundRect(
                RectF(bx, baseY - bh, bx + barSpace * 0.62f, baseY),
                4f, 4f, wavePaint
            )
        }
    }

    private fun fetchKeyframeBitmap(title: String, style: String, w: Int, h: Int): Bitmap? = runCatching {
        val prompt = URLEncoder.encode("$title, $style style, cinematic lighting, high detail", "UTF-8")
        val url = "https://image.pollinations.ai/prompt/$prompt?width=$w&height=$h&nologo=true&model=flux"
        val req = Request.Builder().url(url).header("User-Agent", "RaphaelAI/3.6").build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val bytes = resp.body?.bytes() ?: return@runCatching null
            if (bytes.size < 2048) return@runCatching null
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
            if (scaled !== raw) raw.recycle()
            scaled
        }
    }.getOrNull()

    private fun createProceduralBackdrop(w: Int, h: Int, style: String): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val colors = when {
            style.contains("Anime", true) -> intArrayOf(Color.parseColor("#1E1B4B"), Color.parseColor("#7C3AED"), Color.parseColor("#0EA5E9"))
            style.contains("Sci-Fi", true) -> intArrayOf(Color.parseColor("#020617"), Color.parseColor("#0369A1"), Color.parseColor("#00D9FF"))
            else -> intArrayOf(Color.parseColor("#050811"), Color.parseColor("#0F172A"), Color.parseColor("#10B981"))
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors, null, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        return bmp
    }

    private fun encodeArgbToNV12(yuv420: ByteArray, argb: IntArray, width: Int, height: Int) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        var index = 0
        for (j in 0 until height) {
            for (i in 0 until width) {
                val color = argb[index++]
                val r = (color shr 16) and 0xFF
                val g = (color shr 8) and 0xFF
                val b = color and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                yuv420[yIndex++] = y.coerceIn(0, 255).toByte()
                if (j % 2 == 0 && i % 2 == 0 && uvIndex + 1 < yuv420.size) {
                    yuv420[uvIndex++] = u.coerceIn(0, 255).toByte()
                    yuv420[uvIndex++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
    }

    private fun saveMp4(context: Context, fileName: String, src: File): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/RaphaelAI")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(src).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri
            }
        }
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "RaphaelAI").apply { mkdirs() }
        val dst = File(dir, fileName)
        src.copyTo(dst, overwrite = true)
        return Uri.fromFile(dst)
    }
}
