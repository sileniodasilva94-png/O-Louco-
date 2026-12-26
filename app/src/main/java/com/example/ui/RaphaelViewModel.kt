package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AIOrchestrator
import com.example.ai.CurrentModelDefaults
import com.example.ai.KeylessArea
import com.example.ai.LiveModelDiscovery
import com.example.ai.MissionStep
import com.example.ai.OfflineBrainEngine
import com.example.ai.OfflineComandos
import com.example.ai.RaphaelAI
import com.example.ai.RaphaelAgent
import com.example.ai.ResearchSource
import com.example.ai.WebContentExtractor
import com.example.ai.WorldNewsArticle
import com.example.ai.WorldNewsEngine
import com.example.ai.sanitizeApiKey
import com.example.security.CreatorSecurityManager
import com.example.security.CreatorSecurityState
import com.example.system.RaphaelDownloader
import com.example.config.AiProviderType
import com.example.config.HologramThemePalette
import com.example.config.KeylessVoiceEngine
import com.example.config.RaphaelConfig
import com.example.config.RaphaelSettings
import com.example.config.VoiceCaptureMode
import com.example.core.ActionExecutionResult
import com.example.core.CapturedNotification
import com.example.core.DeviceTelemetry
import com.example.core.InstalledAppInfo
import com.example.core.PendingSensitiveAction
import com.example.data.AgendaEventEntity
import com.example.data.ChatMessageEntity
import com.example.data.CreationItemEntity
import com.example.data.MemoryEntity
import com.example.data.MemoryRepository
import com.example.data.RaphaelDatabase
import com.example.data.TaskEntity
import com.example.maps.GeoThemesCatalog
import com.example.maps.MapPlaceResult
import com.example.maps.RaphaelMapas
import com.example.system.LocalMediaMatch
import com.example.system.RaphaelFileFinder
import com.example.studio.RaphaelBeatMaker
import com.example.studio.RaphaelVideoMaker
import com.example.notifications.RaphaelNotificationReaderImpl
import com.example.notifications.RaphaelNotificationStore
import com.example.system.RaphaelControleAndroid
import com.example.system.RaphaelToolbox
import com.example.agenda.RaphaelSecretaria
import com.example.voice.HologramPhase
import com.example.voice.RaphaelVoiceBus
import com.example.voice.RaphaelVoiceService
import com.example.voice.VoiceEngineState
import com.example.voice.VoskManagerState
import com.example.voice.VoskOfflineSpeechManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RaphaelViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val config = RaphaelConfig(context)
    private val database = RaphaelDatabase.getInstance(context)
    private val memoryRepository = MemoryRepository(database.memoryDao())

    val deviceController = RaphaelControleAndroid(context)
    private val secretaria = RaphaelSecretaria(context, memoryRepository)
    private val mapsNavigator = RaphaelMapas(context)
    private val notificationReader = RaphaelNotificationReaderImpl(context)
    private val orchestrator = AIOrchestrator(context, memoryRepository, secretaria, notificationReader, deviceController)
    private val offlineComandos = OfflineComandos(
        deviceController = deviceController,
        secretaryManager = secretaria,
        mapsNavigator = mapsNavigator,
        notificationReader = notificationReader,
        memoryRepository = memoryRepository
    )
    private val offlineBrainEngine = OfflineBrainEngine(
        memoryRepository = memoryRepository,
        secretaryManager = secretaria
    )
    private val raphaelAI = RaphaelAI(
        config = config,
        memoryRepository = memoryRepository,
        offlineComandos = offlineComandos,
        orchestrator = orchestrator,
        deviceController = deviceController,
        secretaryManager = secretaria,
        mapsNavigator = mapsNavigator,
        notificationReader = notificationReader,
        offlineBrainEngine = offlineBrainEngine
    )

    val settings: StateFlow<RaphaelSettings> = config.settingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), RaphaelSettings()
    )
    val voiceState: StateFlow<VoiceEngineState> = RaphaelVoiceBus.state
    val voskState: StateFlow<VoskManagerState> = VoskOfflineSpeechManager.state
    val chatMessages: StateFlow<List<ChatMessageEntity>> = memoryRepository.chatHistory.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val memories: StateFlow<List<MemoryEntity>> = memoryRepository.allMemories.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val agendaEvents: StateFlow<List<AgendaEventEntity>> = memoryRepository.agendaEvents.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val tasks: StateFlow<List<TaskEntity>> = memoryRepository.tasks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val creations: StateFlow<List<CreationItemEntity>> = memoryRepository.creations.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val mechanicalProjects: StateFlow<List<com.example.data.MechanicalProjectEntity>> =
        memoryRepository.mechanicalProjects.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
    val capturedNotifications: StateFlow<List<CapturedNotification>> = RaphaelNotificationStore.notifications
    val missionSteps: StateFlow<List<MissionStep>> = raphaelAI.missionSteps
    val pendingSensitiveAction: StateFlow<PendingSensitiveAction?> = raphaelAI.pendingAction
    val geminiDemoNoticeVisible: StateFlow<Boolean> = raphaelAI.geminiDemoNoticeVisible

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _telemetry = MutableStateFlow(deviceController.getTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _researchResults = MutableStateFlow<List<ResearchSource>>(emptyList())
    val researchResults: StateFlow<List<ResearchSource>> = _researchResults.asStateFlow()

    private val _researchSummary = MutableStateFlow("")
    val researchSummary: StateFlow<String> = _researchSummary.asStateFlow()

    private val _researchReferenceImage = MutableStateFlow<String?>(null)
    val researchReferenceImage: StateFlow<String?> = _researchReferenceImage.asStateFlow()

    private val _researchReferenceImages = MutableStateFlow<List<String>>(emptyList())
    val researchReferenceImages: StateFlow<List<String>> = _researchReferenceImages.asStateFlow()

    private val _researchConsensusLabel = MutableStateFlow("")
    val researchConsensusLabel: StateFlow<String> = _researchConsensusLabel.asStateFlow()

    private val _worldNewsArticles = MutableStateFlow<List<WorldNewsArticle>>(emptyList())
    val worldNewsArticles: StateFlow<List<WorldNewsArticle>> = _worldNewsArticles.asStateFlow()

    private val _guineaBissauMapUrl = MutableStateFlow<String?>(null)
    val guineaBissauMapUrl: StateFlow<String?> = _guineaBissauMapUrl.asStateFlow()

    private val _geoThemeMapUrls = MutableStateFlow<Map<String, String>>(emptyMap())
    val geoThemeMapUrls: StateFlow<Map<String, String>> = _geoThemeMapUrls.asStateFlow()

    private val _localFileMatches = MutableStateFlow<List<LocalMediaMatch>>(emptyList())
    val localFileMatches: StateFlow<List<LocalMediaMatch>> = _localFileMatches.asStateFlow()

    private val _pendingOpenMediaEvent = MutableStateFlow<LocalMediaMatch?>(null)
    val pendingOpenMediaEvent: StateFlow<LocalMediaMatch?> = _pendingOpenMediaEvent.asStateFlow()

    fun consumePendingOpenMediaEvent() {
        _pendingOpenMediaEvent.value = null
    }

    val creatorSecurityState: StateFlow<CreatorSecurityState> = CreatorSecurityManager.state

    private val _mapResults = MutableStateFlow<List<MapPlaceResult>>(emptyList())
    val mapResults: StateFlow<List<MapPlaceResult>> = _mapResults.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _aiTestResults = MutableStateFlow<Map<AiProviderType, Pair<Boolean, String>>>(emptyMap())
    val aiTestResults: StateFlow<Map<AiProviderType, Pair<Boolean, String>>> = _aiTestResults.asStateFlow()

    private val _aiTestingProviders = MutableStateFlow<Set<AiProviderType>>(emptySet())
    val aiTestingProviders: StateFlow<Set<AiProviderType>> = _aiTestingProviders.asStateFlow()

    private val _isTestingKeyless = MutableStateFlow(false)
    val isTestingKeyless: StateFlow<Boolean> = _isTestingKeyless.asStateFlow()

    private val _keylessStatus = MutableStateFlow<Pair<Boolean, String>?>(null)
    val keylessStatus: StateFlow<Pair<Boolean, String>?> = _keylessStatus.asStateFlow()

    private val _keyDiagnostics = MutableStateFlow<Map<String, Pair<Boolean, String>>>(emptyMap())
    val keyDiagnostics: StateFlow<Map<String, Pair<Boolean, String>>> = _keyDiagnostics.asStateFlow()

    private val _isDiagnosingKeys = MutableStateFlow(false)
    val isDiagnosingKeys: StateFlow<Boolean> = _isDiagnosingKeys.asStateFlow()

    private val _liveModels = MutableStateFlow<Map<AiProviderType, List<String>>>(emptyMap())
    val liveModels: StateFlow<Map<AiProviderType, List<String>>> = _liveModels.asStateFlow()

    private val _isLoadingModels = MutableStateFlow(false)
    val isLoadingModels: StateFlow<Boolean> = _isLoadingModels.asStateFlow()

    // Raphael Simões 4: ElevenLabs voices, 2-result visual search & active 3D reference image
    private val _elevenLabsVoices = MutableStateFlow<List<com.example.voice.ElevenLabsVoiceItem>>(emptyList())
    val elevenLabsVoices: StateFlow<List<com.example.voice.ElevenLabsVoiceItem>> = _elevenLabsVoices.asStateFlow()

    private val _elevenLabsStatus = MutableStateFlow("")
    val elevenLabsStatus: StateFlow<String> = _elevenLabsStatus.asStateFlow()

    private val _isLoadingElevenLabsVoices = MutableStateFlow(false)
    val isLoadingElevenLabsVoices: StateFlow<Boolean> = _isLoadingElevenLabsVoices.asStateFlow()

    private val _twoResultItems = MutableStateFlow<List<com.example.ai.VisualSearchCardItem>>(emptyList())
    val twoResultItems: StateFlow<List<com.example.ai.VisualSearchCardItem>> = _twoResultItems.asStateFlow()

    private val _activeCarReferenceUri = MutableStateFlow("")
    val activeCarReferenceUri: StateFlow<String> = _activeCarReferenceUri.asStateFlow()

    init {
        viewModelScope.launch {
            VoskOfflineSpeechManager.refreshInstalled(context)
            val s = CreatorSecurityManager.initialize(config)
            raphaelAI.initialize()
            refreshDeviceState()
            if (memoryRepository.getRecentChatSnapshot(1).isEmpty()) {
                memoryRepository.addChatMessage(
                    role = "RAPHAEL",
                    content = "Sistemas operacionais. Sou o RAPHAEL AI. Enquanto o código do Criador não for confirmado, opero em modo neutro. Diga ou digite uma instrução para começar.",
                    agentTag = "CÉREBRO CENTRAL",
                    providerTag = "LOCAL"
                )
            }
            if (s.remoteBlocklistUrl.isNotBlank()) {
                CreatorSecurityManager.checkRemoteBlocklist(config)
            }
        }

        viewModelScope.launch {
            RaphaelVoiceBus.recognizedCommands.collect { event ->
                sendCommand(event.text, speakResult = true, isFromVoice = true)
            }
        }

        viewModelScope.launch {
            RaphaelVoiceBus.recognizedAudio.collect { audioEvent ->
                handleCapturedVoiceAudio(audioEvent)
            }
        }

        viewModelScope.launch {
            com.example.system.RaphaelMessageNotifier.alerts.collect { alert ->
                val text = if (alert.success) {
                    "Confirmação: mensagem enviada por ${alert.channel} para ${alert.recipient}" +
                        if (alert.preview.isNotBlank()) " (\"${alert.preview}\")." else "."
                } else {
                    "Alerta: falha ao enviar por ${alert.channel} para ${alert.recipient} — ${alert.detail}."
                }
                memoryRepository.addChatMessage(
                    role = "RAPHAEL",
                    content = text,
                    agentTag = if (alert.success) "ENVIO CONFIRMADO" else "FALHA DE ENVIO",
                    providerTag = alert.channel.uppercase()
                )
            }
        }

        viewModelScope.launch {
            com.example.system.RaphaelUiAutomationEngine.reports.collect { report ->
                memoryRepository.addChatMessage(
                    role = "RAPHAEL",
                    content = "${report.title}: ${report.message}",
                    agentTag = if (report.success) "AUTOMAÇÃO UI OK" else "ERRO DE INTERFACE",
                    providerTag = report.packageName.ifBlank { "ACESSIBILIDADE" }.uppercase()
                )
            }
        }

        // Opt-in important-message learning (passwords/OTPs already stripped inside RaphaelNotificationStore)
        viewModelScope.launch {
            com.example.notifications.RaphaelNotificationStore.importantAlerts.collect { alert ->
                if (!config.currentSettings().autoLearnImportantMessages) return@collect
                val summary = "${alert.appName} — ${alert.title}: ${alert.text.take(180)}"
                val existing = memoryRepository.getMemoriesSnapshot()
                if (existing.none { it.content.equals(summary, ignoreCase = true) }) {
                    memoryRepository.saveMemory(
                        category = "MENSAGEM_IMPORTANTE",
                        title = "${alert.appName}: ${alert.title.take(40)}",
                        content = summary,
                        importance = 4
                    )
                }
            }
        }
    }

    @Volatile
    private var lastVoiceCommandNorm: String = ""
    @Volatile
    private var lastVoiceCommandAtMs: Long = 0L
    private val voiceDedupLock = Any()

    private fun shouldDropDuplicateVoiceCommand(rawText: String, ignoreBusyGuard: Boolean = false): Boolean {
        val norm = RaphaelVoiceBus.normalizeCommandText(rawText)
        if (norm.isBlank()) return true
        if (!ignoreBusyGuard && _isBusy.value) return true
        if (RaphaelVoiceBus.isInEchoCooldown()) return true
        if (RaphaelVoiceBus.isEchoOfLastSpeech(rawText)) return true
        val now = System.currentTimeMillis()
        synchronized(voiceDedupLock) {
            val prev = lastVoiceCommandNorm
            val withinWindow = prev.isNotBlank() && (now - lastVoiceCommandAtMs) < 6000L
            if (withinWindow) {
                if (norm == prev) return true
                val shorter = if (norm.length <= prev.length) norm else prev
                val longer = if (norm.length <= prev.length) prev else norm
                if (shorter.length >= 6 && longer.contains(shorter) && shorter.length * 100 / longer.length >= 75) {
                    return true
                }
            }
            lastVoiceCommandNorm = norm
            lastVoiceCommandAtMs = now
            return false
        }
    }

    private suspend fun handleCapturedVoiceAudio(audioEvent: com.example.voice.RecognizedAudioEvent) {
        val currentTelemetry = withContext(Dispatchers.IO) { deviceController.getTelemetry() }
        val isOffline = currentTelemetry.networkStatus.contains("Sem ligação", ignoreCase = true)
        if (isOffline) {
            val offlineMsg = "Voz captada offline; sem internet para transcrever voz agora, mas texto e abertura de aplicações continuam 100% operacionais."
            RaphaelVoiceBus.update { it.copy(statusExplanation = offlineMsg) }
            if (audioEvent.directPushToTalk) {
                RaphaelVoiceService.speak(
                    context,
                    "${config.currentSettings().userTitle}, o telemóvel está sem internet para transcrever a sua voz. A escuta independente continua ativa e pode abrir aplicações por texto."
                )
            }
            return
        }

        _isBusy.value = true
        RaphaelVoiceBus.setProcessing(true)
        var dispatchedCommand = false
        try {
            val transcriptRes = raphaelAI.transcribeVoiceAudio(audioEvent.wavBytes)
            val spoken = transcriptRes.text.trim()
            if (transcriptRes.success && spoken.isNotBlank()) {
                val s = config.currentSettings()
                val lower = spoken.lowercase()
                val containsWake = lower.contains("raphael") || lower.contains("rafael") || lower.contains("rapha") || lower.contains("rafa")
                if (audioEvent.directPushToTalk || !s.wakeWordEnabled || containsWake) {
                    val cleaned = if (containsWake) {
                        spoken.replace(Regex("(?i)\\b(ei|oi|ola|olá)?\\s*(raphael|rafael|rapha|rafa)\\b[,:\\s]*"), "").trim().ifBlank { spoken }
                    } else {
                        spoken
                    }
                    dispatchedCommand = true
                    sendCommand(cleaned, speakResult = true, isFromVoice = true, ignoreBusyGuard = true)
                } else {
                    RaphaelVoiceBus.update {
                        it.copy(statusExplanation = "Ouvi \"$spoken\" (diga \"Rapha\" ou \"Raphael\" ou desative palavra-chave).")
                    }
                }
            } else if (!transcriptRes.success) {
                RaphaelVoiceBus.update {
                    it.copy(statusExplanation = transcriptRes.errorMessage ?: "Falha na transcrição áudio.")
                }
            }
        } finally {
            if (!dispatchedCommand) {
                _isBusy.value = false
                RaphaelVoiceBus.setProcessing(false)
            }
        }
    }

    fun refreshDeviceState() {
        viewModelScope.launch(Dispatchers.IO) {
            _telemetry.value = deviceController.getTelemetry()
            _installedApps.value = deviceController.listLaunchableApps()
        }
    }

    fun sendCommand(
        text: String,
        forcedAgent: RaphaelAgent? = null,
        speakResult: Boolean? = null,
        isFromVoice: Boolean = false,
        ignoreBusyGuard: Boolean = false
    ) {
        val clean = text.trim()
        if (clean.isBlank()) return
        if (isFromVoice && shouldDropDuplicateVoiceCommand(clean, ignoreBusyGuard = ignoreBusyGuard)) return
        viewModelScope.launch {
            _isBusy.value = true
            RaphaelVoiceBus.setProcessing(true)
            try {
                val lower = clean.lowercase()
                val matchesNow = _localFileMatches.value
                val openIdx = when {
                    matchesNow.isNotEmpty() && (lower.contains("abre o primeiro") || lower.contains("toca o primeiro") || lower.contains("abre a primeira") || lower.contains("toca a primeira") || lower.contains("abrir primeiro")) -> 0
                    matchesNow.size >= 2 && (lower.contains("abre o segundo") || lower.contains("toca o segundo") || lower.contains("abre a segunda") || lower.contains("toca a segunda")) -> 1
                    matchesNow.size >= 3 && (lower.contains("abre o terceiro") || lower.contains("toca o terceiro")) -> 2
                    else -> -1
                }
                if (forcedAgent == null && openIdx in matchesNow.indices) {
                    val chosen = matchesNow[openIdx]
                    memoryRepository.addChatMessage("USER", clean, "UTILIZADOR", "VOZ/TEXTO")
                    _pendingOpenMediaEvent.value = chosen
                    val reply = "A abrir \"${chosen.name}\" diretamente aqui no Raphael!"
                    memoryRepository.addChatMessage("RAPHAEL", reply, "PLAYER INTERNO", "LOCAL")
                    val current = config.currentSettings()
                    if ((speakResult ?: current.autoSpeakResponses) && current.voiceOutputEnabled) {
                        RaphaelVoiceService.speak(context, reply)
                    }
                    return@launch
                }

                // Direct voice creation of real playable beat WAV or video MP4!
                if (forcedAgent == null) {
                    val wantsCreateBeat = (lower.contains("cria") || lower.contains("criar") || lower.contains("gera") || lower.contains("gerar") || lower.contains("faz")) &&
                        (lower.contains("beat") || lower.contains("batida") || lower.contains("instrumental") || lower.contains("uma musica") || lower.contains("uma música"))
                    val wantsCreateVideo = (lower.contains("cria") || lower.contains("criar") || lower.contains("gera") || lower.contains("gerar") || lower.contains("faz")) &&
                        (lower.contains("um video") || lower.contains("um vídeo") || lower.contains("video mp4") || lower.contains("vídeo mp4"))
                    if (wantsCreateBeat) {
                        val genre = when {
                            lower.contains("kizomba") -> "Kizomba"
                            lower.contains("afrobeat") || lower.contains("afro") -> "Afrobeat"
                            lower.contains("pop") -> "Pop"
                            lower.contains("lofi") || lower.contains("lo-fi") -> "Lo-Fi"
                            lower.contains("rock") -> "Rock"
                            lower.contains("gospel") -> "Gospel"
                            lower.contains("eletron") || lower.contains("eletrôn") -> "Eletrónica"
                            else -> "Trap/Rap"
                        }
                        val bpmText = when (genre) {
                            "Kizomba" -> "95 BPM"
                            "Afrobeat" -> "110 BPM"
                            "Lo-Fi" -> "78 BPM"
                            "Eletrónica" -> "128 BPM"
                            else -> "115 BPM"
                        }
                        generateRealMusicBeat(clean.take(40), genre, "Motivacional", bpmText)
                        return@launch
                    }
                    if (wantsCreateVideo) {
                        val style = when {
                            lower.contains("anime") -> "Anime"
                            lower.contains("sci-fi") || lower.contains("futur") -> "Sci-Fi"
                            lower.contains("tiktok") || lower.contains("reels") -> "Reels/TikTok"
                            else -> "Cinematográfico"
                        }
                        val titleClean = clean.replace(Regex("(?i)^(rapha|raphael|rafael)?[,:\\s]*(cria|criar|gera|gerar|faz)\\s+(um\\s+)?(video|vídeo)\\s*(sobre|de|mp4)?\\s*"), "").trim().ifBlank { "Vídeo $style" }
                        generateRealVideoMp4(titleClean, style, "9:16 Vertical")
                        return@launch
                    }
                }

                val isFileSearchQuery = (lower.contains("gerenciador") && (lower.contains("arquivo") || lower.contains("ficheiro") || lower.contains("video") || lower.contains("vídeo") || lower.contains("anime") || lower.contains("musica") || lower.contains("música"))) ||
                    ((lower.contains("procura") || lower.contains("busca") || lower.contains("encontra") || lower.contains("acha")) &&
                        (lower.contains("video de") || lower.contains("vídeo de") || lower.contains("anime") || lower.contains("meu arquivo") || lower.contains("meus arquivos")))
                if (forcedAgent == null && isFileSearchQuery) {
                    val current = config.currentSettings()
                    memoryRepository.addChatMessage("USER", clean, "UTILIZADOR", "VOZ/TEXTO")
                    val reply = if (current.savedMediaTreeUri.isBlank()) {
                        "Para procurar vídeos, animes e músicas no seu aparelho com segurança, toque uma vez em 'Escolher Pasta' (em Criação > Vídeo/Música ou Sistema > Permissões) e selecione a pasta Downloads, Movies ou Anime."
                    } else {
                        val found = withContext(Dispatchers.IO) {
                            RaphaelFileFinder.searchInTree(context, current.savedMediaTreeUri, clean)
                        }
                        _localFileMatches.value = found
                        if (found.isEmpty()) {
                            "Procurei na sua pasta autorizada mas não encontrei ficheiros correspondentes a \"$clean\". Pode mudar a pasta ou tentar outro nome."
                        } else {
                            val listText = found.take(6).joinToString("\n") { m ->
                                val kind = when {
                                    m.isVideo -> "Vídeo"
                                    m.isAudio -> "Música"
                                    m.isImage -> "Imagem"
                                    else -> "Ficheiro"
                                }
                                "• [$kind] ${m.name} (${m.folderName})"
                            }
                            "Encontrei ${found.size} ficheiro(s) para \"$clean\":\n$listText\n\nToque no cartão acima ou diga \"abre o primeiro\" para reproduzir aqui no Raphael!"
                        }
                    }
                    memoryRepository.addChatMessage("RAPHAEL", reply, "ARQUIVOS LOCAIS", "LOCAL")
                    val shouldSpeak = speakResult ?: current.autoSpeakResponses
                    if (shouldSpeak && current.voiceOutputEnabled) {
                        RaphaelVoiceService.speak(context, reply)
                    }
                    return@launch
                }

                val out = raphaelAI.handleUserCommand(clean, forcedAgent)
                val current = config.currentSettings()
                val shouldSpeak = speakResult ?: current.autoSpeakResponses
                if (shouldSpeak && current.voiceOutputEnabled) {
                    RaphaelVoiceService.speak(context, out.text)
                } else if (current.continuousListening && deviceController.hasPermission(android.Manifest.permission.RECORD_AUDIO)) {
                    RaphaelVoiceService.startContinuous(context)
                }
            } finally {
                _isBusy.value = false
                RaphaelVoiceBus.setProcessing(false)
            }
        }
    }

    fun analyzeSelectedImage(uri: Uri, question: String) {
        viewModelScope.launch {
            _isBusy.value = true
            RaphaelVoiceBus.setProcessing(true)
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                if (bitmap == null) {
                    _statusToast.value = "Não foi possível abrir a imagem selecionada."
                } else {
                    val out = raphaelAI.handleImageAnalysis(bitmap, question)
                    if (config.currentSettings().autoSpeakResponses) {
                        RaphaelVoiceService.speak(context, out.text)
                    }
                }
            } finally {
                _isBusy.value = false
                RaphaelVoiceBus.setProcessing(false)
            }
        }
    }

    fun analyzeSelectedVideo(uri: Uri, question: String) {
        viewModelScope.launch {
            _isBusy.value = true
            RaphaelVoiceBus.setProcessing(true)
            try {
                val out = raphaelAI.handleVideoAnalysis(context, uri, question)
                if (config.currentSettings().autoSpeakResponses) {
                    RaphaelVoiceService.speak(context, out.text)
                }
            } finally {
                _isBusy.value = false
                RaphaelVoiceBus.setProcessing(false)
            }
        }
    }

    fun onHologramTapped(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        when (voiceState.value.phase) {
            HologramPhase.SPEAKING -> {
                RaphaelVoiceService.interruptSpeech(context)
                if (settings.value.continuousListening) {
                    RaphaelVoiceService.startContinuous(context)
                }
            }
            HologramPhase.LISTENING -> RaphaelVoiceService.stopListening(context)
            HologramPhase.IDLE, HologramPhase.SUSPENDED -> {
                viewModelScope.launch {
                    config.updateSettings { it.copy(continuousListening = true) }
                    RaphaelVoiceService.startContinuous(context)
                }
            }
            HologramPhase.PROCESSING -> RaphaelVoiceService.interruptSpeech(context)
        }
    }

    fun ensureContinuousMicActive(hasMicPermission: Boolean) {
        if (!hasMicPermission) return
        viewModelScope.launch {
            val s = config.currentSettings()
            val v = voiceState.value
            val needsStart = s.continuousListening &&
                v.phase != HologramPhase.SPEAKING &&
                v.phase != HologramPhase.PROCESSING &&
                (!v.isServiceRunning || !v.isMicrophoneActive || v.phase == HologramPhase.IDLE || v.phase == HologramPhase.SUSPENDED)
            if (needsStart) {
                RaphaelVoiceService.startContinuous(context)
            }
        }
    }

    fun pauseMicForSystemDialog() {
        RaphaelVoiceService.pauseTemporarilyForDialog(context)
    }

    fun resumeMicAfterSystemDialog(hasMicPermission: Boolean) {
        if (!hasMicPermission) return
        viewModelScope.launch {
            val s = config.currentSettings()
            if (s.continuousListening) {
                RaphaelVoiceService.startContinuous(context)
            }
        }
    }

    fun toggleContinuousListening(enabled: Boolean, hasMicPermission: Boolean) {
        viewModelScope.launch {
            config.updateSettings { it.copy(continuousListening = enabled) }
            if (enabled && hasMicPermission) {
                RaphaelVoiceService.startContinuous(context)
            } else {
                RaphaelVoiceService.stopListening(context)
            }
        }
    }

    fun resolveSensitiveAction(approved: Boolean) {
        viewModelScope.launch {
            val msg = raphaelAI.confirmPendingSensitiveAction(approved)
            _statusToast.value = msg
            if (config.currentSettings().autoSpeakResponses) {
                RaphaelVoiceService.speak(context, msg)
            }
        }
    }

    fun clearVisualChatOnly() {
        viewModelScope.launch {
            memoryRepository.clearVisualChatOnly()
            _statusToast.value = "Conversa visual limpa. Memória persistente mantida intacta."
        }
    }

    fun dismissDemoNotice() = raphaelAI.dismissDemoNotice()

    fun clearStatusToast() {
        _statusToast.value = null
    }

    // Memory CRUD
    fun addOrUpdateMemory(category: String, title: String, content: String, importance: Int, existing: MemoryEntity? = null) {
        viewModelScope.launch {
            if (existing == null) {
                memoryRepository.saveMemory(category, title, content, importance)
            } else {
                memoryRepository.updateMemory(
                    existing.copy(category = category, title = title, content = content, importance = importance)
                )
            }
        }
    }

    fun deleteMemory(memory: MemoryEntity) {
        viewModelScope.launch { memoryRepository.deleteMemory(memory) }
    }

    // Agenda & Tasks
    fun createAgendaEvent(title: String, description: String, location: String, delayMinutes: Int, notify5Min: Boolean, isAlarm: Boolean) {
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
            secretaria.createAgendaEvent(title, description, location, triggerAt, notify5Min, isAlarm)
            _statusToast.value = if (isAlarm) "Alarme agendado." else "Compromisso agendado."
        }
    }

    fun toggleAgendaEvent(event: AgendaEventEntity) {
        viewModelScope.launch { secretaria.toggleEventCompleted(event) }
    }

    fun deleteAgendaEvent(event: AgendaEventEntity) {
        viewModelScope.launch { secretaria.deleteAgendaEvent(event) }
    }

    fun createTask(title: String, notes: String, priority: Int) {
        viewModelScope.launch { secretaria.createTask(title, notes, priority) }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch { secretaria.toggleTaskCompleted(task) }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch { secretaria.deleteTask(task) }
    }

    // Creation & Research & Maps
    fun deleteCreation(item: CreationItemEntity) {
        viewModelScope.launch { memoryRepository.deleteCreation(item) }
    }

    fun runWebResearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val current = config.currentSettings()
                val searchKey = current.webSearchApiKey.ifBlank {
                    current.tavilySearchApiKey.ifBlank { current.braveSearchApiKey }
                }
                val sources = orchestrator.performWebResearch(query, searchKey)
                _researchResults.value = sources
                val imgs = WebContentExtractor.fetchReferenceImages(query, limit = 4)
                _researchReferenceImages.value = imgs
                _researchReferenceImage.value = imgs.firstOrNull()
                val output = orchestrator.processTextOrMission(
                    userInput = "Pesquisa e compara fontes sobre: $query",
                    settings = current,
                    forcedAgent = RaphaelAgent.PESQUISA
                )
                _researchSummary.value = output.text
                if (output.imageUrls.isNotEmpty()) {
                    _researchReferenceImages.value = output.imageUrls
                    _researchReferenceImage.value = output.imageUrls.firstOrNull()
                }
                _researchConsensusLabel.value = output.consensusLabel.orEmpty()
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun runWorldNews(topic: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val report = WorldNewsEngine.fetchWorldNews(topicFilter = topic, maxPerFeed = 4, includeImages = true)
                _worldNewsArticles.value = report.articles
                _researchSummary.value = report.formattedText
                _researchResults.value = report.articles.take(12).map {
                    ResearchSource(
                        title = "[${it.category}] ${it.title}",
                        snippet = listOf(it.source, it.publishedAt, it.summary).filter { p -> p.isNotBlank() }.joinToString(" • "),
                        url = it.url
                    )
                }
                _researchReferenceImages.value = report.imageUrls.take(4)
                _researchReferenceImage.value = report.imageUrls.firstOrNull()
                _researchConsensusLabel.value = "${report.articles.size} manchetes em tempo real (${report.categorySummary.size} frentes globais)"
                if (report.articles.isEmpty()) {
                    _statusToast.value = "Sem ligação ou feeds indisponíveis agora."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun loadGuineaBissauMap() {
        viewModelScope.launch {
            val url = RaphaelDownloader.resolveGuineaBissauMapUrl()
            _guineaBissauMapUrl.value = url
            if (url == null) {
                _statusToast.value = "Verifique a internet para carregar o mapa da Guiné-Bissau."
            }
        }
    }

    fun downloadGuineaBissauMap() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = RaphaelDownloader.downloadGuineaBissauMap(context)
                _statusToast.value = res.getOrElse { it.localizedMessage ?: "Falha ao baixar o mapa." }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun loadGeoThemeMap(themeId: String) {
        val theme = GeoThemesCatalog.themes.firstOrNull { it.id == themeId } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val url = GeoThemesCatalog.resolveMapImageUrl(theme)
                if (url != null) {
                    _geoThemeMapUrls.value = _geoThemeMapUrls.value + (theme.id to url)
                    if (theme.id == "guine_bissau") _guineaBissauMapUrl.value = url
                    _statusToast.value = "Mapa '${theme.title}' carregado!"
                } else {
                    _statusToast.value = "Não foi possível carregar '${theme.title}'. Verifique a internet."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun downloadGeoThemeMap(themeId: String) {
        val theme = GeoThemesCatalog.themes.firstOrNull { it.id == themeId } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val url = _geoThemeMapUrls.value[theme.id] ?: GeoThemesCatalog.resolveMapImageUrl(theme)
                if (url == null) {
                    _statusToast.value = "Sem ligação para baixar '${theme.title}'."
                    return@launch
                }
                _geoThemeMapUrls.value = _geoThemeMapUrls.value + (theme.id to url)
                val safe = theme.id.replace(Regex("[^a-zA-Z0-9_]"), "_")
                val res = RaphaelDownloader.downloadImageToGallery(context, url, "Mapa_${safe}_${System.currentTimeMillis()}.png")
                _statusToast.value = res.getOrElse { it.localizedMessage ?: "Falha ao baixar mapa." }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMediaTreeUri(uri: Uri) {
        runCatching {
            val takeFlags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
        }
        viewModelScope.launch {
            config.updateSettings { it.copy(savedMediaTreeUri = uri.toString()) }
            _statusToast.value = "Pasta autorizada! Agora o Raphael encontra vídeos, animes e músicas automaticamente."
            searchLocalFiles("", onlyVideos = false, onlyAudio = false)
        }
    }

    fun searchLocalFiles(query: String, onlyVideos: Boolean = false, onlyAudio: Boolean = false) {
        viewModelScope.launch {
            val uriStr = config.currentSettings().savedMediaTreeUri
            if (uriStr.isBlank()) {
                _statusToast.value = "Escolha primeiro uma pasta do aparelho."
                return@launch
            }
            _isBusy.value = true
            try {
                val found = withContext(Dispatchers.IO) {
                    RaphaelFileFinder.searchInTree(context, uriStr, query, onlyVideos, onlyAudio)
                }
                _localFileMatches.value = found
                _statusToast.value = if (found.isEmpty()) {
                    "Nenhum ficheiro encontrado para \"$query\"."
                } else {
                    "${found.size} ficheiro(s) encontrado(s)!"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveVoiceRssApiKey(rawKey: String) {
        val clean = sanitizeApiKey(rawKey)
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    voiceRssApiKey = clean,
                    keylessVoiceEngine = if (clean.isNotBlank()) KeylessVoiceEngine.VOICERSS else it.keylessVoiceEngine
                )
            }
            _statusToast.value = if (clean.isNotBlank()) {
                "Chave VoiceRSS grátis guardada e ativada!"
            } else {
                "Chave VoiceRSS removida."
            }
        }
    }

    fun generateRealMusicBeat(title: String, genre: String, mood: String, bpmText: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                _statusToast.value = "A sintetizar instrumental WAV ($genre • $bpmText)..."
                val res = RaphaelBeatMaker.generateInstrumentalWav(context, title, genre, mood, bpmText)
                res.onSuccess { gen ->
                    memoryRepository.addChatMessage("RAPHAEL", gen.summary, "ESTÚDIO DE MÚSICA", "LOCAL")
                    _pendingOpenMediaEvent.value = LocalMediaMatch(
                        name = gen.displayName,
                        uriString = gen.uriString,
                        mimeType = "audio/wav",
                        folderName = "Música/RaphaelAI",
                        sizeBytes = 0L,
                        isVideo = false,
                        isAudio = true,
                        isImage = false,
                        score = 100
                    )
                    _statusToast.value = gen.summary
                    val current = config.currentSettings()
                    if (current.autoSpeakResponses && current.voiceOutputEnabled) {
                        RaphaelVoiceService.speak(context, "Pronto! Criei o beat $genre em $bpmText e já abri aqui no Raphael.")
                    }
                }.onFailure { e ->
                    _statusToast.value = "Falha ao gerar áudio: ${e.localizedMessage ?: "erro interno"}"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateRealVideoMp4(title: String, style: String, aspectRatio: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                _statusToast.value = "A renderizar vídeo MP4 ($style)..."
                val res = RaphaelVideoMaker.generateVideoMp4(context, title, style, aspectRatio)
                res.onSuccess { gen ->
                    memoryRepository.addChatMessage("RAPHAEL", gen.summary, "ESTÚDIO DE VÍDEO", "LOCAL")
                    _pendingOpenMediaEvent.value = LocalMediaMatch(
                        name = gen.displayName,
                        uriString = gen.uriString,
                        mimeType = "video/mp4",
                        folderName = "Filmes/RaphaelAI",
                        sizeBytes = 0L,
                        isVideo = true,
                        isAudio = false,
                        isImage = false,
                        score = 100
                    )
                    _statusToast.value = gen.summary
                    val current = config.currentSettings()
                    if (current.autoSpeakResponses && current.voiceOutputEnabled) {
                        RaphaelVoiceService.speak(context, "Pronto! Renderizei o vídeo MP4 e já abri aqui no Raphael.")
                    }
                }.onFailure { e ->
                    _statusToast.value = "Falha ao renderizar MP4: ${e.localizedMessage ?: "codec indisponível"}"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun downloadImageToGallery(url: String, label: String = "Raphael_Img") {
        viewModelScope.launch {
            val safe = label.replace(Regex("[^a-zA-Z0-9_]"), "_").take(24).ifBlank { "Raphael" }
            val ext = if (url.contains(".png", true)) "png" else "jpg"
            val res = RaphaelDownloader.downloadImageToGallery(context, url, "${safe}_${System.currentTimeMillis()}.$ext")
            _statusToast.value = res.getOrElse { it.localizedMessage ?: "Falha ao baixar imagem." }
        }
    }

    fun downloadFileUrl(url: String, label: String? = null) {
        val res = RaphaelDownloader.enqueueDownload(context, url, label)
        _statusToast.value = res.getOrElse { it.localizedMessage ?: "Falha ao iniciar download." }
    }

    fun analyzePickedDocument(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val name = runCatching {
                    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment ?: "ficheiro"

                if (mime.startsWith("image/")) {
                    analyzeSelectedImage(uri, "Analisa e identifica em detalhe o que está neste ficheiro de imagem: $name")
                    return@launch
                }
                val isMedia = mime.startsWith("video/") || mime.startsWith("audio/")
                if (isMedia) {
                    val kind = if (mime.startsWith("video/")) "Vídeo" else "Áudio/Música"
                    memoryRepository.addChatMessage("USER", "Ficheiro anexado ($kind): $name", "FICHEIRO", "LOCAL")
                    val reply = "Identifiquei o ficheiro **$name** como **$kind** ($mime). Pode reproduzi-lo diretamente dentro do RAPHAEL usando o botão de abrir média."
                    memoryRepository.addChatMessage("RAPHAEL", reply, "ANÁLISE DE FICHEIRO", "LOCAL")
                    _statusToast.value = "$kind identificado: $name"
                    return@launch
                }
                val preview = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText().take(3500)
                        }.orEmpty()
                    }.getOrDefault("")
                }
                if (preview.isBlank() || mime == "application/pdf") {
                    memoryRepository.addChatMessage("USER", "Ficheiro anexado ($mime): $name", "FICHEIRO", "LOCAL")
                    val msg = if (mime == "application/pdf") {
                        "Identifiquei o documento PDF **$name**. Em telemóveis 32-bit, cole o trecho principal no chat ou use um motor online para resumo profundo do PDF."
                    } else {
                        "Não foi possível extrair texto legível de **$name** ($mime)."
                    }
                    memoryRepository.addChatMessage("RAPHAEL", msg, "ANÁLISE DE FICHEIRO", "LOCAL")
                    return@launch
                }
                sendCommand(
                    "Analisa este ficheiro ($name, tipo $mime) e resume os pontos principais, riscos e ações recomendadas:\n\n$preview",
                    speakResult = true
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun openPlayStoreSearch(query: String = "") {
        _statusToast.value = deviceController.openPlayStoreSearch(query).message
    }

    fun openVidMate() {
        _statusToast.value = deviceController.openVidMate().message
    }

    fun openSmartPlay() {
        _statusToast.value = deviceController.openSmartPlay().message
    }

    fun searchMapPlaces(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = mapsNavigator.lookupRealPlaces(query)
                res.onSuccess { list ->
                    _mapResults.value = list
                    if (list.isEmpty()) {
                        _statusToast.value = "Nenhum local encontrado para \"$query\"."
                    }
                }.onFailure { err ->
                    _statusToast.value = err.localizedMessage ?: "Falha na consulta de mapas."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun openMapCoordinates(lat: Double, lon: Double, label: String) {
        val res = mapsNavigator.openCoordinatesInMaps(lat, lon, label)
        _statusToast.value = res.message
    }

    fun navigateToDestination(destination: String) {
        val res = mapsNavigator.navigateTo(destination)
        _statusToast.value = res.message
    }

    fun executeDeviceAction(action: () -> ActionExecutionResult) {
        val res = action()
        _statusToast.value = res.message
        refreshDeviceState()
    }

    fun speakText(text: String) {
        if (text.isNotBlank()) {
            RaphaelVoiceService.speak(context, text)
        }
    }

    fun handleVoiceIntentResult(spokenText: String) {
        val cleaned = spokenText
            .replace(Regex("(?i)^\\s*(ei|oi|ola|olá)?\\s*(raphael|rafael|rapha|rafa)[,:\\s]*"), "")
            .trim()
            .ifBlank { spokenText.trim() }
        sendCommand(cleaned, speakResult = true, isFromVoice = true, ignoreBusyGuard = false)
    }

    fun sendDirectNotificationReply(key: String, replyText: String) {
        val res = notificationReader.replyToNotification(key, replyText)
        _statusToast.value = res.message
    }

    fun exportPdf(title: String, content: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                RaphaelToolbox.exportTextToPdfAndShare(context, title, content)
            }
            _statusToast.value = res.message
        }
    }

    fun exportMemoriesBackup() {
        viewModelScope.launch {
            val all = memoryRepository.getMemoriesSnapshot()
            val body = buildString {
                appendLine("BACKUP MEMÓRIA PERSISTENTE — RAPHAEL AI 1988004")
                appendLine("Total de registos: ${all.size}")
                appendLine()
                all.forEach { m ->
                    appendLine("[${m.category}] ${m.title} (Importância ${m.importance}/5)")
                    appendLine(m.content)
                    appendLine("---")
                }
            }
            val res = withContext(Dispatchers.IO) {
                RaphaelToolbox.exportTextFileAndShare(context, "raphael_memorias_backup.txt", body)
            }
            _statusToast.value = res.message
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { RaphaelToolbox.clearAppTempCache(context) }
            val kb = freed / 1024L
            _statusToast.value = "Cache temporário limpo (${kb} KB libertados) — app mais leve!"
            refreshDeviceState()
        }
    }

    fun triggerDailyBriefing() {
        sendCommand("briefing do dia", speakResult = true)
    }

    // Settings updates
    fun updateUserTitle(title: String) {
        viewModelScope.launch { config.updateSettings { it.copy(userTitle = title) } }
    }

    fun updateLanguage(lang: String) {
        viewModelScope.launch { config.updateSettings { it.copy(languageTag = lang) } }
    }

    fun updateProvider(provider: AiProviderType) {
        viewModelScope.launch { config.updateSettings { it.copy(activeProvider = provider) } }
    }

    fun updatePollinationsConfig(apiKey: String, textModel: String, imageModel: String) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    pollinationsApiKey = apiKey,
                    pollinationsTextModel = textModel.ifBlank { "openai" },
                    pollinationsImageModel = imageModel.ifBlank { "flux" }
                )
            }
            _statusToast.value = "Configuração Pollinations guardada."
        }
    }

    fun updateThirdPartyConfig(name: String, endpoint: String, apiKey: String, model: String) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    thirdPartyName = name.ifBlank { "Provedor Externo" },
                    thirdPartyEndpoint = endpoint.trim(),
                    thirdPartyApiKey = apiKey.trim(),
                    thirdPartyModel = model.trim()
                )
            }
            _statusToast.value = "Terceiro provedor guardado com segurança."
        }
    }

    fun updateVoiceTuning(pitch: Float, rate: Float, wakeWord: Boolean, voiceEnabled: Boolean, autoSpeak: Boolean) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    voicePitch = pitch,
                    voiceRate = rate,
                    wakeWordEnabled = wakeWord,
                    voiceOutputEnabled = voiceEnabled,
                    autoSpeakResponses = autoSpeak
                )
            }
        }
    }

    fun updateVoiceCaptureMode(mode: VoiceCaptureMode) {
        viewModelScope.launch {
            config.updateSettings { it.copy(voiceCaptureMode = mode) }
            val current = config.currentSettings()
            if (current.continuousListening && deviceController.hasPermission(android.Manifest.permission.RECORD_AUDIO)) {
                RaphaelVoiceService.startContinuous(context)
            }
            _statusToast.value = "Motor vocal definido: ${mode.label}"
        }
    }

    fun updatePalette(palette: HologramThemePalette) {
        viewModelScope.launch { config.updateSettings { it.copy(hologramPalette = palette) } }
    }

    fun updateConfirmSensitive(confirm: Boolean) {
        viewModelScope.launch { config.updateSettings { it.copy(confirmSensitiveActions = confirm) } }
    }

    fun updateDoubleClapWake(enabled: Boolean) {
        viewModelScope.launch {
            config.updateSettings { it.copy(doubleClapWakeEnabled = enabled) }
            val current = config.currentSettings()
            if (enabled && current.continuousListening && deviceController.hasPermission(android.Manifest.permission.RECORD_AUDIO)) {
                RaphaelVoiceService.startContinuous(context)
            }
            _statusToast.value = if (enabled) {
                "Despertar com palmas duplas ativado!"
            } else {
                "Despertar com palmas duplas desativado."
            }
        }
    }

    fun updateAutoLearnImportantMessages(enabled: Boolean) {
        viewModelScope.launch {
            config.updateSettings { it.copy(autoLearnImportantMessages = enabled) }
            _statusToast.value = if (enabled) {
                "Aprendizagem de mensagens importantes ativada (senhas/OTP sempre ignorados)."
            } else {
                "Aprendizagem automática de notificações pausada."
            }
        }
    }

    fun updateCustomSystemRules(rules: String) {
        viewModelScope.launch {
            config.updateSettings { it.copy(customSystemRules = rules.trim().take(2500)) }
            _statusToast.value = "Regras ao vivo do Criador aplicadas imediatamente (memória mantida intacta!)."
        }
    }

    fun updateAgentRoleProvider(role: String, providerName: String) {
        viewModelScope.launch {
            config.updateSettings { s ->
                when (role) {
                    "CHAT" -> s.copy(chatProvider = providerName)
                    "RESEARCH" -> s.copy(researchProvider = providerName)
                    "AUTOMATION" -> s.copy(automationProvider = providerName)
                    "MEDIA" -> s.copy(mediaProvider = providerName)
                    "ANALYSIS" -> s.copy(analysisProvider = providerName)
                    else -> s
                }
            }
            _statusToast.value = "IA especializada atualizada para $role → $providerName."
        }
    }

    fun exportFullJsonBackup() {
        viewModelScope.launch {
            val all = memoryRepository.getMemoriesSnapshot()
            val s = config.currentSettings()
            val json = org.json.JSONObject().apply {
                put("app", "RAPHAEL AI 1988004")
                put("version", "4.1")
                put("exportedAtMs", System.currentTimeMillis())
                put("customSystemRules", s.customSystemRules)
                val memArr = org.json.JSONArray()
                all.forEach { m ->
                    memArr.put(
                        org.json.JSONObject().apply {
                            put("category", m.category)
                            put("title", m.title)
                            put("content", m.content)
                            put("importance", m.importance)
                        }
                    )
                }
                put("memories", memArr)
            }.toString(2)
            val res = withContext(Dispatchers.IO) {
                RaphaelToolbox.exportTextFileAndShare(context, "raphael_backup_v4_1.json", json)
            }
            _statusToast.value = res.message
        }
    }

    fun updateRoboticVoice(enabled: Boolean) {
        viewModelScope.launch {
            config.updateSettings { it.copy(roboticVoiceEnabled = enabled) }
            _statusToast.value = if (enabled) {
                "Voz robótica sintética ativada."
            } else {
                "Voz robótica desativada (modo padrão)."
            }
        }
    }

    fun updateHideInstallSetupBanner(hide: Boolean) {
        viewModelScope.launch {
            config.updateSettings { it.copy(hideInstallSetupBanner = hide) }
            _statusToast.value = if (hide) {
                "Configuração de instalação ocultada. Pode reativar em Sistema > Configurações."
            } else {
                "Configuração de instalação reativada no ecrã inicial."
            }
        }
    }

    fun toggleOfflineAiMode(enabled: Boolean) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    offlineAiMode = enabled,
                    voiceCaptureMode = if (enabled) VoiceCaptureMode.VOSK_OFFLINE else it.voiceCaptureMode
                )
            }
            if (deviceController.hasPermission(android.Manifest.permission.RECORD_AUDIO)) {
                RaphaelVoiceService.startContinuous(context)
            }
            val hasVosk = VoskOfflineSpeechManager.hasAnyInstalledModel(context)
            _statusToast.value = when {
                enabled && hasVosk -> "Modo 100% Offline ATIVADO (Voz Vosk + IA Local + TTS Local)."
                enabled -> "Modo 100% Offline ATIVADO! Baixe a Voz Vosk (~31 MB) para falar sem internet."
                else -> "Modo Online reativado (com fallback automático offline)."
            }
        }
    }

    fun selectVoskModelId(modelId: String) {
        viewModelScope.launch {
            config.updateSettings { it.copy(voskModelId = modelId, voiceCaptureMode = VoiceCaptureMode.VOSK_OFFLINE) }
            if (VoskOfflineSpeechManager.isModelInstalled(context, modelId) &&
                deviceController.hasPermission(android.Manifest.permission.RECORD_AUDIO)
            ) {
                RaphaelVoiceService.startContinuous(context)
            }
            val spec = VoskOfflineSpeechManager.modelSpecFor(modelId)
            _statusToast.value = "Idioma da voz offline definido: ${spec.label}"
        }
    }

    fun downloadVoskModel(modelId: String) {
        viewModelScope.launch {
            val res = VoskOfflineSpeechManager.downloadAndInstallModel(context, modelId)
            res.onSuccess { msg ->
                config.updateSettings { it.copy(voskModelId = modelId, voiceCaptureMode = VoiceCaptureMode.VOSK_OFFLINE) }
                _statusToast.value = msg
                if (deviceController.hasPermission(android.Manifest.permission.RECORD_AUDIO)) {
                    RaphaelVoiceService.startContinuous(context)
                }
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Erro ao baixar o pacote de voz offline."
            }
        }
    }

    fun cancelVoskDownload() {
        VoskOfflineSpeechManager.cancelActiveDownload()
    }

    fun deleteVoskModel(modelId: String) {
        viewModelScope.launch {
            VoskOfflineSpeechManager.deleteModel(context, modelId)
            _statusToast.value = "Pacote de voz offline removido."
        }
    }

    fun saveFreeAiProviderConfig(type: AiProviderType, apiKey: String, model: String) {
        viewModelScope.launch {
            val cleanKey = sanitizeApiKey(apiKey)
            val cleanModel = CurrentModelDefaults.upgradeIfDeprecated(type, model)
            config.updateSettings { s ->
                when (type) {
                    AiProviderType.GEMINI_REST -> s.copy(geminiApiKey = cleanKey, geminiModel = cleanModel)
                    AiProviderType.OPENAI -> s.copy(openAiApiKey = cleanKey, openAiModel = cleanModel)
                    AiProviderType.XAI_GROK -> s.copy(xaiApiKey = cleanKey, xaiModel = cleanModel)
                    AiProviderType.GROQ -> s.copy(groqApiKey = cleanKey, groqModel = cleanModel)
                    AiProviderType.OPENROUTER -> s.copy(openRouterApiKey = cleanKey, openRouterModel = cleanModel)
                    AiProviderType.MISTRAL -> s.copy(mistralApiKey = cleanKey, mistralModel = cleanModel)
                    AiProviderType.HUGGINGFACE -> s.copy(huggingFaceApiKey = cleanKey, huggingFaceModel = cleanModel)
                    AiProviderType.POLLINATIONS -> s.copy(pollinationsApiKey = cleanKey, pollinationsTextModel = model.trim().ifBlank { "openai" })
                    else -> s
                }
            }
            _statusToast.value = "${type.displayName.substringBefore(" (")} guardado e ligado ao chat principal."
        }
    }

    fun saveProviderModel(type: AiProviderType, model: String) {
        val clean = model.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            config.updateSettings { s ->
                when (type) {
                    AiProviderType.GEMINI_REST -> s.copy(geminiModel = clean)
                    AiProviderType.OPENAI -> s.copy(openAiModel = clean)
                    AiProviderType.XAI_GROK -> s.copy(xaiModel = clean)
                    AiProviderType.GROQ -> s.copy(groqModel = clean)
                    AiProviderType.OPENROUTER -> s.copy(openRouterModel = clean)
                    AiProviderType.MISTRAL -> s.copy(mistralModel = clean)
                    AiProviderType.HUGGINGFACE -> s.copy(huggingFaceModel = clean)
                    else -> s
                }
            }
            _statusToast.value = "Modelo de ${type.displayName} definido para $clean."
        }
    }

    fun refreshLiveModels(type: AiProviderType) {
        viewModelScope.launch {
            _isLoadingModels.value = true
            try {
                val s = config.currentSettings()
                val models = orchestrator.discoverModelsFor(type, s, forceRefresh = true)
                _liveModels.value = _liveModels.value + (type to models)
                if (models.isNotEmpty()) {
                    _statusToast.value = "${models.size} modelos atuais encontrados para ${type.displayName}."
                } else {
                    _statusToast.value = "Não foi possível listar modelos de ${type.displayName}."
                }
            } finally {
                _isLoadingModels.value = false
            }
        }
    }

    fun saveProviderKeyOnly(type: AiProviderType, apiKey: String) {
        saveKeyAndSelectProvider(type, apiKey, selectIfNotBlank = false)
    }

    private fun extractWorkedModelFromStatus(message: String): String? =
        Regex("\\(([^)]+)\\)!$").find(message)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }

    private suspend fun persistProviderModelNow(type: AiProviderType, model: String) {
        val clean = model.trim()
        if (clean.isEmpty()) return
        config.updateSettings { s ->
            when (type) {
                AiProviderType.GEMINI_REST -> s.copy(geminiModel = clean)
                AiProviderType.OPENAI -> s.copy(openAiModel = clean)
                AiProviderType.XAI_GROK -> s.copy(xaiModel = clean)
                AiProviderType.GROQ -> s.copy(groqModel = clean)
                AiProviderType.OPENROUTER -> s.copy(openRouterModel = clean)
                AiProviderType.MISTRAL -> s.copy(mistralModel = clean)
                AiProviderType.HUGGINGFACE -> s.copy(huggingFaceModel = clean)
                else -> s
            }
        }
    }

    fun saveKeyAndSelectProvider(type: AiProviderType, apiKey: String, selectIfNotBlank: Boolean = true) {
        viewModelScope.launch {
            val cleanKey = sanitizeApiKey(apiKey)
            val cacheTag = if (type == AiProviderType.GEMINI_REST) "gemini" else type.name.lowercase()
            LiveModelDiscovery.clearFor(cacheTag)
            config.updateSettings { s ->
                val updated = when (type) {
                    AiProviderType.GEMINI_REST -> s.copy(geminiApiKey = cleanKey, geminiModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.geminiModel))
                    AiProviderType.OPENAI -> s.copy(openAiApiKey = cleanKey, openAiModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.openAiModel))
                    AiProviderType.XAI_GROK -> s.copy(xaiApiKey = cleanKey, xaiModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.xaiModel))
                    AiProviderType.OPENROUTER -> s.copy(openRouterApiKey = cleanKey, openRouterModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.openRouterModel))
                    AiProviderType.GROQ -> s.copy(groqApiKey = cleanKey, groqModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.groqModel))
                    AiProviderType.MISTRAL -> s.copy(mistralApiKey = cleanKey, mistralModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.mistralModel))
                    AiProviderType.HUGGINGFACE -> s.copy(huggingFaceApiKey = cleanKey, huggingFaceModel = CurrentModelDefaults.upgradeIfDeprecated(type, s.huggingFaceModel))
                    else -> s
                }
                if (selectIfNotBlank && cleanKey.isNotBlank()) updated.copy(activeProvider = type) else updated
            }
            if (cleanKey.isNotBlank()) {
                _isTestingKeyless.value = true
                try {
                    val s = config.currentSettings()
                    val res = orchestrator.testProviderConnection(type, s)
                    val discovered = orchestrator.discoverModelsFor(type, s, forceRefresh = false)
                    if (discovered.isNotEmpty()) {
                        _liveModels.value = _liveModels.value + (type to discovered)
                    }
                    val workedModel = if (res.first) extractWorkedModelFromStatus(res.second) else null
                    if (!workedModel.isNullOrBlank()) {
                        persistProviderModelNow(type, workedModel)
                    } else if (!res.first && discovered.isNotEmpty()) {
                        persistProviderModelNow(type, discovered.first())
                    }
                    _keylessStatus.value = res
                    _keyDiagnostics.value = _keyDiagnostics.value + (type.displayName to res)
                    _statusToast.value = res.second
                } finally {
                    _isTestingKeyless.value = false
                }
            } else {
                _liveModels.value = _liveModels.value - type
                _keylessStatus.value = null
                _statusToast.value = "Chave de ${type.displayName} removida."
            }
        }
    }

    fun saveWebSearchKey(apiKey: String) {
        viewModelScope.launch {
            val clean = sanitizeApiKey(apiKey)
            config.updateSettings { it.copy(webSearchApiKey = clean) }
            _statusToast.value = if (clean.isNotBlank()) {
                "Chave de busca na web guardada."
            } else {
                "Chave de busca na web removida (usando Wikipédia + DuckDuckGo)."
            }
        }
    }

    fun testActiveProvider() {
        viewModelScope.launch {
            _isTestingKeyless.value = true
            try {
                val t = withContext(Dispatchers.IO) { deviceController.getTelemetry() }
                if (t.networkStatus.contains("Sem ligação", ignoreCase = true)) {
                    val offline = false to "Sem ligação à internet neste telemóvel."
                    _keylessStatus.value = offline
                    _statusToast.value = offline.second
                    return@launch
                }
                val s = config.currentSettings()
                val effectiveType = when {
                    s.activeProvider != AiProviderType.POLLINATIONS -> s.activeProvider
                    s.geminiApiKey.isNotBlank() -> AiProviderType.GEMINI_REST
                    s.openAiApiKey.isNotBlank() -> AiProviderType.OPENAI
                    s.xaiApiKey.isNotBlank() -> AiProviderType.XAI_GROK
                    s.openRouterApiKey.isNotBlank() -> AiProviderType.OPENROUTER
                    s.groqApiKey.isNotBlank() -> AiProviderType.GROQ
                    else -> AiProviderType.POLLINATIONS
                }
                val res = orchestrator.testProviderConnection(effectiveType, s)
                if (res.first) {
                    val workedModel = extractWorkedModelFromStatus(res.second)
                    if (!workedModel.isNullOrBlank()) {
                        persistProviderModelNow(effectiveType, workedModel)
                    }
                }
                _keylessStatus.value = res
                _keyDiagnostics.value = _keyDiagnostics.value + (effectiveType.displayName to res)
                _statusToast.value = res.second
            } finally {
                _isTestingKeyless.value = false
            }
        }
    }

    fun runKeyDiagnostics() {
        viewModelScope.launch {
            _isDiagnosingKeys.value = true
            try {
                val t = withContext(Dispatchers.IO) { deviceController.getTelemetry() }
                if (t.networkStatus.contains("Sem ligação", ignoreCase = true)) {
                    _keyDiagnostics.value = mapOf("Internet" to (false to "Sem ligação à internet neste telemóvel."))
                    _statusToast.value = "Sem ligação à internet."
                    return@launch
                }
                val s = config.currentSettings()
                val map = orchestrator.diagnoseAllKeys(s)
                _keyDiagnostics.value = map
                val okCount = map.values.count { it.first }
                _statusToast.value = "Diagnóstico concluído: $okCount/${map.size} serviço(s) a funcionar."
            } finally {
                _isDiagnosingKeys.value = false
            }
        }
    }

    fun testFreeAiProvider(type: AiProviderType, draftKey: String, draftModel: String) {
        viewModelScope.launch {
            _aiTestingProviders.value = _aiTestingProviders.value + type
            try {
                val base = config.currentSettings()
                val k = sanitizeApiKey(draftKey)
                val m = CurrentModelDefaults.upgradeIfDeprecated(type, draftModel)
                val patched = when (type) {
                    AiProviderType.GEMINI_REST -> base.copy(geminiApiKey = k, geminiModel = m)
                    AiProviderType.OPENAI -> base.copy(openAiApiKey = k, openAiModel = m)
                    AiProviderType.XAI_GROK -> base.copy(xaiApiKey = k, xaiModel = m)
                    AiProviderType.GROQ -> base.copy(groqApiKey = k, groqModel = m)
                    AiProviderType.OPENROUTER -> base.copy(openRouterApiKey = k, openRouterModel = m)
                    AiProviderType.MISTRAL -> base.copy(mistralApiKey = k, mistralModel = m)
                    AiProviderType.HUGGINGFACE -> base.copy(huggingFaceApiKey = k, huggingFaceModel = m)
                    AiProviderType.POLLINATIONS -> base.copy(pollinationsApiKey = k, pollinationsTextModel = draftModel.trim().ifBlank { "openai" })
                    else -> base
                }
                val result = orchestrator.testProviderConnection(type, patched)
                _aiTestResults.value = _aiTestResults.value + (type to result)
                _statusToast.value = result.second
            } finally {
                _aiTestingProviders.value = _aiTestingProviders.value - type
            }
        }
    }

    fun saveNeuralTtsConfig(enabled: Boolean, endpoint: String, apiKey: String, voiceId: String, model: String) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    neuralTtsEnabled = enabled,
                    ttsApiEndpoint = endpoint.trim(),
                    ttsApiKey = apiKey.trim(),
                    ttsVoiceId = voiceId.trim(),
                    ttsModel = model.trim().ifBlank { "tts-1" }
                )
            }
            _statusToast.value = if (enabled) "Voz neural ativada (com fallback instantâneo local)." else "Configuração de voz neural guardada."
        }
    }

    fun openAndroidTtsSettings() {
        RaphaelVoiceService.openAndroidTtsSettings(context)
    }

    fun selectKeylessAreaModel(area: KeylessArea, modelId: String) {
        viewModelScope.launch {
            config.updateSettings { s ->
                when (area) {
                    KeylessArea.CONVERSA -> s.copy(chatModelPrimary = modelId, pollinationsTextModel = modelId)
                    KeylessArea.CODIGO -> s.copy(codeModelPrimary = modelId)
                    KeylessArea.IMAGEM -> s.copy(imageModelPrimary = modelId, pollinationsImageModel = modelId)
                    else -> s
                }
            }
            _statusToast.value = "Motor principal de ${area.label} atualizado para $modelId (sem chave)."
        }
    }

    fun selectKeylessVoiceEngine(engine: KeylessVoiceEngine) {
        viewModelScope.launch {
            config.updateSettings { it.copy(keylessVoiceEngine = engine) }
            _statusToast.value = "Voz definida: ${engine.label}"
        }
    }

    fun testKeylessNetwork() {
        viewModelScope.launch {
            _isTestingKeyless.value = true
            try {
                val settings = config.currentSettings()
                val res = orchestrator.testProviderConnection(AiProviderType.POLLINATIONS, settings)
                _keylessStatus.value = res
                _statusToast.value = res.second
            } finally {
                _isTestingKeyless.value = false
            }
        }
    }

    fun saveOptionalIntegrations(
        geminiKey: String,
        groqKey: String,
        openRouterKey: String,
        ollamaUrl: String,
        ollamaModel: String,
        huggingFaceKey: String,
        edgeTtsUrl: String,
        elevenKey: String,
        elevenVoiceId: String
    ) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    geminiApiKey = sanitizeApiKey(geminiKey),
                    groqApiKey = sanitizeApiKey(groqKey),
                    openRouterApiKey = sanitizeApiKey(openRouterKey),
                    ollamaBaseUrl = ollamaUrl.trim(),
                    ollamaModel = ollamaModel.trim().ifBlank { "llama3.2" },
                    huggingFaceApiKey = sanitizeApiKey(huggingFaceKey),
                    ttsApiEndpoint = edgeTtsUrl.trim(),
                    elevenLabsApiKey = sanitizeApiKey(elevenKey),
                    elevenLabsVoiceId = elevenVoiceId.trim().ifBlank { "pNInz6obpgDQGcFmaJgB" }
                )
            }
            _statusToast.value = "Integrações opcionais guardadas e ligadas ao Raphael!"
        }
    }

    fun saveSpecializedAgentKey(agentId: String, rawKey: String) {
        val clean = sanitizeApiKey(rawKey)
        viewModelScope.launch {
            config.updateSettings { s ->
                when (agentId.lowercase()) {
                    "suno" -> s.copy(sunoApiKey = clean)
                    "udio" -> s.copy(udioApiKey = clean)
                    "pollinations" -> s.copy(pollinationsApiKey = clean)
                    "huggingface" -> s.copy(huggingFaceApiKey = clean)
                    "kling" -> s.copy(klingApiKey = clean)
                    "runway" -> s.copy(runwayApiKey = clean)
                    "groq" -> s.copy(groqApiKey = clean)
                    "openrouter" -> s.copy(openRouterApiKey = clean)
                    "tavily" -> s.copy(tavilySearchApiKey = clean, webSearchApiKey = clean.ifBlank { s.webSearchApiKey })
                    "brave" -> s.copy(braveSearchApiKey = clean, webSearchApiKey = clean.ifBlank { s.webSearchApiKey })
                    else -> s
                }
            }
            _statusToast.value = "Chave do agente ${agentId.uppercase()} guardada!"
        }
    }

    fun verifyCreatorCodeInput(input: String): Boolean {
        val hash = settings.value.creatorCodeHash
        return if (CreatorSecurityManager.verifyCode(input, hash)) {
            CreatorSecurityManager.markVerified()
            _statusToast.value = "Criador verificado! Lealdade absoluta ativada."
            true
        } else {
            _statusToast.value = "Código incorreto. Acesso de Criador recusado."
            false
        }
    }

    fun lockCreatorSession() {
        CreatorSecurityManager.lockSession()
        _statusToast.value = "Sessão do Criador bloqueada."
    }

    fun updateRemoteBlocklistUrl(url: String) {
        viewModelScope.launch {
            config.updateSettings { it.copy(remoteBlocklistUrl = url.trim()) }
            _statusToast.value = "URL de controlo remoto guardada."
        }
    }

    fun checkRemoteBlocklistNow() {
        viewModelScope.launch {
            val res = CreatorSecurityManager.checkRemoteBlocklist(config)
            _statusToast.value = res.fold(
                onSuccess = { blocked -> if (blocked) "Cópia bloqueada pela lista remota!" else "Cópia autorizada." },
                onFailure = { it.localizedMessage ?: "Falha ao verificar controlo remoto." }
            )
        }
    }

    fun setLocalCopyBlocked(blocked: Boolean) {
        viewModelScope.launch {
            CreatorSecurityManager.setLocalCopyBlocked(config, blocked)
            _statusToast.value = if (blocked) "Esta cópia foi bloqueada." else "Cópia desbloqueada pelo Criador."
        }
    }

    // --- Raphael Simões 4: 3D Workshop, ElevenLabs Free Voices, 2-Result Search & Accessibility ---

    fun updateDarkMode(enabled: Boolean) {
        viewModelScope.launch { config.updateSettings { it.copy(darkModeEnabled = enabled) } }
    }

    fun updateLargeText(enabled: Boolean) {
        viewModelScope.launch { config.updateSettings { it.copy(largeTextEnabled = enabled) } }
    }

    fun updateLiveCaptions(enabled: Boolean) {
        viewModelScope.launch { config.updateSettings { it.copy(liveCaptionsEnabled = enabled) } }
    }

    fun updateHandGestureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            config.updateSettings { it.copy(handGestureEnabled = enabled) }
            _statusToast.value = if (enabled) {
                "Controle com gesto de mão ATIVADO!"
            } else {
                "Controle com gesto de mão desligado."
            }
        }
    }

    fun setActiveCarReferenceUri(uri: String) {
        _activeCarReferenceUri.value = uri
        _statusToast.value = "Imagem enviada como referência para a Oficina 3D!"
    }

    fun saveMechanicalProject(
        name: String,
        colorHex: String,
        wheelStyle: String,
        engineType: String,
        isAssembled: Boolean,
        xRayEnabled: Boolean,
        referenceUri: String
    ) {
        viewModelScope.launch {
            memoryRepository.saveMechanicalProject(
                com.example.data.MechanicalProjectEntity(
                    name = name,
                    carColorHex = colorHex,
                    wheelStyle = wheelStyle,
                    engineType = engineType,
                    explodedAmount = if (isAssembled) 0f else 1f,
                    xRayEnabled = xRayEnabled,
                    referenceImageUri = referenceUri
                )
            )
            // Remember user's preferred mechanical build style automatically!
            memoryRepository.saveMemory(
                category = "PROJETO_3D",
                title = "Carro Favorito: $name",
                content = "Cor $colorHex • Motor $engineType • Rodas $wheelStyle",
                importance = 4
            )
            _statusToast.value = "Projeto '$name' salvo na memória!"
        }
    }

    fun deleteMechanicalProject(project: com.example.data.MechanicalProjectEntity) {
        viewModelScope.launch {
            memoryRepository.deleteMechanicalProject(project)
            _statusToast.value = "Projeto '${project.name}' removido."
        }
    }

    fun runTwoResultSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val items = com.example.ai.TwoResultSearchEngine.searchExactlyTwo(query)
                _twoResultItems.value = items
                if (items.isNotEmpty()) {
                    _statusToast.value = "2 resultados prontos com imagem e link!"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAndTestElevenLabsKey(rawKey: String) {
        val clean = sanitizeApiKey(rawKey)
        viewModelScope.launch {
            _isLoadingElevenLabsVoices.value = true
            config.updateSettings { it.copy(elevenLabsApiKey = clean) }
            try {
                val result = com.example.voice.ElevenLabsClient.fetchAvailableVoices(clean)
                _elevenLabsStatus.value = result.message
                _elevenLabsVoices.value = result.voices
                if (result.success && result.voices.isNotEmpty()) {
                    val curId = config.currentSettings().elevenLabsVoiceId
                    val chosen = result.voices.firstOrNull { it.voiceId == curId } ?: result.voices.first()
                    config.updateSettings {
                        it.copy(
                            elevenLabsVoiceId = chosen.voiceId,
                            elevenLabsVoiceName = chosen.name,
                            keylessVoiceEngine = KeylessVoiceEngine.ELEVENLABS
                        )
                    }
                    _statusToast.value = "${result.voices.size} vozes ElevenLabs carregadas!"
                } else {
                    _statusToast.value = result.message
                }
            } finally {
                _isLoadingElevenLabsVoices.value = false
            }
        }
    }

    fun previewElevenLabsVoice(voice: com.example.voice.ElevenLabsVoiceItem) {
        viewModelScope.launch {
            val apiKey = config.currentSettings().elevenLabsApiKey
            com.example.voice.ElevenLabsClient.playVoicePreviewOrSample(context, apiKey, voice) { msg ->
                _elevenLabsStatus.value = msg
            }
        }
    }

    fun chooseElevenLabsVoice(voice: com.example.voice.ElevenLabsVoiceItem) {
        viewModelScope.launch {
            config.updateSettings {
                it.copy(
                    elevenLabsVoiceId = voice.voiceId,
                    elevenLabsVoiceName = voice.name,
                    keylessVoiceEngine = KeylessVoiceEngine.ELEVENLABS
                )
            }
            _elevenLabsStatus.value = "Voz oficial do Raphael definida: ${voice.name}!"
            _statusToast.value = "Voz escolhida: ${voice.name}"
        }
    }

    fun usePhoneVoiceFallback() {
        viewModelScope.launch {
            com.example.voice.ElevenLabsClient.stopPreview()
            config.updateSettings { it.copy(keylessVoiceEngine = KeylessVoiceEngine.ANDROID_LOCAL) }
            _elevenLabsStatus.value = "A usar a voz normal do celular como principal."
            _statusToast.value = "Voz do celular ativada."
        }
    }
}
