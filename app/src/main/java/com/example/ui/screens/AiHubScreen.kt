package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiAreaCategory
import com.example.ai.FreeAiCatalog
import com.example.ai.FreeAiCatalogEntry
import com.example.ai.FreeVideoToolEntry
import com.example.ai.FreeVoiceToolEntry
import com.example.ai.countConfiguredAiKeys
import com.example.config.AiProviderType
import com.example.config.RaphaelSettings
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.HoloViolet

@Composable
fun AiHubScreen(
    settings: RaphaelSettings,
    testResults: Map<AiProviderType, Pair<Boolean, String>>,
    testingProviders: Set<AiProviderType>,
    onSaveProviderConfig: (AiProviderType, String, String) -> Unit,
    onSetActiveProvider: (AiProviderType) -> Unit,
    onTestProvider: (AiProviderType, String, String) -> Unit,
    onSaveThirdParty: (String, String, String, String) -> Unit,
    onSaveNeuralTts: (Boolean, String, String, String, String) -> Unit,
    onTestInstantVoice: () -> Unit,
    onOpenAndroidTtsSettings: () -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(AiAreaCategory.TODAS) }
    val configuredCount = remember(settings) { countConfiguredAiKeys(settings) }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val filteredProviders = remember(selectedCategory) {
        if (selectedCategory == AiAreaCategory.TODAS) {
            FreeAiCatalog.providers
        } else {
            FreeAiCatalog.providers.filter { selectedCategory in it.categories }
        }
    }

    val showVoiceSection = selectedCategory == AiAreaCategory.TODAS || selectedCategory == AiAreaCategory.VOZ_JARVIS
    val showVideoSection = selectedCategory == AiAreaCategory.TODAS || selectedCategory == AiAreaCategory.VIDEO

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbyssalVoid, DeepSpaceSurface, AbyssalVoid)))
    ) {
        // Header
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "CENTRAL DE IAs GRÁTIS",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Adicione chaves gratuitas: todas ligam-se automaticamente à conversa principal",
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
                    color = if (configuredCount > 0) HoloEmerald.copy(alpha = 0.16f) else HoloAmber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, if (configuredCount > 0) HoloEmerald else HoloAmber)
                ) {
                    Text(
                        text = if (configuredCount > 0) "$configuredCount chave(s) ligada(s)" else "0 chaves (modo Pollinations reserva)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (configuredCount > 0) HoloEmerald else HoloAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Ativa: ${settings.activeProvider.displayName.substringBefore(" (")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AiAreaCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label) },
                    modifier = Modifier.testTag("ai_cat_${cat.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Honest quick explanation banner
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElevatedHoloSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nota honesta: APIs comerciais grátis têm limites diários/por minuto (não são ilimitadas para sempre). Se uma atingir o limite, o Raphael troca sozinho para a próxima chave ligada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Voice quick-fix & ElevenLabs alternatives section first if filtered
            if (showVoiceSection && selectedCategory == AiAreaCategory.VOZ_JARVIS) {
                item {
                    InstantVoiceQuickCard(
                        onTestInstantVoice = onTestInstantVoice,
                        onOpenAndroidTtsSettings = onOpenAndroidTtsSettings
                    )
                }
                item {
                    NeuralTtsConfigCard(
                        settings = settings,
                        onSaveNeuralTts = onSaveNeuralTts
                    )
                }
                items(FreeAiCatalog.voiceAlternatives, key = { it.id }) { voiceEntry ->
                    VoiceAlternativeCard(entry = voiceEntry, onOpenUrl = openUrl)
                }
            }

            // AI Provider Cards (with live key entry, signup link, and real ping test)
            items(filteredProviders, key = { it.id }) { entry ->
                val pType = entry.providerType ?: return@items
                val savedKey = currentKeyFor(pType, settings)
                val savedModel = currentModelFor(pType, settings, entry.recommendedModel)
                FreeAiProviderCard(
                    entry = entry,
                    providerType = pType,
                    savedKey = savedKey,
                    savedModel = savedModel,
                    isActive = settings.activeProvider == pType,
                    isTesting = pType in testingProviders,
                    testResult = testResults[pType],
                    onOpenSignup = { openUrl(entry.signupUrl) },
                    onSave = { key, model -> onSaveProviderConfig(pType, key, model) },
                    onSetActive = { onSetActiveProvider(pType) },
                    onTest = { key, model -> onTestProvider(pType, key, model) }
                )
            }

            // Generic Third Party card when showing all or conversation/code
            if (selectedCategory == AiAreaCategory.TODAS || selectedCategory == AiAreaCategory.CONVERSA || selectedCategory == AiAreaCategory.CODIGO) {
                item {
                    CustomThirdPartyAiCard(
                        settings = settings,
                        isActive = settings.activeProvider == AiProviderType.THIRD_PARTY,
                        onSave = onSaveThirdParty,
                        onSetActive = { onSetActiveProvider(AiProviderType.THIRD_PARTY) }
                    )
                }
            }

            // Voice section appended cleanly when showing "Todas"
            if (showVoiceSection && selectedCategory == AiAreaCategory.TODAS) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VOZ ESTILO JARVIS (OPOSTO DO ELEVENLABS)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                item {
                    InstantVoiceQuickCard(
                        onTestInstantVoice = onTestInstantVoice,
                        onOpenAndroidTtsSettings = onOpenAndroidTtsSettings
                    )
                }
                item {
                    NeuralTtsConfigCard(
                        settings = settings,
                        onSaveNeuralTts = onSaveNeuralTts
                    )
                }
                items(FreeAiCatalog.voiceAlternatives, key = { it.id }) { voiceEntry ->
                    VoiceAlternativeCard(entry = voiceEntry, onOpenUrl = openUrl)
                }
            }

            // Video section
            if (showVideoSection) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Movie,
                            contentDescription = null,
                            tint = HoloViolet
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VÍDEO (ROTEIRO + CRIADORES GRÁTIS)",
                            style = MaterialTheme.typography.titleMedium,
                            color = HoloViolet
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "O Raphael cria o roteiro cena a cena e a imagem de referência internamente. Para renderizar MP4 grátis, abra um destes serviços:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(FreeAiCatalog.videoTools, key = { it.id }) { vid ->
                    VideoToolCard(entry = vid, onOpenUrl = openUrl)
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun FreeAiProviderCard(
    entry: FreeAiCatalogEntry,
    providerType: AiProviderType,
    savedKey: String,
    savedModel: String,
    isActive: Boolean,
    isTesting: Boolean,
    testResult: Pair<Boolean, String>?,
    onOpenSignup: () -> Unit,
    onSave: (String, String) -> Unit,
    onSetActive: () -> Unit,
    onTest: (String, String) -> Unit
) {
    var keyDraft by remember(savedKey) { mutableStateOf(savedKey) }
    var modelDraft by remember(savedModel) { mutableStateOf(savedModel) }
    var showKey by remember { mutableStateOf(false) }
    val isConfigured = !entry.requiresApiKey || savedKey.isNotBlank()

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else if (isConfigured) HoloEmerald.copy(alpha = 0.6f) else HoloPanelBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entry.specialtyBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    else if (isConfigured) HoloEmerald.copy(alpha = 0.16f)
                    else HoloAmber.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = when {
                            isActive -> "PRINCIPAL"
                            isConfigured -> "LIGADA"
                            else -> "SEM CHAVE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isActive -> MaterialTheme.colorScheme.primary
                            isConfigured -> HoloEmerald
                            else -> HoloAmber
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = HoloEmerald.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, HoloEmerald.copy(alpha = 0.35f))
            ) {
                Text(
                    text = entry.freeTierNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = HoloEmerald,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            OutlinedButton(
                onClick = onOpenSignup,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_signup_${entry.id}")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (entry.requiresApiKey) "Abrir site e criar chave grátis" else "Abrir site oficial")
            }

            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text(if (entry.requiresApiKey) "Chave API (${entry.keyHint})" else "Chave API (opcional)") },
                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showKey) "Ocultar chave" else "Mostrar chave"
                        )
                    }
                },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_key_input_${entry.id}")
            )

            OutlinedTextField(
                value = modelDraft,
                onValueChange = { modelDraft = it },
                label = { Text("Modelo (recomendado: ${entry.recommendedModel})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSave(keyDraft, modelDraft) },
                    modifier = Modifier.weight(1f).testTag("ai_save_${entry.id}")
                ) {
                    Text("Guardar")
                }
                OutlinedButton(
                    onClick = {
                        onSave(keyDraft, modelDraft)
                        onSetActive()
                    },
                    enabled = !isActive,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isActive) "Ativa" else "Usar Principal")
                }
            }

            OutlinedButton(
                onClick = { onTest(keyDraft, modelDraft) },
                enabled = !isTesting,
                modifier = Modifier.fillMaxWidth().testTag("ai_test_${entry.id}")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("A testar ligação...")
                } else {
                    Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testar Ligação Real")
                }
            }

            if (testResult != null) {
                val (ok, msg) = testResult
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ok) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = HoloEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ok) HoloEmerald else HoloCrimson
                    )
                }
            }
        }
    }
}

