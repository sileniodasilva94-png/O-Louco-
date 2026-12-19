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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RecordVoiceOver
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
    onTestOfflineSpeechOutput: () -> Unit
) {
    val hasAnyInstalled = voskState.installedModelIds.isNotEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Master 100% Offline AI Toggle Card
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
                                    text = "MODO IA 100% OFFLINE",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (settings.offlineAiMode) {
                                        "Ativo — zero internet, tudo no telemóvel"
                                    } else {
                                        "Automático quando ficar sem internet"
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

                    Text(
                        text = "Quando ativo (ou sem rede), o RAPHAEL usa o seu próprio cérebro local + memória persistente + calculadora/conversor + rascunhos/roteiros/letras + controlo do telemóvel + motor vocal offline próprio (Vosk).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onTestOfflineVoiceCapture,
                            enabled = hasAnyInstalled,
                            modifier = Modifier.weight(1f).testTag("test_vosk_mic_btn")
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testar Microfone", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onTestOfflineSpeechOutput,
                            modifier = Modifier.weight(1f).testTag("test_local_tts_btn")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testar Voz Local", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Vosk Self-Contained Offline Speech Recognition Download Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, if (hasAnyInstalled) HoloEmerald.copy(alpha = 0.55f) else HoloAmber.copy(alpha = 0.65f)),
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
                            text = "MOTOR DE VOZ OFFLINE PRÓPRIO (VOSK)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAnyInstalled) HoloEmerald else HoloAmber
                        )
                    }
                    Text(
                        text = "Substitui completamente o reconhecimento de voz do telemóvel (que falha offline). Funciona em telemóveis 32-bit e 64-bit, mesmo em Modo Avião, sem depender da Google.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = voskState.statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (voskState.errorMessage != null) HoloCrimson else if (hasAnyInstalled) HoloEmerald else MaterialTheme.colorScheme.onSurface
                    )
                    if (!voskState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = voskState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = HoloCrimson
                        )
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
                }
            }
        }

        // 3. Downloadable Offline Voice Packs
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

        // 4. What Works 100% Offline Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "O QUE FUNCIONA SEM INTERNET",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val bullets = listOf(
                        "Comando por voz 100% offline (Vosk neural — não usa o motor do celular)",
                        "Voz falada instantânea (TTS local Android)",
                        "Abrir apps, câmara, galeria, Wi-Fi, Bluetooth e lanterna",
                        "Alarmes, temporizadores, agenda e lista de tarefas",
                        "Consulta à sua Memória Persistente e criações salvas",
                        "Calculadora, percentagens, raiz quadrada e conversor de unidades",
                        "Rascunhos offline de documentos, roteiros de vídeo e letras (exportar PDF)",
                        "Base de conhecimento local (ciência, saúde, estudo, finanças, programação)"
                    )
                    bullets.forEach { b ->
                        Text(
                            text = "• $b",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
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
    onTestOfflineSpeechOutput: () -> Unit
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
                    text = "IA OFFLINE & VOZ PRÓPRIA",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Motor Vosk independente (32-bit e 64-bit)",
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
            onTestOfflineSpeechOutput = onTestOfflineSpeechOutput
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
                    color = when {
                        isInstalled -> HoloEmerald.copy(alpha = 0.18f)
                        else -> AbyssalVoid.copy(alpha = 0.7f)
                    },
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
