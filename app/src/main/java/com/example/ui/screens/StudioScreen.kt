package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.ai.RaphaelAgent
import com.example.ai.ResearchSource
import com.example.data.CreationItemEntity
import com.example.maps.MapPlaceResult
import com.example.system.RaphaelToolbox
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder

enum class StudioSection(val label: String) {
    VIDEO("Vídeo"),
    MUSICA("Música"),
    IMAGENS("Imagens"),
    DOCUMENTOS("Docs & PDF"),
    PESQUISA("Pesquisa"),
    MAPAS("Mapas"),
    AGENTES("Agentes"),
    FERRAMENTAS("30+ Ferramentas")
}

@Composable
fun StudioScreen(
    creations: List<CreationItemEntity>,
    researchResults: List<ResearchSource>,
    researchSummary: String,
    researchReferenceImage: String? = null,
    mapResults: List<MapPlaceResult>,
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onAnalyzePhoto: (Uri, String) -> Unit,
    onDeleteCreation: (CreationItemEntity) -> Unit,
    onRunWebResearch: (String) -> Unit,
    onSearchMapPlaces: (String) -> Unit,
    onOpenMapCoordinates: (Double, Double, String) -> Unit,
    onNavigateToDestination: (String) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onOpenCast: () -> Unit,
    onCheckBluetooth: () -> Unit,
    onOpenSmartHome: () -> Unit,
    onOpenSite: (String) -> Unit,
    onOpenWhatsApp: (String, String) -> Unit,
    onComposeEmail: (String, String, String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onExportMemoriesBackup: () -> Unit,
    onClearCache: () -> Unit,
    onTriggerBriefing: () -> Unit,
    onSpeakText: (String) -> Unit,
    onJumpToChat: () -> Unit
) {
    var section by remember { mutableStateOf(StudioSection.VIDEO) }

    BackHandler(enabled = section != StudioSection.VIDEO) {
        section = StudioSection.VIDEO
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbyssalVoid, DeepSpaceSurface, AbyssalVoid)))
    ) {
        // Futuristic Banner Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_neural_banner_1797476456975),
                contentDescription = "Estúdio neural holográfico",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.38f)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "ESTÚDIO NEURAL & AGENTES",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Criação multimédia, investigação web, mapas e agentes especializados",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Sub-navigation Chips — every tool completely separated
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(StudioSection.entries) { item ->
                val chipIcon = when (item) {
                    StudioSection.VIDEO -> Icons.Default.MovieCreation
                    StudioSection.MUSICA -> Icons.Default.MusicNote
                    StudioSection.IMAGENS -> Icons.Default.Image
                    StudioSection.DOCUMENTOS -> Icons.Default.Description
                    StudioSection.PESQUISA -> Icons.Default.Public
                    StudioSection.MAPAS -> Icons.Default.Map
                    StudioSection.AGENTES -> Icons.Default.Psychology
                    StudioSection.FERRAMENTAS -> Icons.Default.AutoAwesome
                }
                FilterChip(
                    selected = section == item,
                    onClick = { section = item },
                    leadingIcon = {
                        Icon(
                            imageVector = chipIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(item.label) },
                    modifier = Modifier.testTag("studio_tab_${item.name.lowercase()}")
                )
            }
        }

        when (section) {
            StudioSection.VIDEO -> VideoStudioSubView(
                creations = creations,
                isBusy = isBusy,
                onRunAgentPrompt = onRunAgentPrompt,
                onDeleteCreation = onDeleteCreation,
                onExportPdf = onExportPdf,
                onSpeakText = onSpeakText
            )

            StudioSection.MUSICA -> MusicStudioSubView(
                creations = creations,
                isBusy = isBusy,
                onRunAgentPrompt = onRunAgentPrompt,
                onDeleteCreation = onDeleteCreation,
                onExportPdf = onExportPdf,
                onSpeakText = onSpeakText
            )

            StudioSection.IMAGENS -> ImageStudioSubView(
                creations = creations,
                isBusy = isBusy,
                onRunAgentPrompt = onRunAgentPrompt,
                onAnalyzePhoto = onAnalyzePhoto,
                onDeleteCreation = onDeleteCreation,
                onExportPdf = onExportPdf
            )

            StudioSection.DOCUMENTOS -> DocumentsStudioSubView(
                creations = creations,
                isBusy = isBusy,
                onRunAgentPrompt = onRunAgentPrompt,
                onDeleteCreation = onDeleteCreation,
                onExportPdf = onExportPdf,
                onSpeakText = onSpeakText
            )

            StudioSection.PESQUISA -> ResearchSubView(
                results = researchResults,
                summary = researchSummary,
                referenceImageUrl = researchReferenceImage,
                isBusy = isBusy,
                onSearch = onRunWebResearch
            )

            StudioSection.MAPAS -> MapsSubView(
                results = mapResults,
                isBusy = isBusy,
                onSearchPlaces = onSearchMapPlaces,
                onOpenCoordinates = onOpenMapCoordinates,
                onNavigateTo = onNavigateToDestination
            )

            StudioSection.AGENTES -> AgentsSubView(
                isBusy = isBusy,
                onRunAgentPrompt = { prompt, agent ->
                    onRunAgentPrompt(prompt, agent)
                    onJumpToChat()
                }
            )

            StudioSection.FERRAMENTAS -> ToolsSubView(
                onRunAgentPrompt = onRunAgentPrompt,
                onJumpToChat = onJumpToChat,
                onToggleFlashlight = onToggleFlashlight,
                onVolumeUp = onVolumeUp,
                onVolumeDown = onVolumeDown,
                onToggleMute = onToggleMute,
                onOpenCast = onOpenCast,
                onCheckBluetooth = onCheckBluetooth,
                onOpenSmartHome = onOpenSmartHome,
                onOpenSite = onOpenSite,
                onOpenWhatsApp = onOpenWhatsApp,
                onComposeEmail = onComposeEmail,
                onOpenBatterySettings = onOpenBatterySettings,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onExportPdf = onExportPdf,
                onExportMemoriesBackup = onExportMemoriesBackup,
                onClearCache = onClearCache,
                onTriggerBriefing = onTriggerBriefing,
                onSpeakText = onSpeakText
            )
        }
    }
}

