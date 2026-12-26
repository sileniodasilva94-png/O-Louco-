package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.config.AiProviderType
import com.example.config.HologramThemePalette
import com.example.config.RaphaelSettings
import com.example.config.VoiceCaptureMode
import com.example.core.ActionExecutionResult
import com.example.core.CapturedNotification
import com.example.core.DeviceTelemetry
import com.example.core.InstalledAppInfo
import com.example.data.MemoryEntity
import com.example.system.RaphaelControleAndroid
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.voice.VoskManagerState

enum class SistemaSection(val label: String) {
    MEMORIA("Memória"),
    OFFLINE("Offline & Voz"),
    CONTROLOS("Controlos"),
    DISPOSITIVO("Dispositivo"),
    PERMISSOES("Permissões"),
    CONFIGURACOES("Configurações")
}

@Composable
fun SistemaScreen(
    settings: RaphaelSettings,
    memories: List<MemoryEntity>,
    telemetry: DeviceTelemetry,
    installedApps: List<InstalledAppInfo>,
    notifications: List<CapturedNotification>,
    deviceController: RaphaelControleAndroid,
    onSaveMemory: (String, String, String, Int, MemoryEntity?) -> Unit,
    onDeleteMemory: (MemoryEntity) -> Unit,
    onReplyNotification: (String, String) -> Unit,
    onExecuteDeviceAction: (() -> ActionExecutionResult) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onRequestPermission: (String) -> Unit,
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
    voskState: VoskManagerState = VoskManagerState(),
    onToggleOfflineMode: (Boolean) -> Unit = {},
    onDownloadVoskModel: (String) -> Unit = {},
    onCancelVoskDownload: () -> Unit = {},
    onDeleteVoskModel: (String) -> Unit = {},
    onSelectVoskModel: (String) -> Unit = {},
    onTestOfflineVoiceCapture: () -> Unit = {},
    onTestOfflineSpeechOutput: () -> Unit = {},
    creatorSecurityState: com.example.security.CreatorSecurityState = com.example.security.CreatorSecurityState(),
    onRequestCreatorUnlock: () -> Unit = {},
    onLockCreatorSession: () -> Unit = {},
    onSaveRemoteBlocklistUrl: (String) -> Unit = {},
    onCheckRemoteBlocklistNow: () -> Unit = {},
    onSetLocalCopyBlocked: (Boolean) -> Unit = {},
    onRequestEssentialPermissions: () -> Unit = {},
    onPickMediaFolder: () -> Unit = {},
    voiceState: com.example.voice.VoiceEngineState = com.example.voice.VoiceEngineState(),
    onUpdateDoubleClapWake: (Boolean) -> Unit = {},
    onUpdateAutoLearnImportantMessages: (Boolean) -> Unit = {},
    onUpdateCustomSystemRules: (String) -> Unit = {},
    onExportJsonBackup: () -> Unit = {},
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
    var section by remember { mutableStateOf(SistemaSection.MEMORIA) }

    BackHandler(enabled = section != SistemaSection.MEMORIA) {
        section = SistemaSection.MEMORIA
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbyssalVoid, DeepSpaceSurface, AbyssalVoid)))
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "SISTEMA & NÚCLEO ANDROID",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Memória persistente, controlo do dispositivo, permissões e provedores IA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SistemaSection.entries) { item ->
                FilterChip(
                    selected = section == item,
                    onClick = { section = item },
                    label = { Text(item.label) },
                    modifier = Modifier.testTag("sistema_tab_${item.name.lowercase()}")
                )
            }
        }

        when (section) {
            SistemaSection.MEMORIA -> MemorySubView(
                memories = memories,
                onSave = onSaveMemory,
                onDelete = onDeleteMemory
            )

            SistemaSection.OFFLINE -> OfflineModeSubView(
                settings = settings,
                voskState = voskState,
                onToggleOfflineMode = onToggleOfflineMode,
                onDownloadModel = onDownloadVoskModel,
                onCancelDownload = onCancelVoskDownload,
                onDeleteModel = onDeleteVoskModel,
                onSelectModel = onSelectVoskModel,
                onTestOfflineVoiceCapture = onTestOfflineVoiceCapture,
                onTestOfflineSpeechOutput = onTestOfflineSpeechOutput
            )

            SistemaSection.CONTROLOS -> ControlsSubView(
                installedApps = installedApps,
                notifications = notifications,
                deviceController = deviceController,
                onReplyNotification = onReplyNotification,
                onExecute = onExecuteDeviceAction
            )

            SistemaSection.DISPOSITIVO -> DeviceSubView(
                telemetry = telemetry,
                onRefresh = onRefreshTelemetry
            )

            SistemaSection.PERMISSOES -> PermissionsSubView(
                settings = settings,
                deviceController = deviceController,
                onRequestPermission = onRequestPermission,
                onRequestEssentialPermissions = onRequestEssentialPermissions,
                onPickMediaFolder = onPickMediaFolder,
                onExecute = onExecuteDeviceAction
            )

            SistemaSection.CONFIGURACOES -> Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    com.example.ui.components.CreatorControlPanelCard(
                        settings = settings,
                        securityState = creatorSecurityState,
                        onRequestUnlock = onRequestCreatorUnlock,
                        onLockSession = onLockCreatorSession,
                        onSaveRemoteUrl = onSaveRemoteBlocklistUrl,
                        onCheckRemoteNow = onCheckRemoteBlocklistNow,
                        onSetLocalBlocked = onSetLocalCopyBlocked
                    )
                }
                SettingsSubView(
                    settings = settings,
                    onUpdateUserTitle = onUpdateUserTitle,
                    onUpdateLanguage = onUpdateLanguage,
                    onUpdateProvider = onUpdateProvider,
                    onUpdatePollinations = onUpdatePollinations,
                    onUpdateThirdParty = onUpdateThirdParty,
                    onUpdateVoiceTuning = onUpdateVoiceTuning,
                    onUpdateRoboticVoice = onUpdateRoboticVoice,
                    onTestRoboticVoice = onTestRoboticVoice,
                    onUpdateVoiceCaptureMode = onUpdateVoiceCaptureMode,
                    onUpdatePalette = onUpdatePalette,
                    onUpdateConfirmSensitive = onUpdateConfirmSensitive,
                    onUpdateShowInstallBanner = onUpdateShowInstallBanner,
                    voiceState = voiceState,
                    creatorVerified = creatorSecurityState.creatorVerified,
                    onUpdateDoubleClapWake = onUpdateDoubleClapWake,
                    onUpdateAutoLearnImportantMessages = onUpdateAutoLearnImportantMessages,
                    onUpdateCustomSystemRules = onUpdateCustomSystemRules,
                    onExportJsonBackup = onExportJsonBackup,
                    onRequestCreatorUnlock = onRequestCreatorUnlock,
                    onTestMicNow = onTestMicNow,
                    elevenLabsVoices = elevenLabsVoices,
                    elevenLabsStatus = elevenLabsStatus,
                    isLoadingElevenLabsVoices = isLoadingElevenLabsVoices,
                    onSaveAndTestElevenLabsKey = onSaveAndTestElevenLabsKey,
                    onPreviewElevenLabsVoice = onPreviewElevenLabsVoice,
                    onChooseElevenLabsVoice = onChooseElevenLabsVoice,
                    onUsePhoneVoiceFallback = onUsePhoneVoiceFallback,
                    onToggleDarkMode = onToggleDarkMode,
                    onToggleLargeText = onToggleLargeText,
                    onToggleLiveCaptions = onToggleLiveCaptions,
                    onReadScreenAloud = onReadScreenAloud
                )
            }
        }
    }
}

