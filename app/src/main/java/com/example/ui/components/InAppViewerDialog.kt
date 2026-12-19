package com.example.ui.components

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloPanelBorder

sealed class InAppViewerPayload {
    data class Image(val url: String, val title: String = "Imagem") : InAppViewerPayload()
    data class WebPage(val url: String, val title: String = "Navegador RAPHAEL") : InAppViewerPayload()
    data class Video(val urlOrUri: String, val title: String = "Vídeo") : InAppViewerPayload()
    data class Audio(val urlOrUri: String, val title: String = "Áudio / Música") : InAppViewerPayload()
}

/**
 * Unified in-app viewer so users can inspect websites, zoom images, play videos,
 * and listen to audio directly inside RAPHAEL without leaving the app.
 */
@Composable
fun InAppViewerDialog(
    payload: InAppViewerPayload,
    onDismiss: () -> Unit,
    onDownloadUrl: ((String, String) -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = AbyssalVoid,
            border = BorderStroke(1.dp, HoloPanelBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ElevatedHoloSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val title = when (payload) {
                        is InAppViewerPayload.Image -> payload.title
                        is InAppViewerPayload.WebPage -> payload.title
                        is InAppViewerPayload.Video -> payload.title
                        is InAppViewerPayload.Audio -> payload.title
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onDownloadUrl != null && payload is InAppViewerPayload.Image) {
                        IconButton(
                            onClick = { onDownloadUrl(payload.url, payload.title) },
                            modifier = Modifier.testTag("viewer_download_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Baixar", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else if (onDownloadUrl != null && payload is InAppViewerPayload.Video && payload.urlOrUri.startsWith("http")) {
                        IconButton(
                            onClick = { onDownloadUrl(payload.urlOrUri, payload.title) },
                            modifier = Modifier.testTag("viewer_download_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Baixar vídeo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("viewer_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar visualizador")
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (payload) {
                        is InAppViewerPayload.Image -> ZoomableImageContent(payload.url)
                        is InAppViewerPayload.WebPage -> InAppWebViewContent(payload.url)
                        is InAppViewerPayload.Video -> InAppVideoContent(payload.urlOrUri)
                        is InAppViewerPayload.Audio -> InAppAudioContent(payload.urlOrUri, payload.title)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImageContent(url: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = (scale * zoom).coerceIn(1f, 4f)
                    scale = next
                    if (next > 1f) {
                        offsetX += pan.x
                        offsetY += pan.y
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = url,
            contentDescription = "Visualização de imagem",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY
                )
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppWebViewContent(url: String) {
    var loading by remember { mutableStateOf(true) }
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            loading = false
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val u = request?.url?.toString().orEmpty()
                            return !(u.startsWith("https://") || u.startsWith("http://"))
                        }
                    }
                    loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun InAppVideoContent(urlOrUri: String) {
    var playing by remember { mutableStateOf(true) }
    var viewRef by remember { mutableStateOf<VideoView?>(null) }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse(urlOrUri))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                        playing = true
                    }
                    viewRef = this
                }
            },
            modifier = Modifier.fillMaxWidth().height(320.dp)
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    val v = viewRef ?: return@Button
                    if (v.isPlaying) {
                        v.pause()
                        playing = false
                    } else {
                        v.start()
                        playing = true
                    }
                }
            ) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (playing) "Pausar" else "Reproduzir")
            }
        }
    }
}

@Composable
private fun InAppAudioContent(urlOrUri: String, title: String) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Pronto para reproduzir áudio no RAPHAEL.") }
    val player = remember(urlOrUri) { MediaPlayer() }

    DisposableEffect(urlOrUri) {
        runCatching {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.setDataSource(context, Uri.parse(urlOrUri))
            player.setOnPreparedListener {
                it.start()
                isPlaying = true
                status = "A reproduzir agora..."
            }
            player.setOnCompletionListener {
                isPlaying = false
                status = "Reprodução concluída."
            }
            player.setOnErrorListener { _, _, _ ->
                isPlaying = false
                status = "Não foi possível reproduzir este ficheiro de áudio."
                true
            }
            player.prepareAsync()
            status = "A carregar áudio..."
        }.onFailure {
            status = "Erro ao abrir áudio: ${it.localizedMessage ?: "formato inválido"}"
        }
        onDispose {
            runCatching {
                player.stop()
                player.release()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedButton(
            onClick = {
                runCatching {
                    if (isPlaying) {
                        player.pause()
                        isPlaying = false
                        status = "Pausado."
                    } else {
                        player.start()
                        isPlaying = true
                        status = "A reproduzir agora..."
                    }
                }
            }
        ) {
            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isPlaying) "Pausar Áudio" else "Retomar Áudio")
        }
    }
}
