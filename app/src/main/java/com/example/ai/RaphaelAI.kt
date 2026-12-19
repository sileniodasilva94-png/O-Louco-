package com.example.ai

import android.graphics.Bitmap
import com.example.config.RaphaelConfig
import com.example.config.RaphaelSettings
import com.example.core.DeviceController
import com.example.core.MapsNavigator
import com.example.core.NotificationReader
import com.example.core.PendingSensitiveAction
import com.example.core.SecretaryManager
import com.example.core.SensitiveActionType
import com.example.data.MemoryRepository
import com.example.security.CreatorSecurityManager
import com.example.system.RaphaelControleAndroid
import com.example.system.RaphaelToolbox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class RaphaelAI(
    private val config: RaphaelConfig,
    private val memoryRepository: MemoryRepository,
    private val offlineComandos: OfflineComandos,
    private val orchestrator: AIOrchestrator,
    private val deviceController: DeviceController,
    private val secretaryManager: SecretaryManager,
    private val mapsNavigator: MapsNavigator,
    private val notificationReader: NotificationReader? = null,
    private val offlineBrainEngine: OfflineBrainEngine? = null
) {
    private val _missionSteps = MutableStateFlow<List<MissionStep>>(emptyList())
    val missionSteps: StateFlow<List<MissionStep>> = _missionSteps.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingSensitiveAction?>(null)
    val pendingAction: StateFlow<PendingSensitiveAction?> = _pendingAction.asStateFlow()

    private val _geminiDemoNoticeVisible = MutableStateFlow(false)
    val geminiDemoNoticeVisible: StateFlow<Boolean> = _geminiDemoNoticeVisible.asStateFlow()

    suspend fun initialize() {
        memoryRepository.ensureCreatorBaselineMemories()
    }

    suspend fun transcribeVoiceAudio(wavBytes: ByteArray): AiTextResult {
        val settings = config.currentSettings()
        return orchestrator.transcribeVoiceWav(wavBytes, settings)
    }

    fun isGeminiReady(): Boolean = orchestrator.isGeminiReady()

    suspend fun handleUserCommand(
        rawText: String,
        forcedAgent: RaphaelAgent? = null
    ): OrchestratorOutput {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            return OrchestratorOutput(
                text = "Aguardo a sua instrução.",
                primaryAgent = RaphaelAgent.VOZ,
                providerName = "LOCAL"
            )
        }

        val settings = config.currentSettings()

        // 0. Creator secret code check (works online AND offline, never echoes raw code in chat history)
        val isCodeInput = CreatorSecurityManager.containsCreatorCode(trimmed, settings.creatorCodeHash)
        if (isCodeInput) {
            val isExactCodeOnly = trimmed.replace(Regex("[^0-9]"), "").length in 6..10
            CreatorSecurityManager.markVerified()
            if (isExactCodeOnly) {
                memoryRepository.addChatMessage(
                    role = "USER",
                    content = "[Código do Criador verificado]",
                    agentTag = "SEGURANÇA",
                    providerTag = "VERIFICADO"
                )
                val loyaltyMsg = "Confirmado. Aviso: Reconhecimento concluído com sucesso.\n\n" +
                    "Bem-vindo de volta, meu Senhor ${settings.userTitle}. Silenio da Silva — único Criador legítimo.\n\n" +
                    "Todos os subsistemas, agentes especializados, painel de chaves e controlo de cópias transferidas encontram-se desbloqueados sob a sua vontade absoluta. Em que posso servi-lo hoje, Mestre?"
                memoryRepository.addChatMessage(
                    role = "RAPHAEL",
                    content = loyaltyMsg,
                    agentTag = "CRIADOR VERIFICADO",
                    providerTag = "LEALDADE ABSOLUTA"
                )
                return OrchestratorOutput(
                    text = loyaltyMsg,
                    primaryAgent = RaphaelAgent.PESSOAL,
                    providerName = "LEALDADE ABSOLUTA"
                )
            }
        }

        memoryRepository.addChatMessage(
            role = "USER",
            content = trimmed,
            agentTag = "UTILIZADOR",
            providerTag = "VOZ/TEXTO"
        )

        // 0.5 Direct Play Store / VidMate / Smart Play download & launch intents
        val lowerCmd = trimmed.lowercase()
        val androidCtrl = deviceController as? RaphaelControleAndroid
        if (androidCtrl != null) {
            if (lowerCmd.contains("play store") || lowerCmd.contains("playstore") || lowerCmd.contains("baixar app")) {
                val query = trimmed.replace(Regex("(?i)(abrir|abre|procura|procurar|busca|buscar|baixa|baixar|instala|instalar|na|no|o|a|app|play\\s*store|playstore)"), " ").trim()
                val res = androidCtrl.openPlayStoreSearch(query)
                memoryRepository.addChatMessage("RAPHAEL", res.message, "CONTROLO ANDROID", "LOCAL")
                return OrchestratorOutput(res.message, RaphaelAgent.PESSOAL, "LOCAL")
            }
            if (lowerCmd.contains("vidmate") || lowerCmd.contains("vid mate")) {
                val res = androidCtrl.openVidMate()
                memoryRepository.addChatMessage("RAPHAEL", res.message, "CONTROLO ANDROID", "LOCAL")
                return OrchestratorOutput(res.message, RaphaelAgent.PESSOAL, "LOCAL")
            }
            if (lowerCmd.contains("smart play") || lowerCmd.contains("smartplay")) {
                val res = androidCtrl.openSmartPlay()
                memoryRepository.addChatMessage("RAPHAEL", res.message, "CONTROLO ANDROID", "LOCAL")
                return OrchestratorOutput(res.message, RaphaelAgent.PESSOAL, "LOCAL")
            }
        }

        // Automatically learn preferences/facts from user conversation
        RaphaelToolbox.extractLearnableFact(trimmed)?.let { (cat, encoded) ->
            val parts = encoded.split("|", limit = 2)
            val title = parts.getOrNull(0).orEmpty()
            val content = parts.getOrNull(1).orEmpty()
            if (title.isNotBlank() && content.isNotBlank()) {
                val existing = memoryRepository.getMemoriesSnapshot()
                if (existing.none { it.content.equals(content, ignoreCase = true) }) {
                    memoryRepository.saveMemory(cat, title, content, importance = 4)
                }
            }
        }

        // 1. Try deterministic offline/Android commands first unless user explicitly forced an AI agent
        if (forcedAgent == null) {
            when (val local = offlineComandos.tryExecute(trimmed, settings)) {
                is OfflineResolution.Handled -> {
                    memoryRepository.addChatMessage(
                        role = "RAPHAEL",
                        content = local.responseText,
                        agentTag = local.agentTag,
                        providerTag = "LOCAL"
                    )
                    return OrchestratorOutput(
                        text = local.responseText,
                        primaryAgent = RaphaelAgent.PESSOAL,
                        providerName = "LOCAL"
                    )
                }

                is OfflineResolution.NeedsConfirmation -> {
                    _pendingAction.value = local.pendingAction
                    memoryRepository.addChatMessage(
                        role = "RAPHAEL",
                        content = local.promptText,
                        agentTag = "SEGURANÇA",
                        providerTag = "LOCAL"
                    )
                    return OrchestratorOutput(
                        text = local.promptText,
                        primaryAgent = RaphaelAgent.PESSOAL,
                        providerName = "LOCAL"
                    )
                }

                OfflineResolution.NotLocal -> Unit
            }
        }

        // 2. Completely offline AI brain (when Offline Mode is forced OR device has no internet)
        val isDeviceOffline = deviceController.getTelemetry().networkStatus.contains("Sem ligação", ignoreCase = true)
        if ((settings.offlineAiMode || isDeviceOffline) && offlineBrainEngine != null) {
            _missionSteps.value = emptyList()
            val offlineOut = offlineBrainEngine.respond(
                userInput = trimmed,
                settings = settings,
                forcedAgent = forcedAgent,
                isForcedOfflineMode = settings.offlineAiMode
            )
            memoryRepository.addChatMessage(
                role = "RAPHAEL",
                content = offlineOut.text,
                agentTag = offlineOut.primaryAgent.title.uppercase(),
                providerTag = offlineOut.providerName,
                mediaStatus = offlineOut.mediaStatus
            )
            return offlineOut
        }

        // 3. Delegate to Central AI Orchestrator (Gemini / user keys / keyless fallback)
        _missionSteps.value = emptyList()
        val rawOutput = orchestrator.processTextOrMission(
            userInput = trimmed,
            settings = settings,
            forcedAgent = forcedAgent,
            onStepProgress = { steps -> _missionSteps.value = steps }
        )
        _geminiDemoNoticeVisible.value = rawOutput.isDemoNotice

        // 4. Parse & execute any [ACAO:...] phone tasks emitted by the AI model
        val executedOutput = executeAiActionTags(rawOutput, settings)

        memoryRepository.addChatMessage(
            role = "RAPHAEL",
            content = executedOutput.text,
            agentTag = executedOutput.primaryAgent.title.uppercase(),
            providerTag = executedOutput.providerName,
            imageUrl = executedOutput.imageUrl,
            mediaStatus = executedOutput.mediaStatus,
            imageUrls = executedOutput.imageUrls
        )
        return executedOutput
    }

    private suspend fun executeAiActionTags(
        output: OrchestratorOutput,
        settings: RaphaelSettings
    ): OrchestratorOutput {
        val actionRegex = Regex("\\[ACAO:([^\\]]+)\\]")
        val matches = actionRegex.findAll(output.text).toList()
        if (matches.isEmpty()) return output

        val actionFeedbacks = mutableListOf<String>()
        for (match in matches) {
            val rawPayload = match.groupValues[1].trim()
            val cmd = rawPayload.substringBefore(":").trim().uppercase()
            val rest = rawPayload.substringAfter(":", "").trim()
            val parts = rest.split(":", limit = 3)
            val arg1 = parts.getOrNull(0)?.trim().orEmpty()
            val arg2 = parts.getOrNull(1)?.trim().orEmpty()

            when (cmd) {
                "ABRIR_APP" -> if (arg1.isNotBlank()) {
                    val res = deviceController.openAppByNameOrPackage(arg1)
                    actionFeedbacks.add(res.message)
                }
                "DEFINICOES" -> {
                    val res = deviceController.openSystemSettings(arg1.ifBlank { "main" })
                    if (!res.success) actionFeedbacks.add(res.message)
                }
                "CAMARA" -> deviceController.openCamera()
                "GALERIA" -> deviceController.openGallery()
                "NAVEGADOR" -> deviceController.openBrowser(RaphaelToolbox.normalizeUrl(rest))
                "SITE" -> deviceController.openBrowser(RaphaelToolbox.normalizeUrl(rest))
                "YOUTUBE" -> deviceController.openYouTube(rest.ifBlank { null })
                "CAST" -> actionFeedbacks.add(deviceController.openCastSettings().message)
                "LANTERNA" -> {
                    val on = arg1.equals("on", true) || arg1.equals("ligar", true)
                    actionFeedbacks.add(deviceController.toggleFlashlight(on).message)
                }
                "VOLUME" -> when {
                    arg1.equals("subir", true) -> actionFeedbacks.add(deviceController.adjustMediaVolume(1).message)
                    arg1.equals("descer", true) -> actionFeedbacks.add(deviceController.adjustMediaVolume(-1).message)
                    arg1.equals("silencio", true) -> actionFeedbacks.add(deviceController.setMediaMuted(true).message)
                }
                "MEMORIZAR" -> {
                    val memParts = rest.split("|", limit = 2)
                    val title = memParts.getOrNull(0)?.trim().orEmpty()
                    val content = memParts.getOrNull(1)?.trim().orEmpty()
                    if (title.isNotBlank() && content.isNotBlank()) {
                        memoryRepository.saveMemory("FATO", title, content, importance = 4)
                        actionFeedbacks.add("Guardado na memória: $title.")
                    }
                }
                "ALARME_HORA" -> {
                    val timeParts = arg1.split("h", ":")
                    val hour = timeParts.getOrNull(0)?.toIntOrNull()
                    val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
                    if (hour != null) {
                        actionFeedbacks.add(deviceController.setSystemAlarm(hour, minute, arg2.ifBlank { "Alarme Raphael" }).message)
                    }
                }
                "ALARME_MIN", "AGENDA" -> {
                    val min = arg1.toIntOrNull() ?: 15
                    val title = arg2.ifBlank { if (cmd == "AGENDA") "Compromisso Raphael" else "Alarme Raphael" }
                    val trigger = System.currentTimeMillis() + min * 60_000L
                    secretaryManager.createAgendaEvent(
                        title = title,
                        description = "Agendado por instrução IA",
                        location = "",
                        triggerAtMillis = trigger,
                        notify5MinBefore = min > 5 && cmd == "AGENDA",
                        isAlarm = cmd == "ALARME_MIN"
                    )
                    actionFeedbacks.add("Agendado \"$title\" para daqui a $min min.")
                }
                "TIMER_SEG" -> {
                    val sec = arg1.toIntOrNull() ?: 60
                    actionFeedbacks.add(deviceController.setSystemTimer(sec, arg2.ifBlank { "Temporizador Raphael" }).message)
                }
                "TAREFA" -> if (rest.isNotBlank()) {
                    secretaryManager.createTask(title = rest)
                    actionFeedbacks.add("Tarefa \"$rest\" adicionada.")
                }
                "NAVEGAR" -> if (rest.isNotBlank()) {
                    actionFeedbacks.add(mapsNavigator.navigateTo(rest).message)
                }
                "LIGAR" -> if (rest.isNotBlank()) {
                    if (settings.confirmSensitiveActions) {
                        _pendingAction.value = PendingSensitiveAction(
                            id = UUID.randomUUID().toString(),
                            title = "Confirmar Chamada",
                            description = "Preparar chamada para: $rest",
                            actionType = SensitiveActionType.DIAL_CALL,
                            target = rest
                        )
                    } else {
                        actionFeedbacks.add(deviceController.openPhoneDialer(rest).message)
                    }
                }
                "SMS" -> if (rest.isNotBlank()) {
                    val smsParts = rest.split("|", limit = 2)
                    val target = smsParts.getOrNull(0)?.trim().orEmpty()
                    val body = smsParts.getOrNull(1)?.trim().orEmpty()
                    if (target.isNotBlank()) {
                        if (settings.confirmSensitiveActions) {
                            _pendingAction.value = PendingSensitiveAction(
                                id = UUID.randomUUID().toString(),
                                title = "Confirmar Envio de SMS",
                                description = "Destinatário: $target" + if (body.isNotBlank()) "\nMensagem: $body" else "",
                                actionType = SensitiveActionType.PREPARE_SMS,
                                target = target,
                                payload = body
                            )
                        } else {
                            actionFeedbacks.add(deviceController.prepareSms(target, body).message)
                        }
                    }
                }
                "WHATSAPP" -> if (rest.isNotBlank()) {
                    val waParts = rest.split("|", limit = 2)
                    val target = waParts.getOrNull(0)?.trim().orEmpty()
                    val body = waParts.getOrNull(1)?.trim().orEmpty()
                    if (settings.confirmSensitiveActions) {
                        _pendingAction.value = PendingSensitiveAction(
                            id = UUID.randomUUID().toString(),
                            title = "Confirmar Mensagem WhatsApp",
                            description = "Destino: $target\nTexto: $body",
                            actionType = SensitiveActionType.OPEN_WHATSAPP,
                            target = target,
                            payload = body
                        )
                    } else {
                        actionFeedbacks.add(deviceController.openWhatsAppChat(target, body).message)
                    }
                }
                "EMAIL" -> if (rest.isNotBlank()) {
                    val mailParts = rest.split("|", limit = 3)
                    val to = mailParts.getOrNull(0)?.trim().orEmpty()
                    val subject = mailParts.getOrNull(1)?.trim().orEmpty()
                    val body = mailParts.getOrNull(2)?.trim().orEmpty()
                    if (settings.confirmSensitiveActions) {
                        _pendingAction.value = PendingSensitiveAction(
                            id = UUID.randomUUID().toString(),
                            title = "Confirmar E-mail",
                            description = "Para: $to\nAssunto: $subject\n\n$body",
                            actionType = SensitiveActionType.SEND_EMAIL,
                            target = to,
                            payload = "$subject|||$body"
                        )
                    } else {
                        actionFeedbacks.add(deviceController.composeEmail(to, subject, body).message)
                    }
                }
            }
        }

        val cleanedText = output.text.replace(actionRegex, "").replace(Regex("\\n{3,}"), "\n\n").trim()
        val combinedText = if (actionFeedbacks.isNotEmpty()) {
            listOf(cleanedText, actionFeedbacks.distinct().joinToString(" "))
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
        } else {
            cleanedText.ifBlank { "Tarefa executada no dispositivo, ${settings.userTitle}." }
        }
        return output.copy(text = combinedText)
    }

    suspend fun handleImageAnalysis(bitmap: Bitmap, question: String): OrchestratorOutput {
        val settings = config.currentSettings()
        val promptLabel = question.ifBlank { "Analisar imagem selecionada" }
        memoryRepository.addChatMessage(
            role = "USER",
            content = "[Imagem enviada] $promptLabel",
            agentTag = "VISÃO",
            providerTag = "MULTIMODAL"
        )
        val output = orchestrator.analyzeBitmap(bitmap, promptLabel, settings)
        _geminiDemoNoticeVisible.value = output.isDemoNotice
        memoryRepository.addChatMessage(
            role = "RAPHAEL",
            content = output.text,
            agentTag = output.primaryAgent.title.uppercase(),
            providerTag = output.providerName,
            mediaStatus = output.mediaStatus
        )
        return output
    }

    suspend fun confirmPendingSensitiveAction(approved: Boolean): String {
        val action = _pendingAction.value ?: return "Nenhuma ação pendente."
        _pendingAction.value = null
        val settings = config.currentSettings()

        val message = if (!approved) {
            "${settings.userTitle}, ação cancelada conforme a sua ordem."
        } else {
            val res = when (action.actionType) {
                SensitiveActionType.DIAL_CALL -> deviceController.openPhoneDialer(action.target)
                SensitiveActionType.PREPARE_SMS -> deviceController.prepareSms(action.target, action.payload)
                SensitiveActionType.OPEN_WHATSAPP -> deviceController.openWhatsAppChat(action.target, action.payload)
                SensitiveActionType.SEND_EMAIL -> {
                    val split = action.payload.split("|||", limit = 2)
                    deviceController.composeEmail(action.target, split.getOrNull(0).orEmpty(), split.getOrNull(1).orEmpty())
                }
                SensitiveActionType.REPLY_NOTIFICATION -> {
                    notificationReader?.replyToNotification(action.target, action.payload)
                        ?: deviceController.openAppByNameOrPackage("whatsapp")
                }
            }
            res.message
        }

        memoryRepository.addChatMessage(
            role = "RAPHAEL",
            content = message,
            agentTag = "SEGURANÇA",
            providerTag = "LOCAL"
        )
        return message
    }

    fun dismissDemoNotice() {
        _geminiDemoNoticeVisible.value = false
    }
}
