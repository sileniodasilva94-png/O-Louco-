package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.config.AiProviderType
import com.example.config.HologramThemePalette
import com.example.config.RaphaelSettings
import com.example.config.VoiceCaptureMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloEmerald
import com.example.voice.VoiceEngineState

@Composable
fun SettingsSubView(
    settings: RaphaelSettings,
    onUpdateUserTitle: (String) -> Unit,
    onUpdateLanguage: (String) -> Unit,
    onUpdateProvider: (AiProviderType) -> Unit,
    onUpdatePollinations: (String, String, String) -> Unit,
    onUpdateThirdParty: (String, String, String, String) -> Unit,
    onUpdateVoiceTuning: (Float, Float, Boolean, Boolean, Boolean) -> Unit,
    onUpdateRoboticVoice: (Boolean) -> Unit = {},
    onTestRoboticVoice: () -> Unit = {},
    onUpdateVoiceCaptureMode: (VoiceCaptureMode) -> Unit,
    onUpdatePalette: (HologramThemePalette) -> Unit,
    onUpdateConfirmSensitive: (Boolean) -> Unit,
    onUpdateShowInstallBanner: (Boolean) -> Unit,
    voiceState: VoiceEngineState = VoiceEngineState(),
    creatorVerified: Boolean = false,
    onUpdateDoubleClapWake: (Boolean) -> Unit = {},
    onUpdateAutoLearnImportantMessages: (Boolean) -> Unit = {},
    onUpdateCustomSystemRules: (String) -> Unit = {},
    onExportJsonBackup: () -> Unit = {},
    onRequestCreatorUnlock: () -> Unit = {},
    onTestMicNow: () -> Unit = {},
    elevenLabsVoices: List<com.example.voice.ElevenLabsVoiceItem> = emptyList(),
    elevenLabsStatus: String = "",
    isLoadingElevenLabsVoices: Boolean = false,
    onSaveAndTestElevenLabsKey: (String) -> Unit = {},
    onPreviewElevenLabsVoice: (com.example.voice.ElevenLabsVoiceItem) -> Unit = {},
    onChooseElevenLabsVoice: (com.example.voice.ElevenLabsVoiceItem) -> Unit = {},
    onUsePhoneVoiceFallback: () -> Unit = {},
    onToggleDarkMode: (Boolean) -> Unit = {},
    onToggleLargeText: (Boolean) -> Unit = {},
    onToggleLiveCaptions: (Boolean) -> Unit = {},
    onReadScreenAloud: () -> Unit = {}
) {
    var pollKey by remember(settings.pollinationsApiKey) { mutableStateOf(settings.pollinationsApiKey) }
    var pollTextModel by remember(settings.pollinationsTextModel) { mutableStateOf(settings.pollinationsTextModel) }
    var pollImageModel by remember(settings.pollinationsImageModel) { mutableStateOf(settings.pollinationsImageModel) }

    var tpName by remember(settings.thirdPartyName) { mutableStateOf(settings.thirdPartyName) }
    var tpEndpoint by remember(settings.thirdPartyEndpoint) { mutableStateOf(settings.thirdPartyEndpoint) }
    var tpKey by remember(settings.thirdPartyApiKey) { mutableStateOf(settings.thirdPartyApiKey) }
    var tpModel by remember(settings.thirdPartyModel) { mutableStateOf(settings.thirdPartyModel) }

    var pitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }
    var rate by remember(settings.voiceRate) { mutableFloatStateOf(settings.voiceRate) }
    var liveRulesText by remember(settings.customSystemRules) { mutableStateOf(settings.customSystemRules) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 0. Visual & Accessibility (Light/Dark, Large Text, Live Captions, Read Screen)
        item {
            com.example.ui.components.AccessibilityVisualCard(
                settings = settings,
                onToggleDarkMode = onToggleDarkMode,
                onToggleLargeText = onToggleLargeText,
                onToggleLiveCaptions = onToggleLiveCaptions,
                onReadScreenAloud = onReadScreenAloud
            )
        }

        // 0b. ElevenLabs Free Tier Voice Selector
        item {
            com.example.ui.components.ElevenLabsVoiceCard(
                settings = settings,
                voices = elevenLabsVoices,
                statusMessage = elevenLabsStatus,
                isLoading = isLoadingElevenLabsVoices,
                onSaveAndTestKey = onSaveAndTestElevenLabsKey,
                onPreviewVoice = onPreviewElevenLabsVoice,
                onChooseVoice = onChooseElevenLabsVoice,
                onUsePhoneVoiceFallback = onUsePhoneVoiceFallback
            )
        }

        // 1. Identity & Treatment
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "IDENTIDADE & TRATAMENTO DO CRIADOR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Criado por Silenio da Silva",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Monarca das Sombras", "Senhor dos Mistérios", "O Louco")) { title ->
                            FilterChip(
                                selected = settings.userTitle == title,
                                onClick = { onUpdateUserTitle(title) },
                                label = { Text(title) }
                            )
                        }
                    }
                    Text(
                        text = "Idioma principal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("pt-PT" to "Português (PT)", "pt-BR" to "Português (BR)", "en-US" to "English", "es-ES" to "Español")) { (code, label) ->
                            FilterChip(
                                selected = settings.languageTag == code,
                                onClick = { onUpdateLanguage(code) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // 2. AI Providers
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "PROVEDORES DE INTELIGÊNCIA ARTIFICIAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    AiProviderType.entries.forEach { prov ->
                        FilterChip(
                            selected = settings.activeProvider == prov,
                            onClick = { onUpdateProvider(prov) },
                            label = { Text(prov.displayName) },
                            modifier = Modifier.testTag("provider_chip_${prov.name.lowercase()}")
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Configuração Pollinations AI", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = pollTextModel,
                        onValueChange = { pollTextModel = it },
                        label = { Text("Modelo de texto (ex: openai)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pollImageModel,
                        onValueChange = { pollImageModel = it },
                        label = { Text("Modelo de imagem (ex: flux)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pollKey,
                        onValueChange = { pollKey = it },
                        label = { Text("Chave API Pollinations (opcional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdatePollinations(pollKey, pollTextModel, pollImageModel) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar Pollinations")
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Terceiro Provedor (API compatível HTTPS)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = tpName,
                        onValueChange = { tpName = it },
                        label = { Text("Nome do provedor") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tpEndpoint,
                        onValueChange = { tpEndpoint = it },
                        label = { Text("Endpoint HTTPS (/chat/completions)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tpModel,
                        onValueChange = { tpModel = it },
                        label = { Text("Nome do modelo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tpKey,
                        onValueChange = { tpKey = it },
                        label = { Text("Chave API secreta") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateThirdParty(tpName, tpEndpoint, tpKey, tpModel) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar Terceiro Provedor")
                    }
                }
            }
        }

        // 3. Voice & Hologram Appearance & Privacy
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "VOZ ROBÓTICA & MOTOR DE ESCUTA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text("Motor de captação contínua (inclusive com ecrã bloqueado)", style = MaterialTheme.typography.titleMedium)
                    VoiceCaptureMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.voiceCaptureMode == mode,
                            onClick = { onUpdateVoiceCaptureMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("voice_mode_${mode.name.lowercase()}")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ativação por palavra-chave \"Raphael\"", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.wakeWordEnabled,
                            onCheckedChange = {
                                onUpdateVoiceTuning(pitch, rate, it, settings.voiceOutputEnabled, settings.autoSpeakResponses)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Respostas faladas automáticas", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.autoSpeakResponses,
                            onCheckedChange = {
                                onUpdateVoiceTuning(pitch, rate, settings.wakeWordEnabled, settings.voiceOutputEnabled, it)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Filtro DSP Metálico (opcional — desligue p/ voz instantânea)", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.roboticVoiceEnabled,
                            onCheckedChange = onUpdateRoboticVoice,
                            modifier = Modifier.testTag("robotic_voice_switch")
                        )
                    }

                    Button(
                        onClick = onTestRoboticVoice,
                        modifier = Modifier.fillMaxWidth().testTag("test_robotic_voice_button")
                    ) {
                        Text(if (settings.roboticVoiceEnabled) "Testar Voz com Filtro DSP" else "Testar Voz Instantânea")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pedir confirmação antes de ligar/enviar mensagens", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.confirmSensitiveActions,
                            onCheckedChange = onUpdateConfirmSensitive
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mostrar painel de instalação no ecrã inicial", modifier = Modifier.weight(1f))
                        Switch(
                            checked = !settings.hideInstallSetupBanner,
                            onCheckedChange = { show -> onUpdateShowInstallBanner(show) }
                        )
                    }

                    Text("Tom robótico (Pitch): ${"%.2f".format(pitch)}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = pitch,
                        onValueChange = { pitch = it },
                        onValueChangeFinished = {
                            onUpdateVoiceTuning(pitch, rate, settings.wakeWordEnabled, settings.voiceOutputEnabled, settings.autoSpeakResponses)
                        },
                        valueRange = 0.55f..1.25f
                    )

                    Text("Velocidade da fala: ${"%.2f".format(rate)}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = rate.coerceIn(0.70f, 1.85f),
                        onValueChange = { rate = it },
                        onValueChangeFinished = {
                            onUpdateVoiceTuning(pitch, rate, settings.wakeWordEnabled, settings.voiceOutputEnabled, settings.autoSpeakResponses)
                        },
                        valueRange = 0.70f..1.85f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Despertar com Palmas Duplas (2 palmas)", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.doubleClapWakeEnabled,
                            onCheckedChange = onUpdateDoubleClapWake,
                            modifier = Modifier.testTag("double_clap_wake_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aprender mensagens importantes (ignora senhas/OTP)", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.autoLearnImportantMessages,
                            onCheckedChange = onUpdateAutoLearnImportantMessages,
                            modifier = Modifier.testTag("auto_learn_msgs_switch")
                        )
                    }

                    // Live Mic Diagnostic Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (voiceState.isMicrophoneActive) HoloEmerald.copy(alpha = 0.6f) else HoloAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "DIAGNÓSTICO DE MICROFONE AO VIVO",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (voiceState.isMicrophoneActive) HoloEmerald else HoloAmber
                            )
                            Text("Motor ativo: ${voiceState.activeEngineName}", style = MaterialTheme.typography.bodySmall)
                            Text("Estado: ${voiceState.statusExplanation}", style = MaterialTheme.typography.bodySmall)
                            if (voiceState.lastHeardTranscript.isNotBlank()) {
                                Text("Última fala ouvida: \"${voiceState.lastHeardTranscript}\"", style = MaterialTheme.typography.bodySmall, color = HoloEmerald)
                            }
                            if (voiceState.lastErrorLabel.isNotBlank()) {
                                Text("Último erro: ${voiceState.lastErrorLabel}", style = MaterialTheme.typography.bodySmall, color = HoloAmber)
                            }
                            LinearProgressIndicator(
                                progress = { voiceState.audioLevel.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                            )
                            OutlinedButton(
                                onClick = onTestMicNow,
                                modifier = Modifier.fillMaxWidth().testTag("test_mic_diagnostic_btn")
                            ) {
                                Text("Testar Microfone Agora")
                            }
                        }
                    }

                    // Creator Live Rules Editor (instant behavior update WITHOUT wiping memory!)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ATUALIZAR REGRAS AO VIVO (CRIADOR 1988004)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Edite instruções e comportamentos do Raphael instantaneamente sem reinstalar nem apagar a memória. Nota: atualizar o APK por cima da versão anterior também preserva a memória local.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (creatorVerified) {
                                OutlinedTextField(
                                    value = liveRulesText,
                                    onValueChange = { liveRulesText = it },
                                    label = { Text("Comandos / diretrizes personalizadas do Criador") },
                                    placeholder = { Text("Ex.: Responde sempre de forma curta e direta; prioriza fontes em português...") },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth().testTag("creator_live_rules_input")
                                )
                                Button(
                                    onClick = { onUpdateCustomSystemRules(liveRulesText) },
                                    modifier = Modifier.fillMaxWidth().testTag("save_creator_live_rules_btn")
                                ) {
                                    Text("Aplicar Regras Imediatamente")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onRequestCreatorUnlock,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Desbloquear com Código do Criador")
                                }
                            }
                            OutlinedButton(
                                onClick = onExportJsonBackup,
                                modifier = Modifier.fillMaxWidth().testTag("export_json_backup_btn")
                            ) {
                                Text("Exportar Backup JSON (Memória + Regras)")
                            }
                        }
                    }

                    Text("Temas & Paletas Holográficas (${HologramThemePalette.entries.size})", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HologramThemePalette.entries) { palette ->
                            val swatchColor = remember(palette.hex) {
                                runCatching { Color(android.graphics.Color.parseColor(palette.hex)) }
                                    .getOrDefault(Color(0xFF00D9FF))
                            }
                            FilterChip(
                                selected = settings.hologramPalette == palette,
                                onClick = { onUpdatePalette(palette) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                    )
                                },
                                label = { Text(palette.label) },
                                modifier = Modifier.testTag("theme_chip_${palette.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}