@Composable
private fun AgentsSubView(
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit
) {
    var selectedAgent by remember { mutableStateOf(RaphaelAgent.PESSOAL) }
    var directInstruction by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ATIVAR AGENTE: ${selectedAgent.title.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = directInstruction,
                        onValueChange = { directInstruction = it },
                        label = { Text("Instrução direta (ou deixe o Cérebro Central escolher na aba Raphael)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onRunAgentPrompt(directInstruction, selectedAgent)
                            directInstruction = ""
                        },
                        enabled = directInstruction.isNotBlank() && !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Executar com ${selectedAgent.title}")
                    }
                }
            }
        }

        items(RaphaelAgent.entries) { agent ->
            val icon = when (agent) {
                RaphaelAgent.PESSOAL -> Icons.Default.Person
                RaphaelAgent.PESQUISA -> Icons.Default.Public
                RaphaelAgent.PROGRAMACAO -> Icons.Default.Code
                RaphaelAgent.ESCRITA -> Icons.Default.Description
                RaphaelAgent.IMAGENS -> Icons.Default.Image
                RaphaelAgent.VIDEO -> Icons.Default.MovieCreation
                RaphaelAgent.MUSICA -> Icons.Default.MusicNote
                RaphaelAgent.TRADUCAO -> Icons.Default.Translate
                RaphaelAgent.VOZ -> Icons.Default.RecordVoiceOver
            }
            val selected = agent == selectedAgent
            Card(
                onClick = { selectedAgent = agent },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else ElevatedHoloSurface
                ),
                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = agent.title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = agent.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = agent.roleDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else HoloPanelBorder
                    )
                }
            }
        }
    }
}

@Composable
private fun ResearchSubView(
    results: List<ResearchSource>,
    summary: String,
    referenceImageUrl: String? = null,
    isBusy: Boolean,
    onSearch: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Investigar assunto online...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("research_query_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSearch(query) },
                    enabled = query.isNotBlank() && !isBusy,
                    modifier = Modifier.height(54.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AbyssalVoid)
                    } else {
                        Icon(Icons.Default.Search, contentDescription = "Pesquisar")
                    }
                }
            }
        }

        if (summary.isNotBlank() || !referenceImageUrl.isNullOrBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "SÍNTESE & IMAGEM DE REFERÊNCIA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!referenceImageUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            SubcomposeAsyncImage(
                                model = referenceImageUrl,
                                contentDescription = "Imagem de referência da pesquisa",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                loading = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(DeepSpaceSurface),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator() }
                                },
                                error = {
                                    Text(
                                        text = "Não foi possível carregar a imagem de referência.",
                                        color = HoloAmber,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            )
                        }
                        if (summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = summary, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }

        if (results.isEmpty() && summary.isBlank()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.Public,
                    message = "Introduza um tema para consultar fontes online reais (Wikipedia & DuckDuckGo) com imagem de referência automática."
                )
            }
        } else {
            items(results) { src ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, HoloPanelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!src.imageUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = src.imageUrl,
                                contentDescription = "Miniatura de ${src.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                loading = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(DeepSpaceSurface),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) }
                                },
                                error = {}
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = src.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = src.snippet, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                            }
                        }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Abrir fonte no navegador")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapsSubView(
    results: List<MapPlaceResult>,
    isBusy: Boolean,
    onSearchPlaces: (String) -> Unit,
    onOpenCoordinates: (Double, Double, String) -> Unit,
    onNavigateTo: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("País, cidade, endereço ou local...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maps_query_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSearchPlaces(query) },
                        enabled = query.isNotBlank() && !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Localizar")
                    }
                    OutlinedButton(
                        onClick = { onNavigateTo(query) },
                        enabled = query.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rota / Navegar")
                    }
                }
            }
        }

        if (results.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.Map,
                    message = "Pesquise países, cidades ou endereços reais sem localizações inventadas e abra a navegação Android com um toque."
                )
            }
        } else {
            items(results) { place ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, HoloPanelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = place.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Lat: ${"%.4f".format(place.latitude)} • Lon: ${"%.4f".format(place.longitude)} (${place.type})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onOpenCoordinates(place.latitude, place.longitude, place.displayName) }) {
                            Icon(Icons.Default.Map, contentDescription = "Abrir no mapa")
                        }
                        IconButton(onClick = { onNavigateTo(place.displayName) }) {
                            Icon(Icons.Default.Directions, contentDescription = "Iniciar rota")
                        }
                    }
                }
            }
        }
    }
}