@Composable
private fun InstantVoiceQuickCard(
    onTestInstantVoice: () -> Unit,
    onOpenAndroidTtsSettings: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "VOZ LOCAL INSTANTÂNEA (CORRIGIDA)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "A voz agora sai diretamente pelo motor do telemóvel (sem atraso) com tom grave estilo JARVIS. Se ainda não sair som, toque em 'Definições de Voz Android' e escolha 'Serviços de Fala do Google' (Português).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTestInstantVoice,
                    modifier = Modifier.weight(1f).testTag("test_instant_voice_btn")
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

@Composable
private fun NeuralTtsConfigCard(
    settings: RaphaelSettings,
    onSaveNeuralTts: (Boolean, String, String, String, String) -> Unit
) {
    var enabled by remember(settings.neuralTtsEnabled) { mutableStateOf(settings.neuralTtsEnabled) }
    var endpoint by remember(settings.ttsApiEndpoint) { mutableStateOf(settings.ttsApiEndpoint) }
    var apiKey by remember(settings.ttsApiKey) { mutableStateOf(settings.ttsApiKey) }
    var voiceId by remember(settings.ttsVoiceId) { mutableStateOf(settings.ttsVoiceId) }
    var model by remember(settings.ttsModel) { mutableStateOf(settings.ttsModel) }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, HoloPanelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Voz Neural Externa (Opcional)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Compatível com Kokoro / OpenAI /v1/audio/speech (cai para voz local se falhar)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it },
                label = { Text("Endpoint HTTPS (/v1/audio/speech)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = voiceId,
                onValueChange = { voiceId = it },
                label = { Text("ID da Voz (ex: jarvis / pm_alex)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Modelo TTS (ex: tts-1 ou kokoro)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Chave API TTS (opcional para servidor próprio)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSaveNeuralTts(enabled, endpoint, apiKey, voiceId, model) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guardar Voz Neural")
            }
        }
    }
}

