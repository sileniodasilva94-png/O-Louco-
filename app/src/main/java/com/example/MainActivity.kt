package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.openjarvis.OpenJarvisRouter
import com.example.openjarvis.OpenJarvisViewModel
import com.example.ui.RaphaelViewModel
import com.example.ui.screens.AiHubScreen
import com.example.ui.screens.ChaveScreen
import com.example.ui.screens.HojeScreen
import com.example.ui.screens.MechanicalWorkshopScreen
import com.example.ui.screens.OfflineModeScreen
import com.example.ui.screens.OpenJarvisAgentsScreen
import com.example.ui.screens.OpenJarvisBriefingScreen
import com.example.ui.screens.OpenJarvisDashboardScreen
import com.example.ui.screens.OpenJarvisDataSourcesScreen
import com.example.ui.screens.OpenJarvisDrawerContent
import com.example.ui.screens.OpenJarvisSettingsScreen
import com.example.ui.screens.OpenJarvisSkillsMemoryScreen
import com.example.ui.screens.OpenJarvisTerminalScreen
import com.example.ui.screens.RaphaelHubScreen
import com.example.ui.screens.SistemaScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.WhatsAppChannelsScreen
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.RaphaelTheme
import com.example.voice.RaphaelVoiceService
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

sealed class RaphaelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Raphael : RaphaelDestination("raphael", "Raphael", Icons.Default.GraphicEq)
    data object Agents : RaphaelDestination("oj_agents", "Agentes", Icons.Default.SmartToy)
    data object Mechanic : RaphaelDestination("oj_mechanic", "Oficina", Icons.Default.DirectionsCar)
    data object Dashboard : RaphaelDestination("oj_dashboard", "Dashboard", Icons.Default.Analytics)
    data object OpenJarvis : RaphaelDestination("oj_settings", "Jarvis", Icons.Default.Tune)
    data object Hoje : RaphaelDestination("hoje", "Hoje", Icons.Default.EventNote)
    data object AiHub : RaphaelDestination("ias", "IAs", Icons.Default.Hub)
    data object Studio : RaphaelDestination("studio", "Criação", Icons.Default.AutoAwesome)
    data object Sistema : RaphaelDestination("sistema", "Sistema", Icons.Default.Tune)
    data object Chave : RaphaelDestination("chave", "Chave", Icons.Default.Key)
    data object Offline : RaphaelDestination("offline", "Offline", Icons.Default.GraphicEq)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: RaphaelViewModel = viewModel()
            val ojViewModel: OpenJarvisViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            RaphaelTheme(palette = settings.hologramPalette) {
                RaphaelAppShell(viewModel = viewModel, ojViewModel = ojViewModel)
            }
        }
    }
}

