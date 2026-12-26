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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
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
import com.example.ui.RaphaelViewModel
import com.example.ui.screens.AiHubScreen
import com.example.ui.screens.ChaveScreen
import com.example.ui.screens.HojeScreen
import com.example.ui.screens.OfflineModeScreen
import com.example.ui.screens.RaphaelHubScreen
import com.example.ui.screens.SistemaScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.RaphaelTheme
import com.example.voice.RaphaelVoiceService

sealed class RaphaelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Raphael : RaphaelDestination("raphael", "Raphael", Icons.Default.GraphicEq)
    data object Hoje : RaphaelDestination("hoje", "Hoje", Icons.Default.EventNote)
    data object AiHub : RaphaelDestination("ias", "IAs", Icons.Default.Hub)
    data object Studio : RaphaelDestination("studio", "Criação", Icons.Default.AutoAwesome)
    data object Sistema : RaphaelDestination("sistema", "Sistema", Icons.Default.Tune)
    data object Chave : RaphaelDestination("chave", "Chave", Icons.Default.Key)
    data object Offline : RaphaelDestination("offline", "Offline", Icons.Default.GraphicEq)
    data object Workshop : RaphaelDestination("workshop", "Oficina 3D", Icons.Default.AutoAwesome)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: RaphaelViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            RaphaelTheme(
                palette = settings.hologramPalette,
                darkModeEnabled = settings.darkModeEnabled,
                largeTextEnabled = settings.largeTextEnabled
            ) {
                RaphaelAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RaphaelAppShell(viewModel: RaphaelViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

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
    val mechanicalProjects by viewModel.mechanicalProjects.collectAsStateWithLifecycle()
    val elevenLabsVoices by viewModel.elevenLabsVoices.collectAsStateWithLifecycle()
    val elevenLabsStatus by viewModel.elevenLabsStatus.collectAsStateWithLifecycle()
    val isLoadingElevenLabsVoices by viewModel.isLoadingElevenLabsVoices.collectAsStateWithLifecycle()
    val twoResultItems by viewModel.twoResultItems.collectAsStateWithLifecycle()
    val activeCarReferenceUri by viewModel.activeCarReferenceUri.collectAsStateWithLifecycle()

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
        RaphaelDestination.Hoje,
        RaphaelDestination.AiHub,
        RaphaelDestination.Studio,
        RaphaelDestination.Sistema
    )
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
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
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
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
                                onSendCommand = { text -> viewModel.sendCommand(text) },
                                onVoiceIntentResult = viewModel::handleVoiceIntentResult,
                                onSpeakText = viewModel::speakText,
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
                                onOpenWorkshop = { navController.navigate(RaphaelDestination.Workshop.route) },
                                onToggleHandGesture = viewModel::updateHandGestureEnabled,
                                onOpenStudio = { navigateTo(RaphaelDestination.Studio) }
                            )
                        }

                        composable(RaphaelDestination.Workshop.route) {
                            com.example.ui.screens.MechanicalWorkbenchScreen(
                                savedProjects = mechanicalProjects,
                                handGestureEnabled = settings.handGestureEnabled,
                                activeReferenceImageUri = activeCarReferenceUri,
                                onToggleHandGesture = viewModel::updateHandGestureEnabled,
                                onSaveProject = viewModel::saveMechanicalProject,
                                onDeleteProject = viewModel::deleteMechanicalProject,
                                onSpeakText = viewModel::speakText,
                                onBack = { navController.popBackStack() }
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
                                onSaveVoiceRssKey = viewModel::saveVoiceRssApiKey,
                                onSelectRoleProvider = viewModel::updateAgentRoleProvider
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
                                }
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
                                onAnalyzeVideo = viewModel::analyzeSelectedVideo,
                                twoResultItems = twoResultItems,
                                onRunTwoResultSearch = viewModel::runTwoResultSearch,
                                onUseImageIn3DProject = { uri ->
                                    viewModel.setActiveCarReferenceUri(uri)
                                    navController.navigate(RaphaelDestination.Workshop.route)
                                }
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
                                voiceState = voiceState,
                                onUpdateDoubleClapWake = viewModel::updateDoubleClapWake,
                                onUpdateAutoLearnImportantMessages = viewModel::updateAutoLearnImportantMessages,
                                onUpdateCustomSystemRules = viewModel::updateCustomSystemRules,
                                onExportJsonBackup = viewModel::exportFullJsonBackup,
                                onTestMicNow = {
                                    viewModel.onHologramTapped(hasMicPermission) {
                                        singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                elevenLabsVoices = elevenLabsVoices,
                                elevenLabsStatus = elevenLabsStatus,
                                isLoadingElevenLabsVoices = isLoadingElevenLabsVoices,
                                onSaveAndTestElevenLabsKey = viewModel::saveAndTestElevenLabsKey,
                                onPreviewElevenLabsVoice = viewModel::previewElevenLabsVoice,
                                onChooseElevenLabsVoice = viewModel::chooseElevenLabsVoice,
                                onUsePhoneVoiceFallback = viewModel::usePhoneVoiceFallback,
                                onToggleDarkMode = viewModel::updateDarkMode,
                                onToggleLargeText = viewModel::updateLargeText,
                                onToggleLiveCaptions = viewModel::updateLiveCaptions,
                                onReadScreenAloud = {
                                    viewModel.speakText("Definições do Raphael Simões 4. Pode escolher o modo claro ou escuro, aumentar as letras ou configurar a sua voz ElevenLabs.")
                                }
                            )
                        }
                    }
                }
            }
        }

        // Global colorful hand-gesture preview when enabled outside the 3D Workshop screen
        val onWorkshopRoute = currentDestination?.route == RaphaelDestination.Workshop.route
        if (settings.handGestureEnabled && !onWorkshopRoute) {
            var globalHandState by remember { mutableStateOf(com.example.gesture.HandTrackingState()) }
            com.example.ui.components.FloatingHandCursor(
                cursorX = globalHandState.cursorX,
                cursorY = globalHandState.cursorY,
                gesture = globalHandState.gesture
            )
            com.example.ui.components.HandGestureCameraOverlay(
                enabled = true,
                onTrackingUpdate = { st -> globalHandState = st },
                onDisable = { viewModel.updateHandGestureEnabled(false) },
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.TopEnd)
                    .padding(top = 84.dp, end = 12.dp)
                    .size(width = 122.dp, height = 98.dp)
            )
        }
    }

    val viewerPayload = activeViewer
    if (viewerPayload != null) {
        com.example.ui.components.InAppViewerDialog(
            payload = viewerPayload,
            onDismiss = { activeViewer = null },
            onDownloadUrl = { url, title ->
                when (viewerPayload) {
                    is com.example.ui.components.InAppViewerPayload.Image -> viewModel.downloadImageToGallery(url, title)
                    else -> viewModel.downloadFileUrl(url, title)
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
