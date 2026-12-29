package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.ai.MissionStep
import com.example.ai.maskApiKey
import com.example.config.AiProviderType
import com.example.config.RaphaelSettings
import com.example.core.PendingSensitiveAction
import com.example.data.ChatMessageEntity
import com.example.system.RaphaelToolbox
import com.example.openjarvis.RoutingDecision
import com.example.ui.components.HologramView
import com.example.ui.components.PulsingSphereView
import com.example.ui.components.SphereState
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voice.HologramPhase
import com.example.voice.VoiceEngineState
import com.example.voice.VoskManagerState

@Composable
fun RaphaelHubScreen(
    settings: RaphaelSettings,
    voiceState: VoiceEngineState,
    messages: List<ChatMessageEntity>,
    missionSteps: List<MissionStep>,
    pendingAction: PendingSensitiveAction?,
    isBusy: Boolean,
    hasMicPermission: Boolean,
    geminiDemoNoticeVisible: Boolean,
    onRequestMicPermission: () -> Unit,
    onTapHologram: () -> Unit,
    onToggleContinuous: (Boolean) -> Unit,
    onSendCommand: (String) -> Unit,
    onVoiceIntentResult: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onAnalyzePhoto: (Uri, String) -> Unit,
    onResolveSensitiveAction: (Boolean) -> Unit,
    onClearVisualChat: () -> Unit,
    onDismissDemoNotice: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppPermissions: () -> Unit,
    onDismissInstallSetup: () -> Unit,
    onOpenChaveScreen: () -> Unit = {},
    voskState: VoskManagerState = VoskManagerState(),
    onOpenOfflineScreen: () -> Unit = {},
    creatorVerified: Boolean = false,
    onRequestCreatorUnlock: () -> Unit = {},
    onAnalyzeDocument: (Uri) -> Unit = {},
    onDownloadImage: (String, String) -> Unit = { _, _ -> },
    onOpenInAppImage: (String, String) -> Unit = { _, _ -> },
    onPauseMicForDialog: () -> Unit = {},
    onResumeMicAfterDialog: () -> Unit = {},
    localFileMatches: List<com.example.system.LocalMediaMatch> = emptyList(),
    onOpenInAppVideo: (String, String) -> Unit = { _, _ -> },
    onOpenInAppAudio: (String, String) -> Unit = { _, _ -> },
    onAnalyzeVideo: (Uri, String) -> Unit = { _, _ -> },
    onOpenDrawer: () -> Unit = {},
    usePulsingSphere: Boolean = true,
    wakeWordEnabled: Boolean = true,
    activeAgentLabel: String = "Orquestrador",
    activeModelLabel: String = "gemini-4-hydrogen",
    batteryPercent: Int = 100,
    isOnline: Boolean = true,
    lastRoutingDecision: RoutingDecision? = null,
    researchResults: List<com.example.ai.ResearchSource> = emptyList(),
    researchReferenceImages: List<String> = emptyList(),
    onOpenInAppWeb: (String, String) -> Unit = { _, _ -> },
    onClearVisualResearch: () -> Unit = {}
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var pendingPhotoQuestion by remember { mutableStateOf("") }
    var pendingVideoQuestion by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzePhoto(uri, pendingPhotoQuestion.ifBlank { inputText.ifBlank { "Analisa esta imagem em detalhe." } })
            pendingPhotoQuestion = ""
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzeVideo(uri, pendingVideoQuestion.ifBlank { inputText.ifBlank { "Analisa o que este vídeo mostra cena a cena." } })
            pendingVideoQuestion = ""
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAnalyzeDocument(uri)
        }
    }

    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraTempUri
        if (success && uri != null) {
            onAnalyzePhoto(uri, pendingPhotoQuestion.ifBlank { inputText.ifBlank { "Reconheça esta peça, carro ou objeto e explique com detalhes." } })
            pendingPhotoQuestion = ""
        }
    }

    // Reliable system speech dialog backup (works on restricted 32-bit ROMs online/offline)
    val voiceIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                onVoiceIntentResult(spoken)
            }
        }
        onResumeMicAfterDialog()
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(AbyssalVoid, DeepSpaceSurface, AbyssalVoid)
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Minimalist HUD Header (fixed truncation on narrow 32-bit phones)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                var liveClock by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
                LaunchedEffect(Unit) {
                    while (true) {
                        liveClock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                        delay(15_000L)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("open_jarvis_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Abrir menu lateral",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RAPHAEL",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$activeAgentLabel • ${if (isOnline) "Online" else "Offline"} • ${batteryPercent}% • $liveClock",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) HoloEmerald else HoloAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeModelLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = {
                            if (!hasMicPermission) {
                                onRequestMicPermission()
                            } else {
                                onToggleContinuous(!settings.continuousListening)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = if (voiceState.isMicrophoneActive) {
                            HoloEmerald.copy(alpha = 0.16f)
                        } else {
                            ElevatedHoloSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (voiceState.isMicrophoneActive) HoloEmerald else HoloPanelBorder
                        ),
                        modifier = Modifier.testTag("continuous_mic_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (voiceState.isMicrophoneActive) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = "Estado do microfone contínuo",
                                tint = if (voiceState.isMicrophoneActive) HoloEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (voiceState.isMicrophoneActive) "MIC ON" else "MIC OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (voiceState.isMicrophoneActive) HoloEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onClearVisualChat,
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Limpar conversa visual",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Compact "Sua chave" bar right at app start (like screenshot: Gemini · ····ykug [Substituir])
            val activeKeyRaw = when (settings.activeProvider) {
                AiProviderType.GEMINI_REST -> settings.geminiApiKey
                AiProviderType.OPENAI -> settings.openAiApiKey
                AiProviderType.XAI_GROK -> settings.xaiApiKey
                AiProviderType.OPENROUTER -> settings.openRouterApiKey
                AiProviderType.GROQ -> settings.groqApiKey
                AiProviderType.MISTRAL -> settings.mistralApiKey
                AiProviderType.HUGGINGFACE -> settings.huggingFaceApiKey
                else -> settings.geminiApiKey
            }
            val activeLabel = if (settings.activeProvider == AiProviderType.POLLINATIONS) {
                if (settings.geminiApiKey.isNotBlank()) "Gemini" else "Pollinations"
            } else {
                settings.activeProvider.displayName
            }
            val hasActiveKey = activeKeyRaw.isNotBlank()
            val voskReady = voskState.installedModelIds.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenChaveScreen,
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedHoloSurface,
                    border = BorderStroke(1.dp, if (hasActiveKey) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else HoloPanelBorder),
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("home_chave_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Chave API",
                                tint = if (hasActiveKey) HoloEmerald else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hasActiveKey) "$activeLabel · ${maskApiKey(activeKeyRaw)}"
                                else "$activeLabel · Grátis",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (hasActiveKey) "Trocar" else "Chave",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Surface(
                    onClick = onOpenOfflineScreen,
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        settings.offlineAiMode -> HoloEmerald.copy(alpha = 0.16f)
                        voskReady -> ElevatedHoloSurface
                        else -> HoloAmber.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            settings.offlineAiMode -> HoloEmerald
                            voskReady -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else -> HoloAmber.copy(alpha = 0.65f)
                        }
                    ),
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("home_offline_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "IA Offline e Voz Própria",
                            tint = when {
                                settings.offlineAiMode || voskReady -> HoloEmerald
                                else -> HoloAmber
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = when {
                                voskState.downloadingModelId != null -> "Vosk ${(voskState.progress * 100).toInt()}%"
                                settings.offlineAiMode -> "Offline ON"
                                voskReady -> "3 Motores"
                                else -> "Offline"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                settings.offlineAiMode || voskReady -> HoloEmerald
                                else -> HoloAmber
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onRequestCreatorUnlock,
                    shape = RoundedCornerShape(14.dp),
                    color = if (creatorVerified) HoloEmerald.copy(alpha = 0.16f) else ElevatedHoloSurface,
                    border = BorderStroke(1.dp, if (creatorVerified) HoloEmerald else HoloAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("home_creator_pill")
                ) {
                    Text(
                        text = if (creatorVerified) "Mestre" else "Código",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (creatorVerified) HoloEmerald else HoloAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                    )
                }
            }

            // Dismissible In-App Installation & Phone Activation Setup Card
            AnimatedVisibility(visible = !settings.hideInstallSetupBanner) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("install_setup_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ATIVAÇÃO NO TELEMÓVEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Ative as permissões abaixo para voz contínua (diga \"Rapha\" ou \"Raphael\"), notificações e execução com ecrã bloqueado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!hasMicPermission) {
                                OutlinedButton(
                                    onClick = onRequestMicPermission,
                                    modifier = Modifier.weight(1f).testTag("setup_mic_button")
                                ) {
                                    Text("Microfone", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenBatterySettings,
                                modifier = Modifier.weight(1f).testTag("setup_battery_button")
                            ) {
                                Text("Bateria", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenAppPermissions,
                                modifier = Modifier.weight(1f).testTag("setup_perms_button")
                            ) {
                                Text("Permissões", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Button(
                            onClick = onDismissInstallSetup,
                            modifier = Modifier.fillMaxWidth().testTag("dismiss_install_setup_button")
                        ) {
                            Text("Ocultar esta configuração")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = geminiDemoNoticeVisible) {
                Surface(
                    color = HoloAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, HoloAmber.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.gemini_firebase_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HoloAmber,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissDemoNotice) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fechar aviso",
                                tint = HoloAmber
                            )
                        }
                    }
                }
            }

            // Central Holographic Core (adaptive compact size for 32-bit screens)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                val coreHeight = when {
                    maxWidth > 520.dp -> 200.dp
                    maxWidth > 380.dp -> 168.dp
                    else -> 146.dp
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(coreHeight)
                            .clickable(onClick = onTapHologram)
                            .testTag("hologram_core"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (usePulsingSphere) {
                            val sphereState = when {
                                isBusy -> SphereState.THINKING
                                voiceState.phase == HologramPhase.LISTENING -> SphereState.LISTENING
                                voiceState.phase == HologramPhase.SPEAKING -> SphereState.SPEAKING
                                voiceState.phase == HologramPhase.PROCESSING -> SphereState.THINKING
                                else -> SphereState.IDLE
                            }
                            PulsingSphereView(
                                state = sphereState,
                                audioLevel = voiceState.audioLevel,
                                wakeWordActive = wakeWordEnabled,
                                size = coreHeight
                            )
                        } else {
                            HologramView(
                                phase = if (isBusy) HologramPhase.PROCESSING else voiceState.phase,
                                audioLevel = voiceState.audioLevel,
                                modifier = Modifier.fillMaxSize(),
                                onTapCore = onTapHologram
                            )
                        }
                    }

                    val phaseLabel = when {
                        isBusy -> "A PROCESSAR"
                        voiceState.phase == HologramPhase.LISTENING && voiceState.usingVoskOffline -> "A ESCUTAR • VOSK OFFLINE"
                        voiceState.phase == HologramPhase.LISTENING -> "A ESCUTAR"
                        voiceState.phase == HologramPhase.SPEAKING -> "A FALAR"
                        voiceState.phase == HologramPhase.SUSPENDED -> "SUSPENSO"
                        settings.offlineAiMode -> "MODO 100% OFFLINE"
                        else -> "EM ESPERA"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when {
                                isBusy -> Icons.Default.GraphicEq
                                voiceState.phase == HologramPhase.LISTENING -> Icons.Default.RadioButtonChecked
                                voiceState.phase == HologramPhase.SPEAKING -> Icons.Default.GraphicEq
                                else -> Icons.Default.Mic
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = voiceState.partialTranscript.ifBlank { voiceState.statusExplanation },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }

            // Active Multi-Step Mission Progress
            AnimatedVisibility(visible = missionSteps.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "EXECUÇÃO AUTÓNOMA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        missionSteps.forEach { step ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                if (step.completed) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Etapa concluída",
                                        tint = HoloEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${step.number}. ${step.agent.title}: ${step.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (localFileMatches.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(localFileMatches.take(6), key = { it.uriString }) { match ->
                        Surface(
                            onClick = {
                                when {
                                    match.isVideo -> onOpenInAppVideo(match.uriString, match.name)
                                    match.isAudio -> onOpenInAppAudio(match.uriString, match.name)
                                    else -> onOpenInAppImage(match.uriString, match.name)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = HoloEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, HoloEmerald.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = (if (match.isVideo) "▶ " else if (match.isAudio) "♪ " else "🖼 ") + match.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = HoloEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Smart Visual Research Strip: shows related images, titles & clickable links right on the main screen
            val validSources = remember(researchResults) {
                researchResults.filter { it.url.startsWith("https://", ignoreCase = true) }.take(2)
            }
            val displayImages = remember(researchReferenceImages, validSources) {
                val fromSources = validSources.mapNotNull { it.imageUrl?.takeIf { u -> u.startsWith("https://", ignoreCase = true) } }
                (fromSources + researchReferenceImages.filter { it.startsWith("https://", ignoreCase = true) }).distinct()
            }
            if (validSources.isNotEmpty() || displayImages.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("smart_research_strip")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Imagens & Fontes Relacionadas",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = HoloCyan
                        )
                        TextButton(onClick = onClearVisualResearch) {
                            Text("Fechar", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (validSources.isNotEmpty()) {
                            validSources.forEachIndexed { idx, src ->
                                val imgUrl = src.imageUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
                                    ?: displayImages.getOrNull(idx)
                                    ?: displayImages.firstOrNull()
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = DeepSpaceSurface,
                                    border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.45f)),
                                    modifier = Modifier.width(236.dp)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        if (!imgUrl.isNullOrBlank()) {
                                            SubcomposeAsyncImage(
                                                model = imgUrl,
                                                contentDescription = src.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(92.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onOpenInAppImage(imgUrl, src.title) }
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        Text(
                                            text = src.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = src.snippet.ifBlank { "Toque para ver detalhes e abrir o link." },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = { onOpenInAppWeb(src.url, src.title) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Abrir link", style = MaterialTheme.typography.labelSmall)
                                            }
                                            if (!imgUrl.isNullOrBlank()) {
                                                OutlinedButton(
                                                    onClick = { onDownloadImage(imgUrl, src.title) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Salvar", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            displayImages.take(3).forEachIndexed { idx, imgUrl ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = DeepSpaceSurface,
                                    border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.4f)),
                                    modifier = Modifier.width(168.dp)
                                ) {
                                    Column(modifier = Modifier.padding(6.dp)) {
                                        SubcomposeAsyncImage(
                                            model = imgUrl,
                                            contentDescription = "Imagem relacionada ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onOpenInAppImage(imgUrl, "Imagem ${idx + 1}") }
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = { onDownloadImage(imgUrl, "Pesquisa_${idx + 1}") },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Salvar imagem", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Chat Stream (clipToBounds prevents bubbles from overlapping status label!)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .testTag("chat_message_list"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    HoloChatBubble(
                        message = msg,
                        onSpeak = { onSpeakText(msg.content) },
                        onShare = { RaphaelToolbox.shareText(context, "RAPHAEL AI • ${msg.agentTag}", msg.content) },
                        onExportPdf = { onExportPdf(msg.agentTag.ifBlank { "Resposta Raphael" }, msg.content) },
                        onDownloadImage = onDownloadImage,
                        onOpenInAppImage = onOpenInAppImage
                    )
                }
            }

            // ChatGPT-style 2-row multi-line composer: spacious writing area + clean tool bar below
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (voiceState.lastErrorLabel.isNotBlank()) {
                        Surface(
                            color = HoloAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, HoloAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Mic (${voiceState.activeEngineName}): ${voiceState.lastErrorLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HoloAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (lastRoutingDecision != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElevatedHoloSurface,
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = "${lastRoutingDecision.routeLabel} • Dif.: ${String.format(Locale.ROOT, "%.2f", lastRoutingDecision.difficultyScore)} • ${lastRoutingDecision.selectedModel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (lastRoutingDecision.useLocal) HoloEmerald else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    // Row 1: Full-width comfortable multi-line text composer + Send button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = "Mensagem para o Raphael...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            singleLine = false,
                            minLines = 2,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(18.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("command_text_input")
                        )

                        Surface(
                            onClick = {
                                if (inputText.isNotBlank() && !isBusy) {
                                    onSendCommand(inputText)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !isBusy,
                            shape = CircleShape,
                            color = if (inputText.isNotBlank() && !isBusy) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_command_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Enviar instrução",
                                    tint = if (inputText.isNotBlank() && !isBusy) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    // Row 2: Action icons neatly spaced with >= 48dp touch targets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                onClick = onTapHologram,
                                shape = RoundedCornerShape(14.dp),
                                color = when (voiceState.phase) {
                                    HologramPhase.LISTENING -> HoloEmerald.copy(alpha = 0.2f)
                                    HologramPhase.SPEAKING -> HoloCrimson.copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when (voiceState.phase) {
                                        HologramPhase.LISTENING -> HoloEmerald
                                        HologramPhase.SPEAKING -> HoloCrimson
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("voice_action_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = when (voiceState.phase) {
                                            HologramPhase.SPEAKING -> Icons.Default.VolumeOff
                                            HologramPhase.LISTENING -> Icons.Default.StopCircle
                                            else -> Icons.Default.Mic
                                        },
                                        contentDescription = when (voiceState.phase) {
                                            HologramPhase.SPEAKING -> "Interromper fala"
                                            HologramPhase.LISTENING -> "Parar escuta"
                                            else -> "Acordar e falar com Raphael"
                                        },
                                        tint = when (voiceState.phase) {
                                            HologramPhase.LISTENING -> HoloEmerald
                                            HologramPhase.SPEAKING -> HoloCrimson
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = when (voiceState.phase) {
                                            HologramPhase.SPEAKING -> "Calar"
                                            HologramPhase.LISTENING -> "A ouvir"
                                            else -> "Falar"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (settings.offlineAiMode || voskState.installedModelIds.isNotEmpty()) {
                                        onTapHologram()
                                    } else {
                                        onPauseMicForDialog()
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.languageTag)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale com o Raphael (ex.: abrir WhatsApp, pesquisar no Google)...")
                                        }
                                        runCatching { voiceIntentLauncher.launch(intent) }
                                            .onFailure {
                                                onResumeMicAfterDialog()
                                                onOpenOfflineScreen()
                                            }
                                    }
                                },
                                modifier = Modifier.testTag("voice_intent_backup_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = if (voskState.installedModelIds.isNotEmpty()) "Falar offline com Vosk" else "Ditado de voz alternativo",
                                    tint = if (voskState.installedModelIds.isNotEmpty()) HoloEmerald else HoloAmber
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val file = File(dir, "raphael_cam_${System.currentTimeMillis()}.jpg")
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        cameraTempUri = uri
                                        pendingPhotoQuestion = inputText
                                        cameraCaptureLauncher.launch(uri)
                                    }
                                },
                                modifier = Modifier.testTag("camera_vision_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Abrir câmera para reconhecer peça ou objeto",
                                    tint = HoloEmerald
                                )
                            }

                            IconButton(
                                onClick = {
                                    pendingPhotoQuestion = inputText
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("analyze_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ImageSearch,
                                    contentDescription = "Selecionar imagem para análise",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            IconButton(
                                onClick = {
                                    pendingVideoQuestion = inputText
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                modifier = Modifier.testTag("analyze_video_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VideoLibrary,
                                    contentDescription = "Selecionar vídeo para análise",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }

                            IconButton(
                                onClick = {
                                    documentPicker.launch(arrayOf("*/*"))
                                },
                                modifier = Modifier.testTag("analyze_document_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = "Analisar ficheiro",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingAction != null) {
        AlertDialog(
            onDismissRequest = { onResolveSensitiveAction(false) },
            containerColor = ElevatedHoloSurface,
            title = {
                Text(
                    text = pendingAction.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Text(
                    text = pendingAction.description,
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = { onResolveSensitiveAction(true) },
                    modifier = Modifier.testTag("confirm_sensitive_action_button")
                ) {
                    Text("Autorizar")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { onResolveSensitiveAction(false) },
                    modifier = Modifier.testTag("cancel_sensitive_action_button")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun HoloChatBubble(
    message: ChatMessageEntity,
    onSpeak: () -> Unit,
    onShare: () -> Unit,
    onExportPdf: () -> Unit,
    onDownloadImage: (String, String) -> Unit = { _, _ -> },
    onOpenInAppImage: (String, String) -> Unit = { _, _ -> }
) {
    val clipboard = LocalClipboardManager.current
    val isUser = message.role == "USER"
    // Clean ChatGPT-style neutral graphite user bubble & spacious assistant surface
    val bubbleColor = if (isUser) {
        Color(0xFF262A33)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val borderColor = if (isUser) {
        Color(0xFF394150)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            border = BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 18.dp
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 1f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "VOCÊ" else "RAPHAEL • ${message.agentTag}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) Color(0xFFB4BDCB) else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = message.providerTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val multiImages = remember(message.imageUrlsCsv) {
                    message.imageUrlsCsv.split("||").map { it.trim() }.filter { it.startsWith("https://") }.distinct().take(4)
                }
                if (multiImages.size >= 2) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        multiImages.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEachIndexed { idx, imgUrl ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(110.dp)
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
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            IconButton(
                                                onClick = { onOpenInAppImage(imgUrl, "Referência ${idx + 1}") },
                                                modifier = Modifier.background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                                            ) {
                                                Icon(Icons.Default.ImageSearch, "Ampliar", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                            }
                                            IconButton(
                                                onClick = { onDownloadImage(imgUrl, "Raphael_Ref_${idx + 1}") },
                                                modifier = Modifier.background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                                            ) {
                                                Icon(Icons.Default.Download, "Baixar", tint = HoloEmerald, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else if (!message.imageUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SubcomposeAsyncImage(
                            model = message.imageUrl,
                            contentDescription = "Imagem gerada dentro da aplicação",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 250.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            loading = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .background(DeepSpaceSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            },
                            error = {
                                Text(
                                    text = "Não foi possível carregar a pré-visualização da imagem.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HoloAmber
                                )
                            }
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { onOpenInAppImage(message.imageUrl, "Imagem") },
                                modifier = Modifier.background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                            ) {
                                Icon(Icons.Default.ImageSearch, "Ampliar", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onDownloadImage(message.imageUrl, "Raphael_Img") },
                                modifier = Modifier.background(AbyssalVoid.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                            ) {
                                Icon(Icons.Default.Download, "Baixar imagem", tint = HoloEmerald, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (!isUser) {
                        IconButton(onClick = onSpeak) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Ouvir resposta",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(message.content)) },
                        modifier = Modifier.testTag(if (isUser) "copy_user_msg_btn" else "copy_assistant_msg_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = if (isUser) "Copiar mensagem enviada" else "Copiar resposta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (!isUser) {
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Partilhar resposta",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (message.content.length >= 80) {
                            IconButton(onClick = onExportPdf) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Exportar resposta como PDF",
                                    tint = HoloAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