@Composable
private fun RaphaelAppShell(viewModel: RaphaelViewModel, ojViewModel: OpenJarvisViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val ojConfig by ojViewModel.config.collectAsStateWithLifecycle()
    val ojSkills by ojViewModel.skills.collectAsStateWithLifecycle()
    val ojDataSources by ojViewModel.dataSources.collectAsStateWithLifecycle()
    val ojTelemetry by ojViewModel.telemetry.collectAsStateWithLifecycle()
    val ojLearningEvents by ojViewModel.learningEvents.collectAsStateWithLifecycle()
    val ojLearningProposal by ojViewModel.learningProposal.collectAsStateWithLifecycle()
    val ojHasRollback by ojViewModel.hasRollbackSnapshot.collectAsStateWithLifecycle()
    val ojProjects by ojViewModel.projects.collectAsStateWithLifecycle()
    val ojActiveProjId by ojViewModel.activeProjectId.collectAsStateWithLifecycle()
    val ojTasks by ojViewModel.tasks.collectAsStateWithLifecycle()
    val ojAudit by ojViewModel.auditLog.collectAsStateWithLifecycle()
    val ojThreads by ojViewModel.threads.collectAsStateWithLifecycle()
    val ojVoices by ojViewModel.voices.collectAsStateWithLifecycle()
    val ojTemplates by ojViewModel.waTemplates.collectAsStateWithLifecycle()
    val ojDiagnostics by ojViewModel.diagnostics.collectAsStateWithLifecycle()
    val ojBenchmarks by ojViewModel.benchmarks.collectAsStateWithLifecycle()
    val ojWeather by ojViewModel.weatherSummary.collectAsStateWithLifecycle()
    val ojBattery by ojViewModel.batteryPercent.collectAsStateWithLifecycle()
    val ojThermal by ojViewModel.thermalStatus.collectAsStateWithLifecycle()
    val ojBanner by ojViewModel.bannerMessage.collectAsStateWithLifecycle()
    val ojReactSteps by ojViewModel.reactSteps.collectAsStateWithLifecycle()
    val isOnlineNow = remember(ojTelemetry.size) { OpenJarvisRouter.isOnline(context) }
    var showGuideDialog by remember { mutableStateOf(false) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voskState by viewModel.voskState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val agendaEvents by viewModel.agendaEvents.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val creations by viewModel.creations.collectAsStateWithLifecycle()
    val notifications by viewModel.capturedNotifications.collectAsStateWithLifecycle()
    val missionSteps by viewModel.missionSteps.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingSensitiveAction.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val researchResults by viewModel.researchResults.collectAsStateWithLifecycle()
    val researchSummary by viewModel.researchSummary.collectAsStateWithLifecycle()
    val researchReferenceImage by viewModel.researchReferenceImage.collectAsStateWithLifecycle()
    val researchReferenceImages by viewModel.researchReferenceImages.collectAsStateWithLifecycle()
    val researchConsensusLabel by viewModel.researchConsensusLabel.collectAsStateWithLifecycle()
    val guineaBissauMapUrl by viewModel.guineaBissauMapUrl.collectAsStateWithLifecycle()
    val geoThemeMapUrls by viewModel.geoThemeMapUrls.collectAsStateWithLifecycle()
    val localFileMatches by viewModel.localFileMatches.collectAsStateWithLifecycle()
    val pendingOpenMedia by viewModel.pendingOpenMediaEvent.collectAsStateWithLifecycle()
    val creatorSecurityState by viewModel.creatorSecurityState.collectAsStateWithLifecycle()
    val mapResults by viewModel.mapResults.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()
    val isTestingKeyless by viewModel.isTestingKeyless.collectAsStateWithLifecycle()
    val keylessStatus by viewModel.keylessStatus.collectAsStateWithLifecycle()
    val isDiagnosingKeys by viewModel.isDiagnosingKeys.collectAsStateWithLifecycle()
    val keyDiagnostics by viewModel.keyDiagnostics.collectAsStateWithLifecycle()
    val liveModels by viewModel.liveModels.collectAsStateWithLifecycle()
    val isLoadingModels by viewModel.isLoadingModels.collectAsStateWithLifecycle()
    val geminiDemoNoticeVisible by viewModel.geminiDemoNoticeVisible.collectAsStateWithLifecycle()

    var activeViewer by remember { mutableStateOf<com.example.ui.components.InAppViewerPayload?>(null) }
    var showCreatorUnlockDialog by remember { mutableStateOf(false) }

    val hasMicPermission = ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && settings.continuousListening) {
            RaphaelVoiceService.startContinuous(context)
        }
        viewModel.refreshDeviceState()
    }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true && settings.continuousListening) {
            RaphaelVoiceService.startContinuous(context)
        }
        viewModel.refreshDeviceState()
    }

    val mediaFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.saveMediaTreeUri(treeUri)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = ojViewModel.exportBackupJson(memories.map { it.title to it.content })
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                ojViewModel.postBanner("Backup exportado com segurança (chaves protegidas excluídas).")
            }.onFailure { ojViewModel.postBanner("Falha ao exportar backup.") }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                ojViewModel.importBackupJson(text) { title, content ->
                    if (title.isNotBlank() && content.isNotBlank()) {
                        viewModel.addOrUpdateMemory("FATO", title, content, 3)
                    }
                }
            }.onFailure { ojViewModel.postBanner("Falha ao ler arquivo de backup.") }
        }
    }

    val requestEssentialPermissions: () -> Unit = {
        val toRequest = buildList {
            listOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_CONTACTS
            ).forEach { perm ->
                if (ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED) {
                    add(perm)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (toRequest.isNotEmpty()) {
            startupPermissionsLauncher.launch(toRequest.toTypedArray())
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, hasMicPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.ensureContinuousMicActive(hasMicPermission)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val toRequest = buildList {
            listOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_CONTACTS
            ).forEach { perm ->
                if (ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED) {
                    add(perm)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (toRequest.isNotEmpty()) {
            startupPermissionsLauncher.launch(toRequest.toTypedArray())
        } else if (settings.continuousListening) {
            RaphaelVoiceService.startContinuous(context)
        }
    }

    LaunchedEffect(statusToast) {
        val msg = statusToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusToast()
        }
    }

    LaunchedEffect(ojBanner) {
        val msg = ojBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            ojViewModel.clearBanner()
        }
    }

    var pendingTelemetry by remember { mutableStateOf<Triple<String, Long, Boolean>?>(null) }
    val latestRaphaelMsg = chatMessages.lastOrNull { it.role == "RAPHAEL" }
    var lastObservedRaphaelId by remember { mutableStateOf(latestRaphaelMsg?.id ?: -1L) }
    LaunchedEffect(latestRaphaelMsg?.id) {
        val pending = pendingTelemetry
        val reply = latestRaphaelMsg
        if (pending != null && reply != null && reply.id != lastObservedRaphaelId) {
            val elapsed = (System.currentTimeMillis() - pending.second).coerceAtLeast(15L)
            ojViewModel.recordRequestTelemetry(pending.first, reply.content, elapsed, pending.third)
            pendingTelemetry = null
        }
        lastObservedRaphaelId = reply?.id ?: lastObservedRaphaelId
    }

    LaunchedEffect(pendingOpenMedia) {
        val match = pendingOpenMedia ?: return@LaunchedEffect
        activeViewer = when {
            match.isVideo -> com.example.ui.components.InAppViewerPayload.Video(match.uriString, match.name)
            match.isAudio -> com.example.ui.components.InAppViewerPayload.Audio(match.uriString, match.name)
            else -> com.example.ui.components.InAppViewerPayload.Image(match.uriString, match.name)
        }
        viewModel.consumePendingOpenMediaEvent()
    }

    val destinations = listOf(
        RaphaelDestination.Raphael,
        RaphaelDestination.Agents,
        RaphaelDestination.Mechanic,
        RaphaelDestination.Dashboard,
        RaphaelDestination.OpenJarvis
    )

    val dispatchWithOpenJarvis: (String, Boolean) -> Unit = { prompt, speak ->
        val memSummary = memories.take(12).map { "${it.title}: ${it.content.take(120)}" }
        val recentHist = chatMessages.takeLast(8).map { it.role to it.content }
        viewModel.setBusy(true)
        viewModel.fetchVisualResearchForChat(prompt)
        ojViewModel.askWithOpenJarvis(
            prompt = prompt,
            memoriesSummary = memSummary,
            recentHistory = recentHist,
            onUserMessage = { userText ->
                viewModel.appendChatMessage("USER", userText, "UTILIZADOR", "CHAT/VOZ")
            },
            onReply = { replyText, agentTag, engineTag ->
                viewModel.appendChatMessage("RAPHAEL", replyText, agentTag, engineTag)
                viewModel.setBusy(false)
                if (speak && settings.voiceOutputEnabled) {
                    if (ojConfig.elevenLabsConnected && ojConfig.elevenLabsVoiceId.isNotBlank()) {
                        ojViewModel.speakWithElevenLabs(replyText)
                    } else {
                        viewModel.speakText(replyText)
                    }
                }
            }
        )
    }
    val latestDispatch by androidx.compose.runtime.rememberUpdatedState(dispatchWithOpenJarvis)

    DisposableEffect(Unit) {
        viewModel.onExternalAiCommand = { prompt, speak -> latestDispatch(prompt, speak) }
        onDispose { viewModel.onExternalAiCommand = null }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateTo: (RaphaelDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (creatorSecurityState.isCopyBlocked) {
        com.example.ui.components.CopyBlockedFullScreenOverlay(
            instanceId = creatorSecurityState.instanceId,
            onVerifyCreatorCode = viewModel::verifyCreatorCodeInput,
            onUnlockCopy = { viewModel.setLocalCopyBlocked(false) }
        )
        return
    }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val navigateRoute: (String) -> Unit = { route ->
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            OpenJarvisDrawerContent(
                currentRoute = currentDestination?.route ?: "raphael",
                activeAgent = ojConfig.activeAgent,
                activeModelId = ojConfig.activeModelId,
                threads = ojThreads,
                onNewChat = {
                    scope.launch { drawerState.close() }
                    viewModel.clearVisualChatOnly()
                    ojViewModel.startNewConversationThread()
                    navigateRoute(RaphaelDestination.Raphael.route)
                },
                onNavigate = navigateRoute,
                onOpenGuide = {
                    scope.launch { drawerState.close() }
                    showGuideDialog = true
                }
            )
        }
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            containerColor = AbyssalVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = DeepSpaceSurface,
                        tonalElevation = 0.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = DeepSpaceSurface) {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = RaphaelDestination.Raphael.route
                    ) {
                        composable(RaphaelDestination.Raphael.route) {
                            RaphaelHubScreen(
                                settings = settings,
                                voiceState = voiceState,
                                messages = chatMessages,
                                missionSteps = missionSteps,
                                pendingAction = pendingAction,
                                isBusy = isBusy,
                                hasMicPermission = hasMicPermission,
                                geminiDemoNoticeVisible = geminiDemoNoticeVisible,
                                onRequestMicPermission = {
                                    singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onTapHologram = {
                                    viewModel.onHologramTapped(hasMicPermission) {
                                        singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onToggleContinuous = { enabled ->
                                    viewModel.toggleContinuousListening(enabled, hasMicPermission)
                                },
                                onSendCommand = { text ->
                                    if (viewModel.isLocalDeviceCommand(text)) {
                                        val started = System.currentTimeMillis()
                                        val decision = ojViewModel.analyzePromptBeforeSend(text)
                                        pendingTelemetry = Triple(text, started, decision.useLocal)
                                        viewModel.sendCommand(text)
                                    } else {
                                        dispatchWithOpenJarvis(text, settings.autoSpeakResponses)
                                    }
                                },
                                onVoiceIntentResult = viewModel::handleVoiceIntentResult,
                                onSpeakText = { txt ->
                                    if (ojConfig.elevenLabsConnected && ojConfig.elevenLabsVoiceId.isNotBlank()) {
                                        ojViewModel.speakWithElevenLabs(txt)
                                    } else {
                                        viewModel.speakText(txt)
                                    }
                                },
                                onExportPdf = viewModel::exportPdf,
                                onAnalyzePhoto = { uri, q -> viewModel.analyzeSelectedImage(uri, q) },
                                onAnalyzeVideo = { uri, q -> viewModel.analyzeSelectedVideo(uri, q) },
                                onResolveSensitiveAction = { approved ->
                                    viewModel.resolveSensitiveAction(approved)
                                },
                                onClearVisualChat = { viewModel.clearVisualChatOnly() },
                                onDismissDemoNotice = { viewModel.dismissDemoNotice() },
                                onOpenBatterySettings = {
                                    viewModel.executeDeviceAction { viewModel.deviceController.openBatteryOptimizationSettings() }
                                },
                                onOpenAppPermissions = {
                                    viewModel.executeDeviceAction { viewModel.deviceController.openAppPermissionSettings() }
                                },
                                onDismissInstallSetup = { viewModel.updateHideInstallSetupBanner(true) },
                                onOpenChaveScreen = { navController.navigate(RaphaelDestination.Chave.route) },
                                voskState = voskState,
                                onOpenOfflineScreen = { navController.navigate(RaphaelDestination.Offline.route) },
                                creatorVerified = creatorSecurityState.creatorVerified,
                                onRequestCreatorUnlock = { showCreatorUnlockDialog = true },
                                onAnalyzeDocument = viewModel::analyzePickedDocument,
                                onDownloadImage = viewModel::downloadImageToGallery,
                                onOpenInAppImage = { url, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.Image(url, title)
                                },
                                onPauseMicForDialog = { viewModel.pauseMicForSystemDialog() },
                                onResumeMicAfterDialog = { viewModel.resumeMicAfterSystemDialog(hasMicPermission) },
                                localFileMatches = localFileMatches,
                                onOpenInAppVideo = { uri, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.Video(uri, title)
                                },
                                onOpenInAppAudio = { uri, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.Audio(uri, title)
                                },
                                onOpenDrawer = openDrawer,
                                usePulsingSphere = ojConfig.usePulsingSphere,
                                wakeWordEnabled = ojConfig.wakeWordEnabled,
                                activeAgentLabel = ojConfig.activeAgent.shortTitle,
                                activeModelLabel = ojConfig.activeModelId,
                                batteryPercent = ojBattery,
                                isOnline = isOnlineNow,
                                lastRoutingDecision = ojConfig.lastRoutingDecision,
                                researchResults = researchResults,
                                researchReferenceImages = researchReferenceImages,
                                onOpenInAppWeb = { url, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.WebPage(url, title)
                                },
                                onClearVisualResearch = viewModel::clearVisualResearch
                            )
                        }

                        composable(RaphaelDestination.Hoje.route) {
                            HojeScreen(
                                events = agendaEvents,
                                tasks = tasks,
                                onCreateEvent = viewModel::createAgendaEvent,
                                onToggleEvent = viewModel::toggleAgendaEvent,
                                onDeleteEvent = viewModel::deleteAgendaEvent,
                                onCreateTask = viewModel::createTask,
                                onToggleTask = viewModel::toggleTask,
                                onDeleteTask = viewModel::deleteTask
                            )
                        }

                        composable(RaphaelDestination.AiHub.route) {
                            AiHubScreen(
                                settings = settings,
                                isTestingConnection = isTestingKeyless,
                                lastConnectionStatus = keylessStatus,
                                onSelectProvider = viewModel::updateProvider,
                                onOpenChaveScreen = { navController.navigate(RaphaelDestination.Chave.route) },
                                onSelectAreaModel = viewModel::selectKeylessAreaModel,
                                onSelectVoiceEngine = viewModel::selectKeylessVoiceEngine,
                                onSaveOptionalIntegrations = viewModel::saveOptionalIntegrations,
                                onTestKeylessConnection = viewModel::testKeylessNetwork,
                                onTestVoice = {
                                    viewModel.speakText("Sistemas online, ${settings.userTitle}. Todos os motores do Raphael estão prontos.")
                                },
                                onOpenAndroidTtsSettings = viewModel::openAndroidTtsSettings,
                                onSaveVoiceRssKey = viewModel::saveVoiceRssApiKey
                            )
                        }

                        composable(RaphaelDestination.Chave.route) {
                            ChaveScreen(
                                settings = settings,
                                isTesting = isTestingKeyless,
                                testStatus = keylessStatus,
                                isDiagnosing = isDiagnosingKeys,
                                keyDiagnostics = keyDiagnostics,
                                liveModels = liveModels,
                                isLoadingModels = isLoadingModels,
                                onBack = { navController.popBackStack() },
                                onSelectProvider = viewModel::updateProvider,
                                onSaveProviderKey = { type, key ->
                                    viewModel.saveKeyAndSelectProvider(type, key, selectIfNotBlank = true)
                                },
                                onSaveProviderModel = viewModel::saveProviderModel,
                                onRefreshLiveModels = viewModel::refreshLiveModels,
                                onSaveWebSearchKey = viewModel::saveWebSearchKey,
                                onTestActiveProvider = viewModel::testActiveProvider,
                                onDiagnoseAllKeys = viewModel::runKeyDiagnostics,
                                onOpenAiCatalog = { navigateTo(RaphaelDestination.AiHub) },
                                canEditSpecializedKeys = creatorSecurityState.creatorVerified,
                                onSaveSpecializedAgentKey = viewModel::saveSpecializedAgentKey,
                                onRequestCreatorUnlock = { showCreatorUnlockDialog = true }
                            )
                        }

                        composable(RaphaelDestination.Offline.route) {
                            OfflineModeScreen(
                                settings = settings,
                                voskState = voskState,
                                onBack = { navController.popBackStack() },
                                onToggleOfflineMode = viewModel::toggleOfflineAiMode,
                                onDownloadModel = viewModel::downloadVoskModel,
                                onCancelDownload = viewModel::cancelVoskDownload,
                                onDeleteModel = viewModel::deleteVoskModel,
                                onSelectModel = viewModel::selectVoskModelId,
                                onTestOfflineVoiceCapture = {
                                    viewModel.onHologramTapped(hasMicPermission) {
                                        singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    navController.popBackStack()
                                },
                                onTestOfflineSpeechOutput = {
                                    viewModel.speakText("Sistemas offline prontos, ${settings.userTitle}. Voz local operacional sem internet.")
                                },
                                onOpenOllamaSettings = { navigateTo(RaphaelDestination.AiHub) }
                            )
                        }

                        composable(RaphaelDestination.Studio.route) {
                            StudioScreen(
                                creations = creations,
                                researchResults = researchResults,
                                researchSummary = researchSummary,
                                researchReferenceImage = researchReferenceImage,
                                researchReferenceImages = researchReferenceImages,
                                researchConsensusLabel = researchConsensusLabel,
                                guineaBissauMapUrl = guineaBissauMapUrl,
                                settings = settings,
                                canEditSpecializedKeys = creatorSecurityState.creatorVerified,
                                mapResults = mapResults,
                                isBusy = isBusy,
                                onRunAgentPrompt = { prompt, agent ->
                                    viewModel.sendCommand(prompt, forcedAgent = agent)
                                },
                                onAnalyzePhoto = viewModel::analyzeSelectedImage,
                                onDeleteCreation = viewModel::deleteCreation,
                                onRunWebResearch = viewModel::runWebResearch,
                                onRunWorldNews = viewModel::runWorldNews,
                                onLoadGuineaBissauMap = viewModel::loadGuineaBissauMap,
                                onDownloadGuineaBissauMap = viewModel::downloadGuineaBissauMap,
                                onDownloadImage = viewModel::downloadImageToGallery,
                                onOpenInAppWeb = { url, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.WebPage(url, title)
                                },
                                onOpenInAppImage = { url, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.Image(url, title)
                                },
                                onSaveSpecializedAgentKey = viewModel::saveSpecializedAgentKey,
                                onRequestCreatorUnlock = { showCreatorUnlockDialog = true },
                                onSearchMapPlaces = viewModel::searchMapPlaces,
                                onOpenMapCoordinates = viewModel::openMapCoordinates,
                                onNavigateToDestination = viewModel::navigateToDestination,
                                onExportPdf = viewModel::exportPdf,
                                onToggleFlashlight = { viewModel.executeDeviceAction { viewModel.deviceController.toggleFlashlight() } },
                                onVolumeUp = { viewModel.executeDeviceAction { viewModel.deviceController.adjustMediaVolume(2) } },
                                onVolumeDown = { viewModel.executeDeviceAction { viewModel.deviceController.adjustMediaVolume(-2) } },
                                onToggleMute = { m -> viewModel.executeDeviceAction { viewModel.deviceController.setMediaMuted(m) } },
                                onOpenCast = { viewModel.executeDeviceAction { viewModel.deviceController.openCastSettings() } },
                                onCheckBluetooth = {
                                    val (_, res) = viewModel.deviceController.getPairedBluetoothDeviceNames()
                                    if (res.requiresPermission != null) {
                                        singlePermissionLauncher.launch(res.requiresPermission)
                                    } else {
                                        viewModel.executeDeviceAction { res }
                                    }
                                },
                                onOpenSmartHome = { viewModel.executeDeviceAction { viewModel.deviceController.openSmartHomeAppOrFallback() } },
                                onOpenSite = { url ->
                                    viewModel.executeDeviceAction {
                                        viewModel.deviceController.openBrowser(com.example.system.RaphaelToolbox.normalizeUrl(url))
                                    }
                                },
                                onOpenWhatsApp = { num, msg ->
                                    viewModel.executeDeviceAction { viewModel.deviceController.openWhatsAppChat(num, msg) }
                                },
                                onComposeEmail = { to, subj, body ->
                                    viewModel.executeDeviceAction { viewModel.deviceController.composeEmail(to, subj, body) }
                                },
                                onOpenBatterySettings = {
                                    viewModel.executeDeviceAction { viewModel.deviceController.openBatteryOptimizationSettings() }
                                },
                                onOpenNotificationSettings = {
                                    viewModel.executeDeviceAction { viewModel.deviceController.openNotificationAccessSettings() }
                                },
                                onExportMemoriesBackup = viewModel::exportMemoriesBackup,
                                onClearCache = viewModel::clearTempCache,
                                onTriggerBriefing = {
                                    viewModel.triggerDailyBriefing()
                                    navigateTo(RaphaelDestination.Raphael)
                                },
                                onSpeakText = viewModel::speakText,
                                onJumpToChat = { navigateTo(RaphaelDestination.Raphael) },
                                geoThemeMapUrls = geoThemeMapUrls,
                                onLoadGeoThemeMap = viewModel::loadGeoThemeMap,
                                onDownloadGeoThemeMap = viewModel::downloadGeoThemeMap,
                                localFileMatches = localFileMatches,
                                onPickMediaFolder = { mediaFolderPickerLauncher.launch(null) },
                                onSearchLocalFiles = viewModel::searchLocalFiles,
                                onOpenInAppVideo = { uri, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.Video(uri, title)
                                },
                                onOpenInAppAudio = { uri, title ->
                                    activeViewer = com.example.ui.components.InAppViewerPayload.Audio(uri, title)
                                },
                                onGenerateRealBeat = viewModel::generateRealMusicBeat,
                                onGenerateRealVideo = viewModel::generateRealVideoMp4,
                                onAnalyzeVideo = viewModel::analyzeSelectedVideo
                            )
                        }

                        composable(RaphaelDestination.Sistema.route) {
                            SistemaScreen(
                                settings = settings,
                                memories = memories,
                                telemetry = telemetry,
                                installedApps = installedApps,
                                notifications = notifications,
                                deviceController = viewModel.deviceController,
                                onSaveMemory = viewModel::addOrUpdateMemory,
                                onDeleteMemory = viewModel::deleteMemory,
                                onReplyNotification = viewModel::sendDirectNotificationReply,
                                onExecuteDeviceAction = viewModel::executeDeviceAction,
                                onRefreshTelemetry = viewModel::refreshDeviceState,
                                onRequestPermission = { perm -> singlePermissionLauncher.launch(perm) },
                                onUpdateUserTitle = viewModel::updateUserTitle,
                                onUpdateLanguage = viewModel::updateLanguage,
                                onUpdateProvider = viewModel::updateProvider,
                                onUpdatePollinations = viewModel::updatePollinationsConfig,
                                onUpdateThirdParty = viewModel::updateThirdPartyConfig,
                                onUpdateVoiceTuning = viewModel::updateVoiceTuning,
                                onUpdateRoboticVoice = viewModel::updateRoboticVoice,
                                onTestRoboticVoice = {
                                    viewModel.speakText("Sistemas online, ${settings.userTitle}. Voz do Raphael pronta para servir.")
                                },
                                onUpdateVoiceCaptureMode = viewModel::updateVoiceCaptureMode,
                                onUpdatePalette = viewModel::updatePalette,
                                onUpdateConfirmSensitive = viewModel::updateConfirmSensitive,
                                onUpdateShowInstallBanner = { show -> viewModel.updateHideInstallSetupBanner(!show) },
                                voskState = voskState,
                                onToggleOfflineMode = viewModel::toggleOfflineAiMode,
                                onDownloadVoskModel = viewModel::downloadVoskModel,
                                onCancelVoskDownload = viewModel::cancelVoskDownload,
                                onDeleteVoskModel = viewModel::deleteVoskModel,
                                onSelectVoskModel = viewModel::selectVoskModelId,
                                onTestOfflineVoiceCapture = {
                                    viewModel.onHologramTapped(hasMicPermission) {
                                        singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    navigateTo(RaphaelDestination.Raphael)
                                },
                                onTestOfflineSpeechOutput = {
                                    viewModel.speakText("Sistemas offline prontos, ${settings.userTitle}. Voz local operacional sem internet.")
                                },
                                creatorSecurityState = creatorSecurityState,
                                onRequestCreatorUnlock = { showCreatorUnlockDialog = true },
                                onLockCreatorSession = viewModel::lockCreatorSession,
                                onSaveRemoteBlocklistUrl = viewModel::updateRemoteBlocklistUrl,
                                onCheckRemoteBlocklistNow = viewModel::checkRemoteBlocklistNow,
                                onSetLocalCopyBlocked = viewModel::setLocalCopyBlocked,
                                onRequestEssentialPermissions = requestEssentialPermissions,
                                onPickMediaFolder = { mediaFolderPickerLauncher.launch(null) },
                                onOpenOllamaSettings = { navigateTo(RaphaelDestination.AiHub) }
                            )
                        }

                        // --- Stanford OpenJarvis + ElevenLabs + Mecânico 3D + WhatsApp Business Cloud Routes ---
                        composable("oj_dashboard") {
                            OpenJarvisDashboardScreen(
                                config = ojConfig,
                                telemetry = ojTelemetry,
                                batteryPercent = ojBattery,
                                thermalStatus = ojThermal,
                                onOpenDrawer = openDrawer,
                                onRefresh = ojViewModel::refreshDeviceTelemetry
                            )
                        }
                        composable("oj_agents") {
                            OpenJarvisAgentsScreen(
                                config = ojConfig,
                                reactSteps = ojReactSteps,
                                onOpenDrawer = openDrawer,
                                onSelectAgent = ojViewModel::selectAgent,
                                onSelectWorkMode = ojViewModel::selectWorkMode,
                                onApplyPreset = ojViewModel::applyPreset,
                                onOpenMechanic = { navigateRoute("oj_mechanic") },
                                onOpenChat = { navigateRoute(RaphaelDestination.Raphael.route) }
                            )
                        }
                        composable("oj_mechanic") {
                            val activeProj = ojProjects.firstOrNull { it.id == ojActiveProjId } ?: ojViewModel.getActiveProject()
                            MechanicalWorkshopScreen(
                                projects = ojProjects,
                                activeProject = activeProj,
                                handGestureEnabled = ojConfig.handGestureEnabled,
                                onOpenDrawer = openDrawer,
                                onToggleHandGesture = ojViewModel::setHandGestureEnabled,
                                onSelectProject = ojViewModel::selectProject,
                                onCreateProject = ojViewModel::createNewProject,
                                onDeleteProject = ojViewModel::deleteProject,
                                onUpdateProject = ojViewModel::updateActiveProject,
                                onAskMechanicAboutPart = { part ->
                                    val q = "Explica a peça ${part.name} (${part.system}) de um carro ${activeProj.engineType} com imagem de referência e link."
                                    dispatchWithOpenJarvis(q, settings.autoSpeakResponses)
                                    navigateRoute(RaphaelDestination.Raphael.route)
                                }
                            )
                        }
                        composable("oj_memory") {
                            OpenJarvisSkillsMemoryScreen(
                                initialTab = 1,
                                skills = ojSkills,
                                memories = memories,
                                onOpenDrawer = openDrawer,
                                onToggleSkill = ojViewModel::toggleSkill,
                                onAddSkill = { n, d -> ojViewModel.addSkill(n, d) },
                                onDeleteSkill = ojViewModel::deleteSkill,
                                onImportSkill = ojViewModel::importSkillFromUrlOrText,
                                onAddMemory = { t, c -> viewModel.addOrUpdateMemory("FATO", t, c, 4) },
                                onDeleteMemory = viewModel::deleteMemory,
                                onCompressMemory = {
                                    val summary = chatMessages.takeLast(12).joinToString(" | ") { "${it.role}: ${it.content.take(60)}" }
                                    if (summary.isNotBlank()) {
                                        viewModel.addOrUpdateMemory("FATO", "Resumo comprimido da conversa", summary.take(480), 4)
                                        ojViewModel.postBanner("Conversa longa comprimida na memória permanente!")
                                    } else {
                                        ojViewModel.postBanner("Sem mensagens recentes para comprimir.")
                                    }
                                },
                                onExportBackup = { exportBackupLauncher.launch("raphael_backup.json") },
                                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) }
                            )
                        }
                        composable("oj_skills") {
                            OpenJarvisSkillsMemoryScreen(
                                initialTab = 0,
                                skills = ojSkills,
                                memories = memories,
                                onOpenDrawer = openDrawer,
                                onToggleSkill = ojViewModel::toggleSkill,
                                onAddSkill = { n, d -> ojViewModel.addSkill(n, d) },
                                onDeleteSkill = ojViewModel::deleteSkill,
                                onImportSkill = ojViewModel::importSkillFromUrlOrText,
                                onAddMemory = { t, c -> viewModel.addOrUpdateMemory("FATO", t, c, 4) },
                                onDeleteMemory = viewModel::deleteMemory,
                                onCompressMemory = { ojViewModel.postBanner("Use a aba Memória para comprimir conversas.") },
                                onExportBackup = { exportBackupLauncher.launch("raphael_backup.json") },
                                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) }
                            )
                        }
                        composable("oj_sources") {
                            OpenJarvisDataSourcesScreen(
                                dataSources = ojDataSources,
                                memories = memories,
                                notifications = notifications,
                                onOpenDrawer = openDrawer,
                                onToggleSource = { id -> ojViewModel.toggleDataSource(id) },
                                onSyncSource = ojViewModel::syncDataSource
                            )
                        }
                        composable("oj_briefing") {
                            OpenJarvisBriefingScreen(
                                config = ojConfig,
                                weatherSummary = ojWeather,
                                agendaEvents = agendaEvents,
                                tasks = tasks,
                                notifications = notifications,
                                projects = ojProjects,
                                onOpenDrawer = openDrawer,
                                onRefreshBriefing = ojViewModel::refreshWeather,
                                onListenBriefing = { digest ->
                                    if (ojConfig.elevenLabsConnected && ojConfig.elevenLabsVoiceId.isNotBlank()) {
                                        ojViewModel.speakWithElevenLabs(digest)
                                    } else {
                                        viewModel.speakText(digest)
                                    }
                                },
                                onScheduleBriefing = ojViewModel::scheduleMorningBriefing
                            )
                        }
                        composable("oj_terminal") {
                            OpenJarvisTerminalScreen(
                                config = ojConfig,
                                memoryCount = memories.size,
                                skillsCount = ojSkills.size,
                                onOpenDrawer = openDrawer,
                                onRunAsk = { q ->
                                    if (viewModel.isLocalDeviceCommand(q)) {
                                        viewModel.sendCommand(q)
                                    } else {
                                        dispatchWithOpenJarvis(q, settings.autoSpeakResponses)
                                    }
                                    navigateRoute(RaphaelDestination.Raphael.route)
                                },
                                onOpenChat = { navigateRoute(RaphaelDestination.Raphael.route) },
                                onOpenBriefing = { navigateRoute("oj_briefing") },
                                onRunDoctor = { ojViewModel.runDoctor(memories.size); navigateRoute("oj_settings") },
                                onRunBench = { ojViewModel.runBench(); navigateRoute("oj_settings") },
                                onToggleServe = { ojViewModel.toggleLocalServe(ojConfig.servePort) },
                                onOpenSettings = { navigateRoute("oj_settings") }
                            )
                        }
                        composable("oj_channels") {
                            WhatsAppChannelsScreen(
                                config = ojConfig,
                                templates = ojTemplates,
                                tasks = ojTasks,
                                auditLog = ojAudit,
                                onOpenDrawer = openDrawer,
                                onSaveWaCreds = ojViewModel::saveWhatsAppCredentials,
                                onTestWa = ojViewModel::testWhatsAppConnection,
                                onLoadTemplates = ojViewModel::loadWhatsAppTemplates,
                                onSendWaText = ojViewModel::sendWhatsAppText,
                                onSendWaTemplate = ojViewModel::sendWhatsAppTemplate,
                                onSimulateCommand = ojViewModel::simulateIncomingWhatsAppCommand,
                                onCancelTask = ojViewModel::cancelTask,
                                onSaveTestTelegram = ojViewModel::saveAndTestTelegram,
                                onSendTelegram = ojViewModel::sendTelegramTestMessage,
                                onSaveTestDiscord = ojViewModel::saveAndTestDiscord,
                                onSendWaImage = ojViewModel::sendWhatsAppImage,
                                onSendWaDocument = ojViewModel::sendWhatsAppDocument,
                                onSendWaInteractive = ojViewModel::sendWhatsAppInteractive,
                                onOpenDirectWa = ojViewModel::openDirectWhatsApp
                            )
                        }
                        composable("oj_settings") {
                            OpenJarvisSettingsScreen(
                                config = ojConfig,
                                voices = ojVoices,
                                learningEvents = ojLearningEvents,
                                learningProposal = ojLearningProposal,
                                hasRollbackSnapshot = ojHasRollback,
                                diagnostics = ojDiagnostics,
                                benchmarks = ojBenchmarks,
                                memoryCount = memories.size,
                                projectCount = ojProjects.size,
                                onOpenDrawer = openDrawer,
                                onSelectPart = ojViewModel::selectPart,
                                onSelectModel = ojViewModel::selectModel,
                                onSetTemperature = ojViewModel::setTemperature,
                                onSetFastMode = ojViewModel::setFastMode,
                                onSetRoutingThreshold = ojViewModel::setRoutingThreshold,
                                onSetPerformanceProfile = ojViewModel::setPerformanceProfile,
                                onSaveEngineConfig = ojViewModel::saveEngineConfig,
                                onTestRemoteServer = ojViewModel::testRemoteServer,
                                onToggleServe = ojViewModel::toggleLocalServe,
                                onSaveElevenLabsKey = ojViewModel::saveAndTestElevenLabsKey,
                                onPreviewVoice = { v -> ojViewModel.elevenLabs.previewVoice(v) { ojViewModel.postBanner(it) } },
                                onSelectVoice = ojViewModel::selectElevenLabsVoice,
                                onGenerateProposal = ojViewModel::generateImprovementProposal,
                                onAcceptProposal = ojViewModel::acceptLearningProposal,
                                onDismissProposal = ojViewModel::dismissLearningProposal,
                                onRollbackLearning = ojViewModel::rollbackLearningSnapshot,
                                onSetTelemetryOptIn = ojViewModel::setTelemetryOptIn,
                                onSetWakeWord = { enabled ->
                                    ojViewModel.setWakeWordEnabled(enabled)
                                    viewModel.updateWakeWordEnabled(enabled)
                                },
                                onSetLiveConv = ojViewModel::setLiveConversationEnabled,
                                onSetPulsingSphere = ojViewModel::setUsePulsingSphere,
                                onRunDoctor = { ojViewModel.runDoctor(memories.size) },
                                onRunBench = ojViewModel::runBench,
                                onExportBackup = { exportBackupLauncher.launch("raphael_backup.json") },
                                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                                onWipeAll = ojViewModel::wipeAllOpenJarvisData,
                                onOpenLegacySettings = { navigateTo(RaphaelDestination.Sistema) },
                                onEnqueueDownload = { url -> ojViewModel.enqueueUniversalDownload(url) },
                                onScheduleBgTask = { title, cmd, delayMin ->
                                    ojViewModel.scheduleBackgroundTask(title, cmd, "AI", delayMin)
                                },
                                onOpenBatterySettings = {
                                    viewModel.executeDeviceAction { viewModel.deviceController.openBatteryOptimizationSettings() }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text("Começar • RAPHAEL AI 4") },
            text = {
                Text(
                    "1. Menu lateral: alterne entre Chat, Dashboard SYSTEM, 8 Agentes Stanford, Mecânico 3D, Memória, Skills, Fontes de Dados, Briefing, Terminal e WhatsApp Cloud.\n\n" +
                        "2. Configurações (5 Partes): configure Intelligence, Engine (Gemini/Ollama/vLLM/SGLang/llama.cpp/OpenAI/Anthropic/OpenRouter/MiniMax), voz ElevenLabs grátis, MCP, Serve, Doctor e Bench.\n\n" +
                        "3. Tudo fica salvo localmente primeiro — você pode exportar/restaurar backup sem expor suas chaves."
                )
            },
            confirmButton = {
                Button(onClick = { ojViewModel.markOnboardingCompleted(); showGuideDialog = false }) {
                    Text("Entendi")
                }
            }
        )
    }

    val viewerPayload = activeViewer
    if (viewerPayload != null) {
        com.example.ui.components.InAppViewerDialog(
            payload = viewerPayload,
            onDismiss = { activeViewer = null },
            onDownloadUrl = { url, title ->
                val res = ojViewModel.enqueueUniversalDownload(url, title)
                if (!res.success && viewerPayload is com.example.ui.components.InAppViewerPayload.Image) {
                    viewModel.downloadImageToGallery(url, title)
                }
            }
        )
    }

    if (showCreatorUnlockDialog) {
        com.example.ui.components.CreatorCodeUnlockDialog(
            onDismiss = { showCreatorUnlockDialog = false },
            onVerifyCode = viewModel::verifyCreatorCodeInput
        )
    }
}
