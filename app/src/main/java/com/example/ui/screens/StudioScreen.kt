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
import androidx.compose.material.icons.filled.Download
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
    MAPAS("Mapas & Geo"),
    AGENTES("Agentes"),
    FERRAMENTAS("30+ Ferramentas")
}

@Composable
fun StudioScreen(
    creations: List<CreationItemEntity>,
    researchResults: List<ResearchSource>,
    researchSummary: String,
    researchReferenceImage: String? = null,
    researchReferenceImages: List<String> = emptyList(),
    researchConsensusLabel: String = "",
    guineaBissauMapUrl: String? = null,
    settings: com.example.config.RaphaelSettings = com.example.config.RaphaelSettings(),
    canEditSpecializedKeys: Boolean = true,
    mapResults: List<MapPlaceResult>,
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onAnalyzePhoto: (Uri, String) -> Unit,
    onDeleteCreation: (CreationItemEntity) -> Unit,
    onRunWebResearch: (String) -> Unit,
    onRunWorldNews: (String) -> Unit = {},
    onLoadGuineaBissauMap: () -> Unit = {},
    onDownloadGuineaBissauMap: () -> Unit = {},
    onDownloadImage: (String, String) -> Unit = { _, _ -> },
    onOpenInAppWeb: (String, String) -> Unit = { _, _ -> },
    onOpenInAppImage: (String, String) -> Unit = { _, _ -> },
    onSaveSpecializedAgentKey: (String, String) -> Unit = { _, _ -> },
    onRequestCreatorUnlock: () -> Unit = {},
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
    onJumpToChat: () -> Unit,
    geoThemeMapUrls: Map<String, String> = emptyMap(),
    onLoadGeoThemeMap: (String) -> Unit = {},
    onDownloadGeoThemeMap: (String) -> Unit = {},
    localFileMatches: List<com.example.system.LocalMediaMatch> = emptyList(),
    onPickMediaFolder: () -> Unit = {},
    onSearchLocalFiles: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onOpenInAppVideo: (String, String) -> Unit = { _, _ -> },
    onOpenInAppAudio: (String, String) -> Unit = { _, _ -> },
    onGenerateRealBeat: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onGenerateRealVideo: (String, String, String) -> Unit = { _, _, _ -> },
    onAnalyzeVideo: (Uri, String) -> Unit = { _, _ -> }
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
            StudioSection.VIDEO -> Column(modifier = Modifier.fillMaxSize()) {
                com.example.ui.components.LocalMediaFinderCard(
                    hasSavedFolder = settings.savedMediaTreeUri.isNotBlank(),
                    matches = localFileMatches,
                    onlyVideos = true,
                    onlyAudio = false,
                    isBusy = isBusy,
                    onPickFolder = onPickMediaFolder,
                    onSearch = onSearchLocalFiles,
                    onPlayVideo = onOpenInAppVideo,
                    onPlayAudio = onOpenInAppAudio,
                    onOpenImage = onOpenInAppImage
                )
                Box(modifier = Modifier.weight(1f)) {
                    VideoStudioSubView(
                        creations = creations,
                        isBusy = isBusy,
                        onRunAgentPrompt = onRunAgentPrompt,
                        onDeleteCreation = onDeleteCreation,
                        onExportPdf = onExportPdf,
                        onSpeakText = onSpeakText,
                        onGenerateRealVideo = onGenerateRealVideo,
                        onAnalyzeVideo = onAnalyzeVideo
                    )
                }
            }

            StudioSection.MUSICA -> Column(modifier = Modifier.fillMaxSize()) {
                com.example.ui.components.LocalMediaFinderCard(
                    hasSavedFolder = settings.savedMediaTreeUri.isNotBlank(),
                    matches = localFileMatches,
                    onlyVideos = false,
                    onlyAudio = true,
                    isBusy = isBusy,
                    onPickFolder = onPickMediaFolder,
                    onSearch = onSearchLocalFiles,
                    onPlayVideo = onOpenInAppVideo,
                    onPlayAudio = onOpenInAppAudio,
                    onOpenImage = onOpenInAppImage
                )
                Box(modifier = Modifier.weight(1f)) {
                    MusicStudioSubView(
                        creations = creations,
                        isBusy = isBusy,
                        onRunAgentPrompt = onRunAgentPrompt,
                        onDeleteCreation = onDeleteCreation,
                        onExportPdf = onExportPdf,
                        onSpeakText = onSpeakText,
                        onGenerateRealBeat = onGenerateRealBeat
                    )
                }
            }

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
                referenceImages = researchReferenceImages,
                consensusLabel = researchConsensusLabel,
                isBusy = isBusy,
                onSearch = onRunWebResearch,
                onWorldNews = onRunWorldNews,
                onDownloadImage = onDownloadImage,
                onOpenInAppWeb = onOpenInAppWeb,
                onOpenInAppImage = onOpenInAppImage
            )

            StudioSection.MAPAS -> MapsSubView(
                results = mapResults,
                guineaBissauMapUrl = guineaBissauMapUrl,
                geoThemeMapUrls = geoThemeMapUrls,
                isBusy = isBusy,
                onSearchPlaces = onSearchMapPlaces,
                onOpenCoordinates = onOpenMapCoordinates,
                onNavigateTo = onNavigateToDestination,
                onLoadGuineaBissauMap = onLoadGuineaBissauMap,
                onDownloadGuineaBissauMap = onDownloadGuineaBissauMap,
                onLoadGeoThemeMap = onLoadGeoThemeMap,
                onDownloadGeoThemeMap = onDownloadGeoThemeMap,
                onOpenInAppImage = onOpenInAppImage
            )

            StudioSection.AGENTES -> AgentsSubView(
                settings = settings,
                canEditKeys = canEditSpecializedKeys,
                isBusy = isBusy,
                onSaveAgentKey = onSaveSpecializedAgentKey,
                onRequestUnlock = onRequestCreatorUnlock,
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
    settings: com.example.config.RaphaelSettings,
    canEditKeys: Boolean,
    isBusy: Boolean,
    onSaveAgentKey: (String, String) -> Unit,
    onRequestUnlock: () -> Unit,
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
            com.example.ui.components.SpecializedAgentsSection(
                settings = settings,
                canEditKeys = canEditKeys,
                onSaveAgentKey = onSaveAgentKey,
                onRequestUnlock = onRequestUnlock
            )
        }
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
    referenceImages: List<String> = emptyList(),
    consensusLabel: String = "",
    isBusy: Boolean,
    onSearch: (String) -> Unit,
    onWorldNews: (String) -> Unit = {},
    onDownloadImage: (String, String) -> Unit = { _, _ -> },
    onOpenInAppWeb: (String, String) -> Unit = { _, _ -> },
    onOpenInAppImage: (String, String) -> Unit = { _, _ -> }
) {
    var query by remember { mutableStateOf("") }
    val allImages = remember(referenceImages, referenceImageUrl) {
        val list = referenceImages.filter { it.isNotBlank() }.distinct().take(4)
        if (list.isNotEmpty()) list else listOfNotNull(referenceImageUrl?.takeIf { it.isNotBlank() })
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Pesquisa livre (lê sites reais no app)...") },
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedButton(onClick = { onWorldNews("") }, enabled = !isBusy) {
                            Text("Notícias do Mundo")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onWorldNews("guerra geopolitica") }, enabled = !isBusy) {
                            Text("Guerras & Mundo")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onWorldNews("tecnologia inteligencia artificial") }, enabled = !isBusy) {
                            Text("Tecnologia & IA")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onWorldNews("Guiné-Bissau África") }, enabled = !isBusy) {
                            Text("Guiné-Bissau")
                        }
                    }
                }
            }
        }

        if (summary.isNotBlank() || allImages.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SÍNTESE COMPLETA (${allImages.size} IMAGEM(NS) REAIS)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (consensusLabel.isNotBlank()) {
                            Text(
                                text = "Probabilidade / Consenso: $consensusLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = HoloEmerald
                            )
                        }
                        if (allImages.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allImages.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        pair.forEachIndexed { idx, imgUrl ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(118.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(DeepSpaceSurface)
                                            ) {
                                                SubcomposeAsyncImage(
                                                    model = imgUrl,
                                                    contentDescription = "Imagem real de referência",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    IconButton(
                                                        onClick = { onOpenInAppImage(imgUrl, "Referência #${idx + 1}") },
                                                        modifier = Modifier.background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                                    ) {
                                                        Icon(Icons.Default.ImageSearch, "Ver imagem", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                    }
                                                    IconButton(
                                                        onClick = { onDownloadImage(imgUrl, "Ref_Pesquisa_${idx + 1}") },
                                                        modifier = Modifier.background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                                    ) {
                                                        Icon(Icons.Default.Download, "Baixar imagem", tint = HoloEmerald, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        if (summary.isNotBlank()) {
                            Text(text = summary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (results.isEmpty() && summary.isBlank()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.Public,
                    message = "Pesquise qualquer assunto ou toque em 'Notícias do Mundo'. O RAPHAEL lê os sites, calcula consenso e traz até 4 imagens reais."
                )
            }
        } else {
            val visualResults = results.filter { it.url.startsWith("https://") || it.url.startsWith("http://") }.take(2)
            items(visualResults.size) { index ->
                val src = visualResults[index]
                val refImg = allImages.getOrNull(index) ?: allImages.firstOrNull()
                val accent = if (index == 0) MaterialTheme.colorScheme.primary else HoloEmerald
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth().testTag("research_visual_card_${index + 1}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!refImg.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepSpaceSurface)
                            ) {
                                SubcomposeAsyncImage(
                                    model = refImg,
                                    contentDescription = "Imagem de referência: ${src.title}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                IconButton(
                                    onClick = { onOpenInAppImage(refImg, src.title) },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                ) {
                                    Icon(Icons.Default.ImageSearch, "Ampliar imagem", tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(
                            text = "${index + 1}. ${src.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent
                        )
                        if (src.snippet.isNotBlank()) {
                            Text(
                                text = src.snippet.take(180),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenInAppWeb(src.url, src.title) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Public, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abrir Link")
                            }
                            if (!refImg.isNullOrBlank()) {
                                OutlinedButton(onClick = { onDownloadImage(refImg, "Pesquisa_${index + 1}") }) {
                                    Icon(Icons.Default.Download, "Salvar imagem", modifier = Modifier.size(16.dp))
                                }
                            }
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
    guineaBissauMapUrl: String? = null,
    geoThemeMapUrls: Map<String, String> = emptyMap(),
    isBusy: Boolean,
    onSearchPlaces: (String) -> Unit,
    onOpenCoordinates: (Double, Double, String) -> Unit,
    onNavigateTo: (String) -> Unit,
    onLoadGuineaBissauMap: () -> Unit = {},
    onDownloadGuineaBissauMap: () -> Unit = {},
    onLoadGeoThemeMap: (String) -> Unit = {},
    onDownloadGeoThemeMap: (String) -> Unit = {},
    onOpenInAppImage: (String, String) -> Unit = { _, _ -> }
) {
    var query by remember { mutableStateOf("") }
    var selectedThemeId by remember { mutableStateOf("guine_bissau") }
    val selectedTheme = remember(selectedThemeId) {
        com.example.maps.GeoThemesCatalog.themes.firstOrNull { it.id == selectedThemeId }
            ?: com.example.maps.GeoThemesCatalog.themes.first()
    }
    val previewUrl = geoThemeMapUrls[selectedTheme.id]
        ?: if (selectedTheme.id == "guine_bissau") guineaBissauMapUrl else null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Geographic Themes Selector + Downloadable Real Maps
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloEmerald.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TEMAS GEOGRÁFICOS & MAPAS (BAIXAR PNG)",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloEmerald
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(com.example.maps.GeoThemesCatalog.themes, key = { it.id }) { theme ->
                            FilterChip(
                                selected = selectedThemeId == theme.id,
                                onClick = { selectedThemeId = theme.id },
                                label = { Text(theme.title, maxLines = 1) }
                            )
                        }
                    }
                    Text(
                        text = "${selectedTheme.category} • ${selectedTheme.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!previewUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = previewUrl,
                            contentDescription = selectedTheme.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeepSpaceSurface)
                        )
                    } else {
                        Text(
                            text = "Toque em 'Carregar Mapa' para pré-visualizar ou 'Baixar Mapa' para guardar diretamente na Galeria (Pictures/RaphaelAI).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (!previewUrl.isNullOrBlank()) {
                                    onOpenInAppImage(previewUrl, selectedTheme.title)
                                } else if (selectedTheme.id == "guine_bissau") {
                                    onLoadGuineaBissauMap()
                                    onLoadGeoThemeMap(selectedTheme.id)
                                } else {
                                    onLoadGeoThemeMap(selectedTheme.id)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (previewUrl.isNullOrBlank()) "Carregar Mapa" else "Ampliar Mapa")
                        }
                        Button(
                            onClick = {
                                if (selectedTheme.id == "guine_bissau") onDownloadGuineaBissauMap()
                                else onDownloadGeoThemeMap(selectedTheme.id)
                            },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).testTag("download_gb_map_btn")
                        ) {
                            Text("Baixar Mapa")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Bissau", "Bafatá", "Gabú", "Cacheu", "Bolama", "Lisboa", "Brasília", "Luanda").forEach { city ->
                            item {
                                OutlinedButton(onClick = { onSearchPlaces(city) }) {
                                    Text(city)
                                }
                            }
                        }
                    }
                }
            }
        }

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
