package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
 * Dedicated Music Creation Studio — completely separated from Video, Research, Images, and Docs.
 * Generates original lyrics, chords, BPM, instrumentation, and copy-ready prompts for Suno/Udio.
 */
@Composable
internal fun MusicStudioSubView(
    creations: List<CreationItemEntity>,
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onDeleteCreation: (CreationItemEntity) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onGenerateRealBeat: (String, String, String, String) -> Unit = { _, _, _, _ -> }
) {
    val musicCreations = remember(creations) {
        creations.filter { it.type == "MUSICA" }
    }
    var topic by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Trap/Rap") }
    var mood by remember { mutableStateOf("Motivacional") }
    var bpm by remember { mutableStateOf("115 BPM") }
    var language by remember { mutableStateOf("Português") }

    val genres = remember {
        listOf("Trap/Rap", "Pop", "Afrobeat", "Kizomba", "Rock", "Lo-Fi", "Gospel", "Eletrónica")
    }
    val moods = remember {
        listOf("Motivacional", "Energético", "Romântico", "Melancólico", "Calmo")
    }
    val bpms = remember { listOf("75 BPM", "95 BPM", "115 BPM", "128 BPM", "140 BPM") }
    val languages = remember { listOf("Português", "Inglês", "Espanhol", "Bilingue") }

    val musicEngines = remember {
        listOf(
            ExternalMediaTool("Suno AI", "Créditos/dia", "https://suno.com"),
            ExternalMediaTool("Udio", "Créditos/dia", "https://www.udio.com"),
            ExternalMediaTool("Boppy Music", "Sem login", "https://boppy.me")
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
                        painter = painterResource(id = R.drawable.img_ai_media_banner_1797648627568),
                        contentDescription = "Estúdio de criação musical",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.42f)
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "ESTÚDIO DE MÚSICA & LETRAS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Letras originais, BPM, acordes e prompt pronto para Suno e Udio",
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
                        text = "GÉNERO MUSICAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(genres) { g ->
                            FilterChip(
                                selected = genre == g,
                                onClick = { genre = g },
                                label = { Text(g) }
                            )
                        }
                    }

                    Text(
                        text = "CLIMA / VIBE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(moods) { m ->
                            FilterChip(
                                selected = mood == m,
                                onClick = { mood = m },
                                label = { Text(m) }
                            )
                        }
                    }

                    Text(
                        text = "BPM & ANDAMENTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bpms) { b ->
                            FilterChip(
                                selected = bpm == b,
                                onClick = { bpm = b },
                                label = { Text(b) }
                            )
                        }
                    }

                    Text(
                        text = "IDIOMA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(languages) { l ->
                            FilterChip(
                                selected = language == l,
                                onClick = { language = l },
                                label = { Text(l) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Sobre o que é a música?") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_studio_prompt_input")
                    )

                    Button(
                        onClick = {
                            onGenerateRealBeat(topic.ifBlank { "$genre $mood" }, genre, mood, bpm)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_studio_real_wav_btn")
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Criar Beat / Instrumental WAV Agora")
                    }

                    Button(
                        onClick = {
                            val composedPrompt =
                                "Música género $genre, clima $mood, $bpm, idioma $language, tema: $topic. " +
                                    "Inclui estrutura completa (Verso 1, Refrão, Verso 2, Ponte, Refrão Final), progressão de acordes, instrumentação e um prompt curto em inglês pronto para colar no Suno/Udio."
                            onRunAgentPrompt(composedPrompt, RaphaelAgent.MUSICA)
                            topic = ""
                        },
                        enabled = topic.isNotBlank() && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_studio_generate_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AbyssalVoid)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("A criar música...")
                        } else {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Compor Letra, Acordes & Prompt")
                        }
                    }

                    ExternalMediaToolsRow(
                        title = "GERAR CANÇÃO COM VOZ IA (OPCIONAL)",
                        tools = musicEngines,
                        testTagPrefix = "music_ext"
                    )
                }
            }
        }

        if (musicCreations.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.MusicNote,
                    message = "As suas letras originais, acordes, BPM e prompts para Suno/Udio ficarão organizados aqui separados do Vídeo e da Pesquisa."
                )
            }
        } else {
            items(musicCreations, key = { it.id }) { item ->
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
