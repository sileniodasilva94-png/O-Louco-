package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiTethering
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.ai.FreeAiCatalog
import com.example.ai.KeylessArea
import com.example.ai.KeylessEngineEntry
import com.example.ai.countConfiguredAiKeys
import com.example.config.AiProviderType
import com.example.config.KeylessVoiceEngine
import com.example.config.RaphaelSettings
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.HoloViolet

/**
 * Rich visual catalog of 40+ AIs with generated category banners, Coil-loaded official
 * brand logos with custom glowing monogram fallbacks, search bar, and one-tap switching.
 */
@Composable
fun AiHubScreen(
    settings: RaphaelSettings,
    isTestingConnection: Boolean,
    lastConnectionStatus: Pair<Boolean, String>?,
    onSelectProvider: (AiProviderType) -> Unit = {},
    onOpenChaveScreen: () -> Unit = {},
    onSelectAreaModel: (KeylessArea, String) -> Unit,
    onSelectVoiceEngine: (KeylessVoiceEngine) -> Unit,
    onSaveOptionalIntegrations: (
        geminiKey: String,
        groqKey: String,
        openRouterKey: String,
        ollamaUrl: String,
        ollamaModel: String,
        huggingFaceKey: String,
        edgeTtsUrl: String,
        elevenKey: String,
        elevenVoiceId: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onTestKeylessConnection: () -> Unit,
    onTestVoice: () -> Unit,
    onOpenAndroidTtsSettings: () -> Unit,
    onSaveVoiceRssKey: (String) -> Unit = {},
    onSelectRoleProvider: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var selectedArea by remember { mutableStateOf(KeylessArea.TODAS) }
    var searchQuery by remember { mutableStateOf("") }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val areasToDisplay = remember(selectedArea, searchQuery) {
        val allAreas = if (selectedArea == KeylessArea.TODAS) {
            KeylessArea.entries.filter { it != KeylessArea.TODAS }
        } else {
            listOf(selectedArea)
        }
        allAreas.filter { FreeAiCatalog.search(it, searchQuery).isNotEmpty() }
    }

    val configuredKeysCount = remember(settings) { countConfiguredAiKeys(settings) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbyssalVoid, DeepSpaceSurface, AbyssalVoid)))
    ) {
        // Header + quick Chave & Rede controls
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GALERIA DE IAs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${FreeAiCatalog.engines.size} IAs com imagens • Ativa: ${settings.activeProvider.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onOpenChaveScreen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("aihub_open_chave_btn")
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (configuredKeysCount > 0) "Chave ($configuredKeysCount)" else "Chave")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Procurar IA (Gemini, Grok, Kling, Suno...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar pesquisa", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag("aihub_search_input")
                )
                OutlinedButton(
                    onClick = onTestKeylessConnection,
                    enabled = !isTestingConnection,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("test_keyless_btn")
                ) {
                    if (isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.WifiTethering, contentDescription = "Testar Rede", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (lastConnectionStatus != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lastConnectionStatus.second,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (lastConnectionStatus.first) HoloEmerald else HoloCrimson
                )
            }
        }

        // Area filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(KeylessArea.entries) { area ->
                FilterChip(
                    selected = selectedArea == area,
                    onClick = { selectedArea = area },
                    label = { Text(area.label) },
                    modifier = Modifier.testTag("keyless_area_${area.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (areasToDisplay.isEmpty()) {
                item(key = "empty_search") {
                    Text(
                        text = "Nenhuma IA encontrada para \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            }

            item(key = "agent_role_routing") {
                AgentRoleRoutingCard(
                    settings = settings,
                    onSelectRoleProvider = onSelectRoleProvider
                )
            }

            areasToDisplay.forEach { area ->
                // Category visual banner art header
                item(key = "banner_${area.name}") {
                    AreaVisualBanner(area = area)
                }

                // Special interactive Voice Selector right inside VOZ section
                if (area == KeylessArea.VOZ) {
                    item(key = "voice_selector_card") {
                        KeylessVoiceSelectorCard(
                            settings = settings,
                            onSelectVoiceEngine = onSelectVoiceEngine,
                            onTestVoice = onTestVoice,
                            onOpenAndroidTtsSettings = onOpenAndroidTtsSettings,
                            onSaveVoiceRssKey = onSaveVoiceRssKey,
                            onOpenExternal = openUrl
                        )
                    }
                }

                val areaEngines = FreeAiCatalog.search(area, searchQuery)
                items(areaEngines, key = { it.id }) { engine ->
                    val isSelectedPrimary = isEngineSelectedPrimary(engine, settings)
                    val isProviderConfigured = isProviderKeyConfigured(engine.providerType, settings)
                    AiVisualCard(
                        entry = engine,
                        isSelectedPrimary = isSelectedPrimary,
                        isProviderConfigured = isProviderConfigured,
                        onSelectOrConfigure = {
                            val pt = engine.providerType
                            if (pt != null && pt != AiProviderType.POLLINATIONS) {
                                if (isProviderConfigured) {
                                    onSelectProvider(pt)
                                } else {
                                    onOpenChaveScreen()
                                }
                            } else if (engine.selectableModelId != null) {
                                onSelectAreaModel(engine.area, engine.selectableModelId)
                                if (pt == AiProviderType.POLLINATIONS) {
                                    onSelectProvider(AiProviderType.POLLINATIONS)
                                }
                            }
                        },
                        onOpenExternal = { url -> openUrl(url) }
                    )
                }
            }

            // Collapsible Advanced Optional Endpoints (Ollama / Edge-TTS / ElevenLabs / HF)
            item(key = "optional_integrations_panel") {
                OptionalIntegrationsCard(
                    settings = settings,
                    onSave = onSaveOptionalIntegrations
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AgentRoleRoutingCard(
    settings: RaphaelSettings,
    onSelectRoleProvider: (String, String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val roles = remember(settings) {
        listOf(
            Triple("CHAT", "Conversa Principal", settings.chatProvider),
            Triple("RESEARCH", "Pesquisa Web / Google", settings.researchProvider),
            Triple("MEDIA", "Criação (Vídeo / Img / Música)", settings.mediaProvider),
            Triple("ANALYSIS", "Análise (Fotos / Vídeos / Código)", settings.analysisProvider)
        )
    }
    val providerOptions = remember {
        listOf(
            "AUTO" to "Automático",
            AiProviderType.GEMINI_REST.name to "Gemini",
            AiProviderType.OPENAI.name to "OpenAI",
            AiProviderType.XAI_GROK.name to "Grok",
            AiProviderType.GROQ.name to "Groq (Rápido)",
            AiProviderType.OPENROUTER.name to "OpenRouter",
            AiProviderType.POLLINATIONS.name to "Sem chave"
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ESPECIALIZAÇÃO POR FUNÇÃO (MULTI-IA)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Defina qual IA executa Conversa, Pesquisa, Criação e Análise",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("toggle_agent_routing_btn")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Ocultar roteamento" else "Configurar roteamento"
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    roles.forEach { (roleKey, roleTitle, currentVal) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = roleTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(providerOptions) { (provKey, provLabel) ->
                                    FilterChip(
                                        selected = currentVal == provKey,
                                        onClick = { onSelectRoleProvider(roleKey, provKey) },
                                        label = { Text(provLabel) },
                                        modifier = Modifier.testTag("role_${roleKey.lowercase()}_${provKey.lowercase()}")
                                    )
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
private fun AreaVisualBanner(area: KeylessArea) {
    val bannerRes = remember(area) {
        when (area) {
            KeylessArea.CONVERSA, KeylessArea.CODIGO -> R.drawable.img_ai_chat_banner_1797648626737
            KeylessArea.IMAGEM, KeylessArea.ESCRITA, KeylessArea.TRADUCAO -> R.drawable.img_ai_media_banner_1797648627568
            KeylessArea.VIDEO, KeylessArea.MUSICA, KeylessArea.VOZ -> R.drawable.img_ai_video_banner_1797648626866
            else -> R.drawable.img_neural_banner_1797476456975
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Image(
            painter = painterResource(id = bannerRes),
            contentDescription = area.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xD9050912),
                            Color(0x99050912),
                            Color(0x33050912)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = area.label.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = area.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFD5E3F5),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
            ) {
                Text(
                    text = area.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun AiVisualCard(
    entry: KeylessEngineEntry,
    isSelectedPrimary: Boolean,
    isProviderConfigured: Boolean,
    onSelectOrConfigure: () -> Unit,
    onOpenExternal: (String) -> Unit
) {
    val accent = remember(entry.brandColorHex) { Color(entry.brandColorHex) }
    val canSwitch = entry.selectableModelId != null || entry.providerType != null
    val needsKeyFirst = entry.providerType != null &&
        entry.providerType != AiProviderType.POLLINATIONS &&
        !isProviderConfigured

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(
            width = if (isSelectedPrimary) 1.5.dp else 1.dp,
            color = if (isSelectedPrimary) HoloEmerald else accent.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("engine_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Visual AI Logo Image with glowing monogram fallback (zero blank boxes offline!)
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.28f), AbyssalVoid)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val logoUrl = entry.logoUrl
                    if (logoUrl != null) {
                        SubcomposeAsyncImage(
                            model = logoUrl,
                            contentDescription = "Logotipo ${entry.name}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            loading = {
                                Text(
                                    text = entry.monogram,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent
                                )
                            },
                            error = {
                                Text(
                                    text = entry.monogram,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent
                                )
                            }
                        )
                    } else {
                        Text(
                            text = entry.monogram,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                isSelectedPrimary -> HoloEmerald.copy(alpha = 0.2f)
                                isProviderConfigured -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else -> accent.copy(alpha = 0.14f)
                            }
                        ) {
                            Text(
                                text = when {
                                    isSelectedPrimary -> "ATIVA"
                                    isProviderConfigured -> "CHAVE OK"
                                    else -> entry.roleLabel
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isSelectedPrimary -> HoloEmerald
                                    isProviderConfigured -> MaterialTheme.colorScheme.primary
                                    else -> if (entry.isBuiltIn) HoloEmerald else HoloViolet
                                },
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = entry.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canSwitch) {
                    if (isSelectedPrimary) {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ativa no App", maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = onSelectOrConfigure,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (needsKeyFirst) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Colocar Chave", maxLines = 1)
                            } else {
                                Text("Usar esta IA", maxLines = 1)
                            }
                        }
                    }
                }

                if (entry.externalUrl != null) {
                    OutlinedButton(
                        onClick = { onOpenExternal(entry.externalUrl) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (entry.isBuiltIn) "Site / Chave" else "Abrir Site", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionalIntegrationsCard(
    settings: RaphaelSettings,
    onSave: (String, String, String, String, String, String, String, String, String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var geminiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var groqKey by remember(settings.groqApiKey) { mutableStateOf(settings.groqApiKey) }
    var openRouterKey by remember(settings.openRouterApiKey) { mutableStateOf(settings.openRouterApiKey) }
    var ollamaUrl by remember(settings.ollamaBaseUrl) { mutableStateOf(settings.ollamaBaseUrl) }
    var ollamaModel by remember(settings.ollamaModel) { mutableStateOf(settings.ollamaModel) }
    var hfKey by remember(settings.huggingFaceApiKey) { mutableStateOf(settings.huggingFaceApiKey) }
    var edgeUrl by remember(settings.ttsApiEndpoint) { mutableStateOf(settings.ttsApiEndpoint) }
    var elevenKey by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var elevenVoice by remember(settings.elevenLabsVoiceId) { mutableStateOf(settings.elevenLabsVoiceId) }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Configurações Avançadas (Ollama / Vozes)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ollama Local, Hugging Face FLUX, Edge-TTS e ElevenLabs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("toggle_optional_ai_btn")
                ) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Ocultar opcionais" else "Abrir opcionais"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ollamaUrl,
                        onValueChange = { ollamaUrl = it },
                        label = { Text("Ollama Local (URL HTTPS ex: Tailscale)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ollamaModel,
                        onValueChange = { ollamaModel = it },
                        label = { Text("Modelo Ollama (ex: gemma4 / llama3.2)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hfKey,
                        onValueChange = { hfKey = it },
                        label = { Text("Hugging Face Token (Imagens FLUX)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = edgeUrl,
                        onValueChange = { edgeUrl = it },
                        label = { Text("Edge-TTS Server HTTPS (/v1/audio/speech)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = elevenKey,
                        onValueChange = { elevenKey = it },
                        label = { Text("ElevenLabs API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = elevenVoice,
                        onValueChange = { elevenVoice = it },
                        label = { Text("ElevenLabs Voice ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSave(geminiKey, groqKey, openRouterKey, ollamaUrl, ollamaModel, hfKey, edgeUrl, elevenKey, elevenVoice)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_optional_integrations_btn")
                    ) {
                        Text("Guardar Avançados")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeylessVoiceSelectorCard(
    settings: RaphaelSettings,
    onSelectVoiceEngine: (KeylessVoiceEngine) -> Unit,
    onTestVoice: () -> Unit,
    onOpenAndroidTtsSettings: () -> Unit,
    onSaveVoiceRssKey: (String) -> Unit = {},
    onOpenExternal: (String) -> Unit = {}
) {
    var voiceRssInput by remember(settings.voiceRssApiKey) { mutableStateOf(settings.voiceRssApiKey) }
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ESCOLHER VOZ PRINCIPAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Se a voz online falhar ou não tiver internet, o Raphael muda instantaneamente para a voz local portuguesa sem ficar mudo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            KeylessVoiceEngine.entries.forEach { engine ->
                val selected = settings.keylessVoiceEngine == engine
                Surface(
                    onClick = { onSelectVoiceEngine(engine) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else AbyssalVoid.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else HoloPanelBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_engine_${engine.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(engine.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(engine.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Voz selecionada",
                                tint = HoloEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = voiceRssInput,
                onValueChange = { voiceRssInput = it },
                label = { Text("Chave VoiceRSS grátis (350 áudios/dia)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("voicerss_key_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSaveVoiceRssKey(voiceRssInput) },
                    modifier = Modifier.weight(1f).testTag("save_voicerss_key_btn")
                ) {
                    Text("Guardar Chave Grátis")
                }
                OutlinedButton(
                    onClick = { onOpenExternal("https://www.voicerss.org/registration.aspx") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Obter Chave")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTestVoice,
                    modifier = Modifier.weight(1f).testTag("test_keyless_voice_btn")
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Testar Voz")
                }
                OutlinedButton(
                    onClick = onOpenAndroidTtsSettings,
                    modifier = Modifier.weight(1f).testTag("open_tts_settings_btn")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Voz Android")
                }
            }
        }
    }
}

private fun isProviderKeyConfigured(type: AiProviderType?, settings: RaphaelSettings): Boolean = when (type) {
    AiProviderType.GEMINI_REST -> settings.geminiApiKey.isNotBlank()
    AiProviderType.OPENAI -> settings.openAiApiKey.isNotBlank()
    AiProviderType.XAI_GROK -> settings.xaiApiKey.isNotBlank()
    AiProviderType.OPENROUTER -> settings.openRouterApiKey.isNotBlank()
    AiProviderType.GROQ -> settings.groqApiKey.isNotBlank()
    AiProviderType.MISTRAL -> settings.mistralApiKey.isNotBlank()
    AiProviderType.HUGGINGFACE -> settings.huggingFaceApiKey.isNotBlank()
    else -> false
}

private fun isEngineSelectedPrimary(entry: KeylessEngineEntry, settings: RaphaelSettings): Boolean {
    if (entry.providerType != null && entry.area == KeylessArea.CONVERSA) {
        if (entry.providerType == AiProviderType.POLLINATIONS) {
            return settings.activeProvider == AiProviderType.POLLINATIONS &&
                settings.chatModelPrimary == (entry.selectableModelId ?: "openai")
        }
        return settings.activeProvider == entry.providerType
    }
    val id = entry.selectableModelId ?: return false
    return when (entry.area) {
        KeylessArea.CONVERSA -> settings.activeProvider == AiProviderType.POLLINATIONS && settings.chatModelPrimary == id
        KeylessArea.CODIGO -> settings.codeModelPrimary == id
        KeylessArea.IMAGEM -> settings.imageModelPrimary == id
        else -> false
    }
}
