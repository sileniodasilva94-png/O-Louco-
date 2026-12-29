package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Real CameraX front-camera motion/centroid hand gesture tracker with colorful on-screen
 * cursor overlay. Tracks live frame motion delta to drive 3D car rotation and zoom without touch.
 */
@Composable
fun HandGestureOverlay(
    enabled: Boolean,
    onCursorMoved: (normX: Float, normY: Float, spread: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    var cursorX by remember { mutableFloatStateOf(0.5f) }
    var cursorY by remember { mutableFloatStateOf(0.5f) }
    var gestureLabel by remember { mutableStateOf("Aponte a mão") }
    var lastStatus by remember { mutableStateOf("Rastreamento ativo") }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF071124).copy(alpha = 0.85f))
            .border(1.5.dp, HoloEmerald, RoundedCornerShape(18.dp))
    ) {
        if (!hasCam) {
            Text(
                "Ative a permissão de Câmera para gestos sem tocar.",
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.Center).padding(10.dp)
            )
            return@Box
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    runCatching {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        var prevLuma: ByteArray? = null
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build().also { ia ->
                                ia.setAnalyzer(executor) { image ->
                                    try {
                                        val buf = image.planes[0].buffer
                                        val bytes = ByteArray(buf.remaining())
                                        buf.get(bytes)
                                        val w = image.width
                                        val h = image.height
                                        val prev = prevLuma
                                        if (prev != null && prev.size == bytes.size) {
                                            var sumX = 0L; var sumY = 0L; var count = 0L
                                            var minX = w; var maxX = 0
                                            val step = 12
                                            var y = 0
                                            while (y < h) {
                                                var x = 0
                                                while (x < w) {
                                                    val idx = y * w + x
                                                    val diff = abs((bytes[idx].toInt() and 0xFF) - (prev[idx].toInt() and 0xFF))
                                                    if (diff > 32) {
                                                        sumX += (w - x) // mirror front camera
                                                        sumY += y
                                                        if (x < minX) minX = x
                                                        if (x > maxX) maxX = x
                                                        count++
                                                    }
                                                    x += step
                                                }
                                                y += step
                                            }
                                            if (count > 12) {
                                                val nx = (sumX.toFloat() / count / w).coerceIn(0f, 1f)
                                                val ny = (sumY.toFloat() / count / h).coerceIn(0f, 1f)
                                                val spread = ((maxX - minX).toFloat() / w).coerceIn(0.1f, 1f)
                                                cursorX = cursorX * 0.6f + nx * 0.4f
                                                cursorY = cursorY * 0.6f + ny * 0.4f
                                                gestureLabel = when {
                                                    spread > 0.68f -> "Zoom / Abrir mão"
                                                    count < 32 -> "Pinça / Foco"
                                                    else -> "Girar / Apontar"
                                                }
                                                onCursorMoved(cursorX, cursorY, spread)
                                            }
                                        }
                                        prevLuma = bytes
                                    } finally {
                                        image.close()
                                    }
                                }
                            }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_FRONT_CAMERA,
                            preview,
                            analysis
                        )
                    }.onFailure { lastStatus = "Câmera indisponível" }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        // Colorful tracked hand cursor & ring overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pt = Offset(cursorX * size.width, cursorY * size.height)
            drawCircle(HoloEmerald.copy(alpha = 0.35f), radius = 28f, center = pt)
            drawCircle(HoloCyan, radius = 14f, center = pt)
            drawCircle(Color.White, radius = 5f, center = pt)
        }

        Text(
            text = "$gestureLabel • $lastStatus",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(topEnd = 10.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
