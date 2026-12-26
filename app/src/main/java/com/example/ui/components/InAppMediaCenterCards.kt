package com.example.ui.components

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.system.LocalMediaMatch
import java.net.URLEncoder

/**
 * In-app Video search & playback bar (stays inside Raphael via in-app WebView/player).
 */
@Composable
fun InAppVideoSearchCard(
    onWatchInApp: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.5.dp, Color(0xFFFF006E)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = Color(0xFFFF006E))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PESQUISAR E VER VÍDEOS NO RAPHAEL",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF006E)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Ex.: motor V8, carros esportivos...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val enc = runCatching { URLEncoder.encode(query.trim(), "UTF-8") }.getOrDefault(query.trim())
                        onWatchInApp("https://m.youtube.com/results?search_query=$enc", "Vídeos: $query")
                    },
                    enabled = query.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF006E), contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("in_app_video_search_btn")
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Assistir no app")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ver")
                }
            }
        }
    }
}

/**
 * Colorful in-app Music player with cover art, Play/Pause, Next, Previous & music search.
 */
@Composable
fun InAppMusicPlayerCard(
    localAudioMatches: List<LocalMediaMatch>,
    onSearchMusicInApp: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    val tracks = remember(localAudioMatches) {
        localAudioMatches.filter { it.isAudio }
    }
    val currentTrack = tracks.getOrNull(currentIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0)))

    fun stopAndRelease() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        isPlaying = false
    }

    fun playTrackAt(idx: Int) {
        val target = tracks.getOrNull(idx) ?: return
        stopAndRelease()
        currentIndex = idx
        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, Uri.parse(target.uriString))
                setOnCompletionListener {
                    if (tracks.size > 1) playTrackAt((idx + 1) % tracks.size) else stopAndRelease()
                }
                prepare()
                start()
            }
            isPlaying = true
        }.onFailure { isPlaying = false }
    }

    DisposableEffect(Unit) {
        onDispose { stopAndRelease() }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101935)),
        border = BorderStroke(2.dp, Color(0xFFA855F7)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("in_app_music_player_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.music_cover_neon_1798247580308),
                    contentDescription = "Capa musical colorida",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentTrack?.name ?: "Player Musical Raphael",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tracks.isEmpty()) "Gere um beat ou escolha pasta / pesquise abaixo"
                        else "Faixa ${currentIndex + 1} de ${tracks.size} • ${currentTrack?.folderName.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD8B4FE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    playTrackAt((currentIndex - 1 + tracks.size) % tracks.size)
                                }
                            },
                            modifier = Modifier.testTag("music_prev_btn")
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Anterior", tint = Color.White)
                        }
                        Surface(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    if (isPlaying) {
                                        runCatching { player?.pause() }
                                        isPlaying = false
                                    } else if (player != null) {
                                        runCatching { player?.start() }
                                        isPlaying = true
                                    } else {
                                        playTrackAt(currentIndex)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = Color(0xFF00E5FF),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_play_pause_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pausar" else "Tocar",
                                    tint = Color(0xFF07111F),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    playTrackAt((currentIndex + 1) % tracks.size)
                                }
                            },
                            modifier = Modifier.testTag("music_next_btn")
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Próxima", tint = Color.White)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Pesquisar música no app...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val enc = runCatching { URLEncoder.encode(searchQuery.trim(), "UTF-8") }.getOrDefault(searchQuery.trim())
                        onSearchMusicInApp("https://soundcloud.com/search?q=$enc", "Música: $searchQuery")
                    },
                    enabled = searchQuery.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA855F7), contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = "Pesquisar música")
                }
            }
        }
    }
}

/**
 * Colorful reference image gallery with Zoom, Save, and "Usar no Carro 3D" actions.
 */
@Composable
fun ReferenceImagesGalleryCard(
    referenceUrls: List<String>,
    onOpenZoom: (String, String) -> Unit,
    onSaveImage: (String, String) -> Unit,
    onUseIn3DProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bundled = remember {
        listOf(
            "Carro Esportivo 3D" to R.drawable.car_hero_holo_1798247578448,
            "Motor V8 Bi-Turbo" to R.drawable.car_engine_v8_1798247578657,
            "Roda & Freio Cerâmico" to R.drawable.car_brakes_wheel_1798247579914,
            "Capa Musical Neon" to R.drawable.music_cover_neon_1798247580308
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUseIn3DProject(uri.toString())
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("reference_gallery_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GALERIA COLORIDA & REFERÊNCIAS 3D",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Da Galeria")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(bundled) { (label, resId) ->
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B132B))
                    ) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Button(
                            onClick = { onUseIn3DProject("") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853), contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .height(48.dp)
                        ) {
                            Text("Usar no 3D", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                items(referenceUrls.filter { it.startsWith("https://") }) { url ->
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B132B))
                    ) {
                        SubcomposeAsyncImage(
                            model = url,
                            contentDescription = "Imagem de pesquisa",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clickable { onOpenZoom(url, "Referência") }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = { onOpenZoom(url, "Referência") }) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Ampliar", tint = Color(0xFF00E5FF))
                            }
                            IconButton(onClick = { onSaveImage(url, "RaphaelRef") }) {
                                Icon(Icons.Default.Download, contentDescription = "Salvar", tint = Color(0xFF00F5A0))
                            }
                            IconButton(onClick = { onUseIn3DProject(url) }) {
                                Icon(Icons.Default.Build, contentDescription = "Usar no Carro 3D", tint = Color(0xFFFFB703))
                            }
                        }
                    }
                }
            }
        }
    }
}