@Composable
private fun VoiceAlternativeCard(
    entry: FreeVoiceToolEntry,
    onOpenUrl: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, HoloPanelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(entry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(entry.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(entry.freeTierNote, style = MaterialTheme.typography.labelSmall, color = HoloEmerald)
            Text(entry.jarvisTip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { onOpenUrl(entry.url) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Abrir ${entry.name.substringBefore(" (")}")
            }
        }
    }
}

@Composable
private fun VideoToolCard(
    entry: FreeVideoToolEntry,
    onOpenUrl: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, HoloPanelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(entry.freeTierNote, style = MaterialTheme.typography.labelSmall, color = HoloEmerald)
            }
            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { onOpenUrl(entry.url) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Abrir ${entry.name}")
            }
        }
    }
}

@Composable
private fun CustomThirdPartyAiCard(
    settings: RaphaelSettings,
    isActive: Boolean,
    onSave: (String, String, String, String) -> Unit,
    onSetActive: () -> Unit
) {
    var name by remember(settings.thirdPartyName) { mutableStateOf(settings.thirdPartyName) }
    var endpoint by remember(settings.thirdPartyEndpoint) { mutableStateOf(settings.thirdPartyEndpoint) }
    var model by remember(settings.thirdPartyModel) { mutableStateOf(settings.thirdPartyModel) }
    var key by remember(settings.thirdPartyApiKey) { mutableStateOf(settings.thirdPartyApiKey) }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.primary else HoloPanelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Outro Provedor Personalizado (HTTPS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Qualquer API compatível com OpenAI (Cloudflare Workers AI, NVIDIA NIM, DeepSeek, Ollama HTTPS, etc.).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Endpoint HTTPS (/chat/completions)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Chave API") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onSave(name, endpoint, key, model) }, modifier = Modifier.weight(1f)) {
                    Text("Guardar")
                }
                OutlinedButton(
                    onClick = {
                        onSave(name, endpoint, key, model)
                        onSetActive()
                    },
                    enabled = !isActive,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isActive) "Ativa" else "Usar Principal")
                }
            }
        }
    }
}

private fun currentKeyFor(type: AiProviderType, s: RaphaelSettings): String = when (type) {
    AiProviderType.GEMINI_REST -> s.geminiApiKey
    AiProviderType.GROQ -> s.groqApiKey
    AiProviderType.OPENROUTER -> s.openRouterApiKey
    AiProviderType.MISTRAL -> s.mistralApiKey
    AiProviderType.HUGGINGFACE -> s.huggingFaceApiKey
    AiProviderType.POLLINATIONS -> s.pollinationsApiKey
    AiProviderType.THIRD_PARTY -> s.thirdPartyApiKey
    AiProviderType.GEMINI -> ""
}

private fun currentModelFor(type: AiProviderType, s: RaphaelSettings, fallback: String): String = when (type) {
    AiProviderType.GEMINI_REST -> s.geminiModel.ifBlank { fallback }
    AiProviderType.GROQ -> s.groqModel.ifBlank { fallback }
    AiProviderType.OPENROUTER -> s.openRouterModel.ifBlank { fallback }
    AiProviderType.MISTRAL -> s.mistralModel.ifBlank { fallback }
    AiProviderType.HUGGINGFACE -> s.huggingFaceModel.ifBlank { fallback }
    AiProviderType.POLLINATIONS -> s.pollinationsTextModel.ifBlank { fallback }
    AiProviderType.THIRD_PARTY -> s.thirdPartyModel.ifBlank { fallback }
    AiProviderType.GEMINI -> fallback
}
