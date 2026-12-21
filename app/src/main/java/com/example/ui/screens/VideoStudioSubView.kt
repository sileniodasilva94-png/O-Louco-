package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.RaphaelAgent
import com.example.data.CreationItemEntity
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloPanelBorder

/**
 * Dedicated Video Creation Studio — completely separated from Research, Music, Images, and Docs.
 * Generates scene-by-scene scripts, camera/audio direction, external video-AI prompts,
 * and a real AI storyboard keyframe image.
 */
@Composable
internal fun VideoStudioSubView(
    creations: List<CreationItemEntity>,
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onDeleteCreation: (CreationItemEntity) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onGenerateRealVideo: (String, String, String) -> Unit = { _, _, _ -> },
    onAnalyzeVideo: (Uri, String) -> Unit = { _, _ -> }
) {
    val videoCreations = remember(creations) {
        creations.filter { it.type == "VIDEO_BRIEF" }
    }
    var topic by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Cinematográfico") }
    var duration by remember { mutableStateOf("30s") }
    var aspectRatio by remember { mutableStateOf("9:16 Vertical") }

    val videoAnalyzePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzeVideo(uri, topic.ifBlank { "Analisa o que este vídeo está a mostrar cena a cena e memoriza as conclusões." })
        }
    }

    val styles = remember {
        listOf("Cinematográfico", "Reels/TikTok", "Documentário", "Anime", "Sci-Fi", "Comercial")
    }
    val durations = remember { listOf("15s", "30s", "60s", "3 min") }
    val ratios = remember { listOf("9:16 Vertical", "16:9 Horizontal", "1:1 Quadrado") }

    val videoEngines = remember {
        listOf(
            ExternalMediaTool("Kling AI", "Créditos grátis", "https://klingai.com"),
            ExternalMediaTool("Luma", "Dream Machine", "https://lumalabs.ai/dream-machine"),
            ExternalMediaTool("Runway Gen-4.5", "Créditos grátis", "https://runwayml.com"),
            ExternalMediaTool("Pika Art", "Clipes rápidos", "https://pika.art"),
            ExternalMediaTool("Hailuo AI", "MiniMax vídeo", "https://hailuoai.video")
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(88.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_video_banner_1797648626866),
                        contentDescription = "Estúdio de criação de vídeo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.42f)
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "ESTÚDIO DE VÍDEO & STORYBOARD",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Roteiro cena a cena + frame IA + prompts para Kling, Luma e Runway",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ESTILO VISUAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(styles) { item ->
                            FilterChip(
                                selected = style == item,
                                onClick = { style = item },
                                label = { Text(item) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "DURAÇÃO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(durations) { d ->
                                    FilterChip(
                                        selected = duration == d,
                                        onClick = { duration = d },
                                        label = { Text(d) }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "PROPORÇÃO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ratios) { r ->
                            FilterChip(
                                selected = aspectRatio == r,
                                onClick = { aspectRatio = r },
                                label = { Text(r) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Descreva a ideia ou tema do vídeo...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_studio_prompt_input")
                    )

                    Button(
                        onClick = {
                            onGenerateRealVideo(topic.ifBlank { "Vídeo $style" }, style, aspectRatio)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_studio_real_mp4_btn")
                    ) {
                        Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Criar Vídeo MP4 Agora (No App)")
                    }

                    OutlinedButton(
                        onClick = {
                            videoAnalyzePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_studio_analyze_btn")
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analisar Vídeo da Galeria (IA + Memória)")
                    }

                    Button(
                        onClick = {
                            val composedPrompt =
                                "Vídeo ($duration, $aspectRatio, estilo $style): $topic. " +
                                    "Inclui cenas com tempos, narração, movimentos de câmara, trilha sonora e prompts em inglês prontos para Kling/Luma/Runway."
                            onRunAgentPrompt(composedPrompt, RaphaelAgent.VIDEO)
                            topic = ""
                        },
                        enabled = topic.isNotBlank() && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_studio_generate_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AbyssalVoid)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("A criar vídeo / roteiro...")
                        } else {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gerar Roteiro + Keyframe IA")
                        }
                    }

                    ExternalMediaToolsRow(
                        title = "VÍDEO FOTORREALISTA IA (OPCIONAL)",
                        tools = videoEngines,
                        testTagPrefix = "video_ext"
                    )
                }
            }
        }

        if (videoCreations.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.MovieCreation,
                    message = "Os seus roteiros de vídeo, prompts cinematográficos e keyframes IA aparecerão aqui separados das restantes ferramentas."
                )
            }
        } else {
            items(videoCreations, key = { it.id }) { item ->
                CreationHistoryCard(
                    item = item,
                    onDelete = onDeleteCreation,
                    onExportPdf = onExportPdf,
                    onSpeakText = onSpeakText
                )
            }
        }
    }
}
