package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.gesture.HandGestureProcessor
import com.example.gesture.HandGestureType
import com.example.gesture.HandTrackingState
import java.util.concurrent.Executors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Big colorful ON/OFF button for touchless camera hand-gesture control.
 */
@Composable
fun HandGestureToggleButton(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggle(true)
    }

    val bgColor = if (enabled) Color(0xFF00C853) else Color(0xFFFF006E)
    Button(
        onClick = {
            if (enabled) {
                onToggle(false)
            } else {
                val hasCam = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasCam) {
                    onToggle(true)
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        },
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bgColor,
            contentColor = Color.White
        ),
        modifier = modifier
            .height(52.dp)
            .testTag("hand_gesture_toggle_btn")
    ) {
        Icon(
            imageVector = if (enabled) Icons.Default.BackHand else Icons.Default.PanTool,
            contentDescription = if (enabled) "Desligar gesto de mão" else "Ligar gesto de mão",
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (enabled) "GESTO DE MÃO: LIGADO" else "LIGAR GESTO DE MÃO",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Live CameraX preview overlay with colorful glowing tracked hand skeleton, cursor dot, and gesture badge.
 * Works offline on 32-bit Android without heavy native dependencies.
 */
@Composable
fun HandGestureCameraOverlay(
    enabled: Boolean,
    onTrackingUpdate: (HandTrackingState) -> Unit,
    onDisable: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var trackingState by remember { mutableStateOf(HandTrackingState(active = true)) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val processor = remember { HandGestureProcessor() }
    val executor = remember { Executors.newSingleThreadExecutor() }

    val hasCameraPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            cameraError = "Permissão de câmera necessária para rastrear a mão."
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            processor.reset()
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(hasCameraPermission, lifecycleOwner) {
        var boundProvider: ProcessCameraProvider? = null
        if (hasCameraPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                runCatching {
                    val provider = future.get()
                    boundProvider = provider
                    provider.unbindAll()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { ia ->
                            ia.setAnalyzer(executor) { proxy ->
                                try {
                                    val st = processor.analyzeFrame(proxy)
                                    ContextCompat.getMainExecutor(context).execute {
                                        trackingState = st
                                        onTrackingUpdate(st)
                                    }
                                } finally {
                                    proxy.close()
                                }
                            }
                        }
                    val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                    cameraError = null
                }.onFailure { e ->
                    cameraError = "Câmera indisponível: ${e.localizedMessage ?: "erro"}"
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            runCatching { boundProvider?.unbindAll() }
        }
    }

    val handColors = listOf(Color(0xFF00F5FF), Color(0xFFFF00C8), Color(0xFFFFD60A))
    val gestureColor = when (trackingState.gesture) {
        HandGestureType.PINCH_GRAB -> Color(0xFFFF006E)
        HandGestureType.OPEN_RELEASE -> Color(0xFF00F5A0)
        HandGestureType.ROTATE -> Color(0xFFFFB703)
        HandGestureType.ZOOM -> Color(0xFFA855F7)
        HandGestureType.POINT -> Color(0xFF00E5FF)
        HandGestureType.NONE -> Color(0xFF94A3B8)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(2.dp, gestureColor),
        color = Color(0xEE07111F),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .testTag("hand_gesture_camera_overlay")
    ) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Câmera",
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ative a câmera para controlar com a mão",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Autorizar Câmera")
                }
            }
        } else if (cameraError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.VideocamOff, contentDescription = null, tint = Color(0xFFFF595E))
                Text(cameraError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = Color.White)
                Button(onClick = onDisable) { Text("Fechar") }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Colorful Iron-Man hand tracking overlay canvas
                Canvas(modifier = Modifier.fillMaxSize()) {
                    trackingState.hands.forEachIndexed { idx, hand ->
                        val c = handColors[idx % handColors.size]
                        val left = hand.boxLeft * size.width
                        val top = hand.boxTop * size.height
                        val right = hand.boxRight * size.width
                        val bottom = hand.boxBottom * size.height
                        val bw = (right - left).coerceAtLeast(36f)
                        val bh = (bottom - top).coerceAtLeast(36f)
                        val palm = Offset(hand.normX * size.width, hand.normY * size.height)

                        // Glowing bounding halo
                        drawRoundRect(
                            color = c.copy(alpha = 0.20f),
                            topLeft = Offset(left, top),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(20f, 20f)
                        )
                        drawRoundRect(
                            color = c,
                            topLeft = Offset(left, top),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(20f, 20f),
                            style = Stroke(width = 4f)
                        )

                        // Colorful stylized 5-finger skeleton rays from palm node
                        val rayLen = maxOf(bw, bh) * 0.44f
                        val angles = listOf(-120.0, -98.0, -82.0, -64.0, -32.0)
                        val rayColors = listOf(
                            Color(0xFFFFD60A),
                            Color(0xFF00F5FF),
                            Color(0xFF00F5A0),
                            Color(0xFFA855F7),
                            Color(0xFFFF006E)
                        )
                        angles.forEachIndexed { fIdx, deg ->
                            val rad = Math.toRadians(deg)
                            val tip = Offset(
                                palm.x + (cos(rad) * rayLen).toFloat(),
                                palm.y + (sin(rad) * rayLen).toFloat()
                            )
                            drawLine(
                                brush = Brush.linearGradient(listOf(c, rayColors[fIdx])),
                                start = palm,
                                end = tip,
                                strokeWidth = 5f
                            )
                            drawCircle(color = rayColors[fIdx], radius = 7f, center = tip)
                        }

                        // Glowing palm core
                        drawCircle(color = c.copy(alpha = 0.35f), radius = 22f, center = palm)
                        drawCircle(color = Color.White, radius = 9f, center = palm)
                    }

                    // Dual-hand zoom connector line
                    if (trackingState.hands.size >= 2) {
                        val a = trackingState.hands[0]
                        val b = trackingState.hands[1]
                        drawLine(
                            brush = Brush.linearGradient(
                                listOf(Color(0xFF00F5FF), Color(0xFFFF00C8))
                            ),
                            start = Offset(a.normX * size.width, a.normY * size.height),
                            end = Offset(b.normX * size.width, b.normY * size.height),
                            strokeWidth = 6f
                        )
                    }
                }

                // Gesture status chip overlay
                Surface(
                    color = gestureColor.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = trackingState.gesture.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Floating neon hand cursor rendered over the 3D workshop or main screen when gesture control is active.
 */
@Composable
fun FloatingHandCursor(
    cursorX: Float,
    cursorY: Float,
    gesture: HandGestureType,
    modifier: Modifier = Modifier
) {
    val color = when (gesture) {
        HandGestureType.PINCH_GRAB -> Color(0xFFFF006E)
        HandGestureType.OPEN_RELEASE -> Color(0xFF00F5A0)
        HandGestureType.ROTATE -> Color(0xFFFFB703)
        HandGestureType.ZOOM -> Color(0xFFA855F7)
        else -> Color(0xFF00E5FF)
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        if (gesture == HandGestureType.NONE) return@Canvas
        val p = Offset(cursorX.coerceIn(0f, 1f) * size.width, cursorY.coerceIn(0f, 1f) * size.height)
        val outerR = if (gesture == HandGestureType.PINCH_GRAB) 34f else 26f
        drawCircle(color = color.copy(alpha = 0.28f), radius = outerR, center = p)
        drawCircle(color = color, radius = outerR * 0.65f, center = p, style = Stroke(width = 4f))
        drawCircle(color = Color.White, radius = 6f, center = p)
    }
}
