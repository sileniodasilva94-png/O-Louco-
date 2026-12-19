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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.config.RaphaelSettings
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.voice.RaphaelVoiceService
import com.example.voice.VoskManagerState
import com.example.voice.VoskModelSpec
import com.example.voice.VoskOfflineSpeechManager

@Composable
fun OfflineModeSubView(
    settings: RaphaelSettings,
    voskState: VoskManagerState,
    onToggleOfflineMode: (Boolean) -> Unit,
    onDownloadModel: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteModel: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onTestOfflineVoiceCapture: () -> Unit,
    onTestOfflineSpeechOutput: () -> Unit,
    onOpenOllamaSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val hasAnyInstalled = voskState.installedModelIds.isNotEmpty()
    val ttsReady = voskState.offlineTtsReady == true

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Master Switch + 3-Pillar Overview
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(
                    width = if (settings.offlineAiMode) 1.5.dp else 1.dp,
                    color = if (settings.offlineAiMode) HoloEmerald else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (settings.offlineAiMode) Icons.Default.WifiOff else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (settings.offlineAiMode) HoloEmerald else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "SISTEMA IA 100% OFFLINE (3 MOTORES)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (settings.offlineAiMode) {
                                        "ATIVO — 1. OUVIR • 2. PENSAR/ESCREVER • 3. FALAR"
                                    } else {
                                        "Ative manualmente ou funciona automático sem rede"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (settings.offlineAiMode) HoloEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.offlineAiMode,
                            onCheckedChange = onToggleOfflineMode,
                            modifier = Modifier.testTag("offline_mode_master_switch")
                        )
                    }

                    // Visual 3-Pillar Status Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PillarBadge("1. OUVIR", if (hasAnyInstalled) "PRONTO" else "BAIXAR", hasAnyInstalled, Modifier.weight(1f))
                        PillarBadge("2. ESCREVER", "PRONTO", true, Modifier.weight(1f))
                        PillarBadge("3. FALAR", if (ttsReady) "PRONTO" else "VERIFICAR", ttsReady, Modifier.weight(1f))
                    }
                }
            }
        }

        // PILLAR 1: OUVIR (Vosk Neural Offline STT)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, if (hasAnyInstalled) HoloEmerald.copy(alpha = 0.6f) else HoloAmber.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (hasAnyInstalled) HoloEmerald else HoloAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "1. OUVIR — VOZ OFFLINE PRÓPRIA (VOSK)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAnyInstalled) HoloEmerald else HoloAmber
                        )
                    }
                    Text(
                        text = "Substitui completamente o microfone/Google do telemóvel. Baixe o pacote abaixo (31 MB), depois toque em 'Testar Microfone Offline'.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = voskState.statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (voskState.errorMessage != null) HoloCrimson else if (hasAnyInstalled) HoloEmerald else MaterialTheme.colorScheme.onSurface
                    )
                    if (!voskState.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = HoloCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, HoloCrimson.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Detalhe técnico: ${voskState.errorMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = HoloCrimson,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    val isWorking = voskState.downloadingModelId != null || voskState.extractingModelId != null
                    if (isWorking) {
                        LinearProgressIndicator(
                            progress = { voskState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        if (voskState.downloadingModelId != null) {
                            OutlinedButton(
                                onClick = onCancelDownload,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancelar Download")
                            }
                        }
                    }

                    Button(
                        onClick = onTestOfflineVoiceCapture,
                        enabled = hasAnyInstalled,
                        modifier = Modifier.fillMaxWidth().testTag("test_vosk_mic_btn")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasAnyInstalled) "Testar Microfone Offline (OUVIR)" else "Baixe o pacote PT abaixo primeiro")
                    }
                }
            }
        }

        // Downloadable Vosk Language Packs
        items(VoskOfflineSpeechManager.supportedModels, key = { it.id }) { spec ->
            VoskModelPackCard(
                spec = spec,
                isInstalled = voskState.installedModelIds.contains(spec.id),
                isActive = settings.voskModelId == spec.id,
                isDownloading = voskState.downloadingModelId == spec.id,
                isExtracting = voskState.extractingModelId == spec.id,
                anyBusy = voskState.downloadingModelId != null || voskState.extractingModelId != null,
                onDownload = { onDownloadModel(spec.id) },
                onSelect = { onSelectModel(spec.id) },
                onDelete = { onDeleteModel(spec.id) }
            )
        }

        // PILLAR 2: ESCREVER & PENSAR (Built-in Offline Brain + Ollama HTTPS)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloEmerald.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = HoloEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "2. ESCREVER & PENSAR — IA LOCAL INTEGRADA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = HoloEmerald
                        )
                    }
                    Text(
                        text = "O motor local do RAPHAEL já está instalado dentro do app (0 MB extra). Escreve roteiros, letras, resumos, piadas, cumprimentos, cálculos, conversões, consulta memórias e comanda o telemóvel sem internet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = AbyssalVoid.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, HoloPanelBorder),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Nota técnica de hardware (32-bit vs 64-bit):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = HoloAmber
                            )
                            Text(
                                text = "Telemóveis 32-bit (armeabi-v7a) não suportam modelos LLM gigantes (.gguf de 2–8 GB) localmente sem travar. Para IA pesada offline (Llama / Gemma), ligue ao Ollama no computador via URL HTTPS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenOllamaSettings,
                        modifier = Modifier.fillMaxWidth().testTag("open_ollama_cfg_btn")
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (settings.ollamaBaseUrl.isNotBlank()) "Ollama configurado (${settings.ollamaModel})"
                            else "Configurar Ollama Local (Opcional)"
                        )
                    }
                }
            }
        }

        // PILLAR 3: FALAR (Offline Portuguese TTS Installer + Tester)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, if (ttsReady) HoloEmerald.copy(alpha = 0.6f) else HoloAmber.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (ttsReady) HoloEmerald else HoloAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "3. FALAR — SÍNTESE VOCAL OFFLINE (PORTUGUÊS)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (ttsReady) HoloEmerald else HoloAmber
                        )
                    }
                    Text(
                        text = voskState.offlineTtsStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ttsReady) HoloEmerald else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Se o telemóvel não falar offline, toque em 'Instalar Voz PT Offline' e baixe o pacote de Português nas Definições de Voz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onTestOfflineSpeechOutput,
                            modifier = Modifier.weight(1f).testTag("test_local_tts_btn")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testar Voz (FALAR)", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { RaphaelVoiceService.openInstallTtsVoiceData(context) },
                            modifier = Modifier.weight(1f).testTag("install_offline_tts_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Instalar Voz PT", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { RaphaelVoiceService.openAndroidTtsSettings(context) },
                        modifier = Modifier.fillMaxWidth().testTag("open_tts_settings_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir Definições de Voz do Android")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun PillarBadge(
    title: String,
    status: String,
    ready: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (ready) HoloEmerald else HoloAmber
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun OfflineModeScreen(
    settings: RaphaelSettings,
    voskState: VoskManagerState,
    onBack: () -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onDownloadModel: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteModel: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onTestOfflineVoiceCapture: () -> Unit,
    onTestOfflineSpeechOutput: () -> Unit,
    onOpenOllamaSettings: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.testTag("offline_screen_back_btn")
            ) {
                Text("Voltar")
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "IA OFFLINE • 3 MOTORES",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ouvir (Vosk) • Escrever (Local) • Falar (TTS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        OfflineModeSubView(
            settings = settings,
            voskState = voskState,
            onToggleOfflineMode = onToggleOfflineMode,
            onDownloadModel = onDownloadModel,
            onCancelDownload = onCancelDownload,
            onDeleteModel = onDeleteModel,
            onSelectModel = onSelectModel,
            onTestOfflineVoiceCapture = onTestOfflineVoiceCapture,
            onTestOfflineSpeechOutput = onTestOfflineSpeechOutput,
            onOpenOllamaSettings = onOpenOllamaSettings
        )
    }
}

@Composable
private fun VoskModelPackCard(
    spec: VoskModelSpec,
    isInstalled: Boolean,
    isActive: Boolean,
    isDownloading: Boolean,
    isExtracting: Boolean,
    anyBusy: Boolean,
    onDownload: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(
            width = if (isActive && isInstalled) 1.5.dp else 1.dp,
            color = when {
                isActive && isInstalled -> HoloEmerald
                isInstalled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> HoloPanelBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vosk_pack_${spec.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = spec.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isInstalled) HoloEmerald.copy(alpha = 0.18f) else AbyssalVoid.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, if (isInstalled) HoloEmerald else HoloPanelBorder)
                ) {
                    Text(
                        text = if (isInstalled) "PRONTO" else "~${spec.approxSizeMb} MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isInstalled) HoloEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isDownloading || isExtracting -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isExtracting) "A instalar..." else "A baixar...")
                        }
                    }
                    isInstalled -> {
                        Button(
                            onClick = onSelect,
                            enabled = !isActive,
                            modifier = Modifier.weight(1f).testTag("vosk_select_${spec.id}")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isActive) "Voz Offline Ativa" else "Usar este Idioma")
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("vosk_delete_${spec.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Remover pacote ${spec.label}",
                                tint = HoloCrimson
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = onDownload,
                            enabled = !anyBusy,
                            modifier = Modifier.weight(1f).testTag("vosk_download_${spec.id}")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Baixar Voz Offline (~${spec.approxSizeMb} MB)")
                        }
                    }
                }
            }
        }
    }
}
