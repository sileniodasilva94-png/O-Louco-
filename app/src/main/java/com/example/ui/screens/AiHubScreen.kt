package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.FreeAiCatalog
import com.example.ai.KeylessArea
import com.example.ai.KeylessEngineEntry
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
 * Pure ZERO-KEY AI Hub screen.
 * Every area (Conversa, Imagens, Pesquisa, Código, Escrita & PDF, Tradução, Música, Vídeo, Voz)
 * is assigned 2–4 real keyless engines/options with NO API keys anywhere.
 */
@Composable
fun AiHubScreen(
    settings: RaphaelSettings,
    isTestingConnection: Boolean,
    lastConnectionStatus: Pair<Boolean, String>?,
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
    onOpenAndroidTtsSettings: () -> Unit
) {
    val context = LocalContext.current
    var selectedArea by remember { mutableStateOf(KeylessArea.TODAS) }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val areasToDisplay = remember(selectedArea) {
        if (selectedArea == KeylessArea.TODAS) {
            KeylessArea.entries.filter { it != KeylessArea.TODAS }
        } else {
            listOf(selectedArea)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbyssalVoid, DeepSpaceSurface, AbyssalVoid)))
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "IAs SEM CHAVE (PRONTAS)",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Cada função já tem 2 a 4 motores gratuitos sem API key e com troca automática",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HoloEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, HoloEmerald)
                ) {
                    Text(
                        text = "ZERO CHAVES • ZERO LOGIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                OutlinedButton(
                    onClick = onTestKeylessConnection,
                    enabled = !isTestingConnection,
                    modifier = Modifier.testTag("test_keyless_btn")
                ) {
                    if (isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("A testar...")
                    } else {
                        Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Testar Rede")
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
            areasToDisplay.forEach { area ->
                item(key = "header_${area.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = area.label.uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (area == KeylessArea.VIDEO || area == KeylessArea.MUSICA) HoloViolet
                                else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = area.summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = area.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Special interactive Voice Selector right inside VOZ section
                if (area == KeylessArea.VOZ) {
                    item(key = "voice_selector_card") {
                        KeylessVoiceSelectorCard(
                            settings = settings,
                            onSelectVoiceEngine = onSelectVoiceEngine,
                            onTestVoice = onTestVoice,
                            onOpenAndroidTtsSettings = onOpenAndroidTtsSettings
                        )
                    }
                }

                val areaEngines = FreeAiCatalog.byArea(area)
                items(areaEngines, key = { it.id }) { engine ->
                    val isSelectedPrimary = isEngineSelectedPrimary(engine, settings)
                    KeylessEngineCard(
                        entry = engine,
                        isSelectedPrimary = isSelectedPrimary,
                        onSelectPrimary = {
                            val modelId = engine.selectableModelId ?: return@KeylessEngineCard
                            onSelectAreaModel(engine.area, modelId)
                        },
                        onOpenExternal = { url -> openUrl(url) }
                    )
                }
            }

            // Collapsible Optional Power Integrations (Gemini, Groq, OpenRouter, Ollama, Hugging Face, Edge-TTS, ElevenLabs)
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
                            text = "Opcionais (Gemini / Groq / Ollama / ElevenLabs)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Não obrigatório — se preencher algum, ele entra em 1º lugar automaticamente",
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
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Google AI Studio (Gemini) — opcional") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = groqKey,
                        onValueChange = { groqKey = it },
                        label = { Text("Groq (Llama 3.3 ultra-rápido) — opcional") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = openRouterKey,
                        onValueChange = { openRouterKey = it },
                        label = { Text("OpenRouter (:free) — opcional") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        label = { Text("Modelo Ollama (ex: llama3.2 / gemma3)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hfKey,
                        onValueChange = { hfKey = it },
                        label = { Text("Hugging Face Token (Imagens FLUX) — opcional") },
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
                        label = { Text("ElevenLabs API Key — opcional") },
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
                        Text("Guardar Opcionais")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeylessEngineCard(
    entry: KeylessEngineEntry,
    isSelectedPrimary: Boolean,
    onSelectPrimary: () -> Unit,
    onOpenExternal: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(
            width = if (isSelectedPrimary) 1.5.dp else 1.dp,
            color = if (isSelectedPrimary) HoloEmerald else HoloPanelBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("engine_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (entry.isBuiltIn) HoloEmerald.copy(alpha = 0.14f) else HoloViolet.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = entry.roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.isBuiltIn) HoloEmerald else HoloViolet,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entry.selectableModelId != null) {
                    if (isSelectedPrimary) {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Principal Ativo")
                        }
                    } else {
                        Button(
                            onClick = onSelectPrimary,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Definir Principal")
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
                        Text(if (entry.isBuiltIn) "Site Oficial" else "Abrir Sem Login")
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
    onOpenAndroidTtsSettings: () -> Unit
) {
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
                    text = "ESCOLHER VOZ PRINCIPAL (SEM CHAVE)",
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

private fun isEngineSelectedPrimary(entry: KeylessEngineEntry, settings: RaphaelSettings): Boolean {
    val id = entry.selectableModelId ?: return false
    return when (entry.area) {
        KeylessArea.CONVERSA -> settings.chatModelPrimary == id
        KeylessArea.CODIGO -> settings.codeModelPrimary == id
        KeylessArea.IMAGEM -> settings.imageModelPrimary == id
        else -> false
    }
}