@Composable
private fun MemorySubView(
    memories: List<MemoryEntity>,
    onSave: (String, String, String, Int, MemoryEntity?) -> Unit,
    onDelete: (MemoryEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    val filtered = remember(memories, query) {
        if (query.isBlank()) memories
        else memories.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.content.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Pesquisar memória persistente...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        editingMemory = null
                        showDialog = true
                    },
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("add_memory_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nova memória")
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.Memory,
                    message = "Nenhuma memória encontrada. Limpar o chat nunca apaga a memória persistente."
                )
            }
        } else {
            items(filtered, key = { it.id }) { mem ->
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
                            Text(
                                text = "${mem.category} • IMPORTÂNCIA ${mem.importance}/5",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = mem.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = mem.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            editingMemory = mem
                            showDialog = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar memória")
                        }
                        IconButton(onClick = { onDelete(mem) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar memória")
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        MemoryEditorDialog(
            existing = editingMemory,
            onDismiss = { showDialog = false },
            onConfirm = { cat, title, content, imp ->
                onSave(cat, title, content, imp, editingMemory)
                showDialog = false
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    existing: MemoryEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Int) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: "PREFERENCIA") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var content by remember { mutableStateOf(existing?.content ?: "") }
    var importance by remember { mutableIntStateOf(existing?.importance ?: 4) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedHoloSurface,
        title = { Text(if (existing == null) "Nova Memória" else "Editar Memória") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("PREFERENCIA", "INSTRUCAO", "PROJETO", "FATO")) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Informação a reter") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { level ->
                        FilterChip(
                            selected = importance == level,
                            onClick = { importance = level },
                            label = { Text("$level") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(category, title, content, importance) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ControlsSubView(
    installedApps: List<InstalledAppInfo>,
    notifications: List<CapturedNotification>,
    deviceController: RaphaelControleAndroid,
    onReplyNotification: (String, String) -> Unit,
    onExecute: (() -> ActionExecutionResult) -> Unit
) {
    var appFilter by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<CapturedNotification?>(null) }
    var replyText by remember { mutableStateOf("") }
    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps.take(16)
        else installedApps.filter { it.label.contains(appFilter, ignoreCase = true) }.take(20)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "ATALHOS AUTORIZADOS ANDROID",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            val actions = listOf(
                Triple("Câmara", Icons.Default.CameraAlt) { deviceController.openCamera() },
                Triple("Galeria", Icons.Default.PhotoLibrary) { deviceController.openGallery() },
                Triple("Navegador", Icons.Default.Language) { deviceController.openBrowser() },
                Triple("YouTube", Icons.Default.PlayCircle) { deviceController.openYouTube() },
                Triple("Telefone", Icons.Default.Phone) { deviceController.openPhoneDialer() },
                Triple("Calendário", Icons.Default.CalendarMonth) { deviceController.openCalendar() },
                Triple("Wi-Fi", Icons.Default.Wifi) { deviceController.openSystemSettings("wifi") },
                Triple("Bluetooth", Icons.Default.Bluetooth) { deviceController.openSystemSettings("bluetooth") },
                Triple("Definições", Icons.Default.Settings) { deviceController.openSystemSettings("main") },
                Triple("Lanterna", Icons.Default.FlashlightOn) { deviceController.toggleFlashlight() },
                Triple("TV / Cast", Icons.Default.Cast) { deviceController.openCastSettings() },
                Triple("Casa Intel.", Icons.Default.Home) { deviceController.openSmartHomeAppOrFallback() }
            )
            actions.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (label, icon, act) ->
                        OutlinedButton(
                            onClick = { onExecute(act) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = { onExecute { deviceController.getPairedBluetoothDeviceNames().second } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Listar Fones, Colunas & TVs Bluetooth Pareados")
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "NOTIFICAÇÕES AUTORIZADAS (${notifications.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (!deviceController.isNotificationListenerEnabled()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, HoloAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ative o acesso às notificações para o RAPHAEL ler e responder mensagens (WhatsApp, SMS e E-mail).",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = { onExecute { deviceController.openNotificationAccessSettings() } }) {
                            Text("Autorizar")
                        }
                    }
                }
            }
        } else if (notifications.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.Notifications,
                    message = "Leitor autorizado e ativo. Novas notificações aparecerão aqui."
                )
            }
        } else {
            items(notifications.take(10), key = { it.key }) { n ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, if (n.isImportant) HoloAmber else HoloPanelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${n.appName} ${if (n.isImportant) "• PRIORITÁRIA" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (n.isImportant) HoloAmber else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (n.canReply) {
                                IconButton(onClick = {
                                    replyingTo = n
                                    replyText = ""
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Reply,
                                        contentDescription = "Responder notificação",
                                        tint = HoloEmerald
                                    )
                                }
                            }
                        }
                        Text(text = n.title, style = MaterialTheme.typography.titleMedium)
                        Text(text = n.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (replyingTo != null) {
            item {
                AlertDialog(
                    onDismissRequest = { replyingTo = null },
                    containerColor = ElevatedHoloSurface,
                    title = { Text("Responder a ${replyingTo?.title}") },
                    text = {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            label = { Text("Escreva a sua resposta...") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val target = replyingTo
                                if (target != null && replyText.isNotBlank()) {
                                    onReplyNotification(target.key, replyText)
                                }
                                replyingTo = null
                            },
                            enabled = replyText.isNotBlank()
                        ) { Text("Enviar") }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { replyingTo = null }) { Text("Cancelar") }
                    }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "APLICAÇÕES INSTALADAS (${installedApps.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                value = appFilter,
                onValueChange = { appFilter = it },
                label = { Text("Filtrar aplicação...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }

        items(filteredApps, key = { it.packageName }) { app ->
            Card(
                onClick = { onExecute { deviceController.openAppByNameOrPackage(app.packageName) } },
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = app.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Abrir", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun DeviceSubView(
    telemetry: DeviceTelemetry,
    onRefresh: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TELEMETRIA EM TEMPO REAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Atualizar telemetria", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Atualizar")
                }
            }
        }

        item {
            val archLabel = if (telemetry.is32BitOnly) "32-bit (${telemetry.cpuAbi}) • Otimizado" else "64-bit (${telemetry.cpuAbi})"
            val freeStorage = "%.1f GB livres".format(telemetry.storageFreeGb)
            val rows = listOf(
                Triple("Dispositivo", "${telemetry.manufacturer} ${telemetry.deviceModel}", Icons.Default.PhoneAndroid),
                Triple("Arquitetura CPU", archLabel, Icons.Default.Memory),
                Triple("Memória RAM", "${telemetry.ramFreeMb} MB livres de ${telemetry.ramTotalMb} MB", Icons.Default.Memory),
                Triple("Armazenamento", freeStorage, Icons.Default.Storage),
                Triple("Sistema", "Android ${telemetry.androidVersion} (API ${telemetry.sdkInt})", Icons.Default.Settings),
                Triple("Bateria", "${telemetry.batteryPercent}% (${if (telemetry.isCharging) "A carregar" else "Em uso"})", Icons.Default.BatteryChargingFull),
                Triple("Conectividade", telemetry.networkStatus, Icons.Default.Wifi),
                Triple("Data e Hora", "${telemetry.dateFormatted} • ${telemetry.timeFormatted}", Icons.Default.CalendarMonth)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (label, value, icon) ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                        border = BorderStroke(1.dp, HoloPanelBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(value, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsSubView(
    settings: RaphaelSettings,
    deviceController: RaphaelControleAndroid,
    onRequestPermission: (String) -> Unit,
    onRequestEssentialPermissions: () -> Unit,
    onPickMediaFolder: () -> Unit,
    onExecute: (() -> ActionExecutionResult) -> Unit
) {
    val permissionRows = buildList {
        add(Triple("Microfone (Escuta Contínua)", deviceController.hasPermission(Manifest.permission.RECORD_AUDIO)) {
            onRequestPermission(Manifest.permission.RECORD_AUDIO)
        })
        add(Triple("Telefone Direto (Ligar sem tocar)", deviceController.hasPermission(Manifest.permission.CALL_PHONE)) {
            onRequestPermission(Manifest.permission.CALL_PHONE)
        })
        add(Triple("SMS Direto (Enviar em 2º plano)", deviceController.hasPermission(Manifest.permission.SEND_SMS)) {
            onRequestPermission(Manifest.permission.SEND_SMS)
        })
        add(Triple("Contactos (Chamadas / SMS / WhatsApp)", deviceController.hasPermission(Manifest.permission.READ_CONTACTS)) {
            onRequestPermission(Manifest.permission.READ_CONTACTS)
        })
        add(Triple("Leitura & Resposta Rápida de Notificações (WhatsApp)", deviceController.isNotificationListenerEnabled()) {
            onExecute { deviceController.openNotificationAccessSettings() }
        })
        val accSettingOn = deviceController.isWhatsAppAutoSendEnabled()
        val accLive = com.example.system.RaphaelUiAutomationEngine.isConnected()
        val accLabel = when {
            accLive -> "Automação & Envio WhatsApp (CONECTADO AO VIVO)"
            accSettingOn -> "Automação & Envio WhatsApp (Desligue e religue nas Definições)"
            else -> "Automação & Envio Rápido WhatsApp (Acessibilidade)"
        }
        add(Triple(accLabel, accLive) {
            onExecute { deviceController.openWhatsAppAutoSendSettings() }
        })
        add(Triple("Pasta de Vídeos, Animes & Músicas (SAF)", settings.savedMediaTreeUri.isNotBlank()) {
            onPickMediaFolder()
        })
        add(Triple("Execução Contínua (Ecrã Bloqueado / Bateria)", deviceController.isIgnoringBatteryOptimizations()) {
            onExecute { deviceController.openBatteryOptimizationSettings() }
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Triple("Notificações e Alertas", deviceController.hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                onRequestPermission(Manifest.permission.POST_NOTIFICATIONS)
            })
        }
        add(Triple("Alarmes Exatos (Agenda)", deviceController.canScheduleExactAlarms()) {
            onExecute { deviceController.openExactAlarmSettings() }
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Triple("Bluetooth (Fones, Colunas & TVs)", deviceController.hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
                onRequestPermission(Manifest.permission.BLUETOOTH_CONNECT)
            })
        }
        add(Triple("Localização Aproximada", deviceController.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            onRequestPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        })
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "PAINEL DE PERMISSÕES & AUTOMAÇÕES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Ative de uma vez as autorizações essenciais. Para o WhatsApp enviar mesmo em conversas novas sem tocar em Enviar, ative 'Raphael AI — Envio Rápido WhatsApp' na Acessibilidade (acionado só quando você pede).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onRequestEssentialPermissions,
                modifier = Modifier.fillMaxWidth().testTag("grant_essential_perms_btn")
            ) {
                Text("Conceder Permissões Essenciais (1 Toque)")
            }
        }
        items(permissionRows) { (name, granted, action) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, if (granted) HoloEmerald.copy(alpha = 0.5f) else HoloAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (granted) HoloEmerald else HoloAmber
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (granted) "Autorizada" else "Pendente",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (granted) HoloEmerald else HoloAmber
                        )
                    }
                    if (!granted) {
                        Button(onClick = action) { Text("Configurar") }
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { onExecute { deviceController.openAppPermissionSettings() } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Abrir Definições Completas da Aplicação")
            }
        }
    }
}
