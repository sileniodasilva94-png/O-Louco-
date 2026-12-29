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
import kotlinx.coroutines.withTimeoutOrNull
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

        // 0.1 Universal Chained Multi-Task Execution ("tarefa 1 e depois tarefa 2 e depois tarefa 3")
        val lowerTrimmed = trimmed.lowercase().trim()
        val isTeachingRoutine = lowerTrimmed.startsWith("aprende") ||
            lowerTrimmed.startsWith("memoriza") || lowerTrimmed.startsWith("ensina")
        if (forcedAgent == null && !isTeachingRoutine &&
            (lowerTrimmed.contains(" e depois ") || lowerTrimmed.contains(" depois ") || trimmed.contains(";"))
        ) {
            val chainedParts = trimmed
                .split(Regex("(?i)\\s+e\\s+depois\\s+|\\s+depois\\s+|;"))
                .map { it.trim().trim('.') }
                .filter { it.length >= 3 }
                .take(5)
            if (chainedParts.size >= 2) {
                val results = mutableListOf<String>()
                for ((idx, part) in chainedParts.withIndex()) {
                    val subOut = when (val local = offlineComandos.tryExecute(part, settings)) {
                        is OfflineResolution.Handled -> local.responseText
                        is OfflineResolution.NeedsConfirmation -> {
                            _pendingAction.value = local.pendingAction
                            local.promptText
                        }
                        is OfflineResolution.RunRoutine -> {
                            val subMsgs = local.steps.mapNotNull { st ->
                                when (val r = offlineComandos.tryExecute(st, settings)) {
                                    is OfflineResolution.Handled -> r.responseText
                                    else -> null
                                }
                            }
                            if (subMsgs.isNotEmpty()) subMsgs.joinToString(" | ") else "Rotina executada"
                        }
                        OfflineResolution.NotLocal -> {
                            val subAi = orchestrator.processTextOrMission(
                                userInput = part,
                                settings = settings,
                                forcedAgent = null,
                                onStepProgress = {}
                            )
                            executeAiActionTags(subAi, settings).text.take(450)
                        }
                    }
                    results.add("${idx + 1}. $part\n   → $subOut")
                }
                val unified = "Executei ${chainedParts.size} tarefas de uma vez:\n\n" + results.joinToString("\n\n")
                memoryRepository.addChatMessage("RAPHAEL", unified, "EXECUÇÃO MÚLTIPLA", "LOCAL/IA")
                return OrchestratorOutput(unified, RaphaelAgent.PESSOAL, "MULTI-TAREFA")
            }
        }

        // 0.15 Direct Any-Website Reader inside RAPHAEL (no need to open browser!)
        val urlRegex = Regex("(?i)(https?://[\\w.-]+\\.[a-z]{2,}[^\\s]*|www\\.[\\w.-]+\\.[a-z]{2,}[^\\s]*|\\b[a-z0-9-]{3,}\\.(?:com|org|net|pt|br|gw|io|ai|gov|edu|info|news)(?:/[^\\s]*)?)")
        val urlMatch = urlRegex.find(trimmed)
        if (urlMatch != null && !lowerTrimmed.contains("whatsapp")) {
            val rawUrl = urlMatch.value.trimEnd('.', ',', ')', '"', '\'')
            val fullUrl = if (rawUrl.startsWith("http", ignoreCase = true)) rawUrl else "https://$rawUrl"
            val page = withTimeoutOrNull(5500L) { WebContentExtractor.fetchPageText(fullUrl, maxChars = 3200) }
            if (page != null && page.ok && page.textSnippet.isNotBlank()) {
                val question = trimmed.replace(urlMatch.value, " ").trim()
                val bodyReply = if (question.length > 6 && !settings.offlineAiMode) {
                    val aiSummary = orchestrator.processTextOrMission(
                        userInput = "Analisa diretamente o conteúdo real extraído do site ${page.title} (${page.url}) e responde ao pedido \"$question\". Conteúdo:\n${page.textSnippet.take(2600)}",
                        settings = settings,
                        forcedAgent = RaphaelAgent.PESQUISA,
                        onStepProgress = {}
                    )
                    aiSummary.text
                } else {
                    "Li o site direto aqui no Raphael:\n**${page.title.ifBlank { fullUrl }}**\n${page.url}\n\n${page.textSnippet.take(1600)}"
                }
                memoryRepository.addChatMessage("RAPHAEL", bodyReply, "LEITOR DE SITE", "WEB DIRETA")
                return OrchestratorOutput(bodyReply, RaphaelAgent.PESQUISA, "WEB DIRETA")
            }
        }

        // 0.2 Handle voice confirmation/cancellation for any pending action
        if (_pendingAction.value != null) {
            val confirmWords = setOf(
                "confirmo", "confirma", "confirmar", "sim", "pode fazer",
                "executa", "executar", "autorizo", "confio em voce", "confio em você", "faz isso", "ok"
            )
            val cancelWords = setOf("cancela", "cancelar", "nao", "não", "para", "parar", "esquecer")
            if (confirmWords.any { lowerTrimmed == it || lowerTrimmed.startsWith("$it ") }) {
                val msg = confirmPendingSensitiveAction(true)
                memoryRepository.addChatMessage("RAPHAEL", msg, "AUTORIZADO", "LOCAL")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "LOCAL")
            }
            if (cancelWords.any { lowerTrimmed == it || lowerTrimmed.startsWith("$it ") }) {
                val msg = confirmPendingSensitiveAction(false)
                memoryRepository.addChatMessage("RAPHAEL", msg, "CANCELADO", "LOCAL")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "LOCAL")
            }
        }

        // 0.35 Opt-in Accessibility UI Automation Commands (no root, skips passwords & system dialogs!)
        val uiAuto = com.example.system.RaphaelUiAutomationEngine
        val strippedForUi = trimmed
            .replace(Regex("(?i)^(?:ei|oi|olá|ola)?\\s*(?:raphael|rafael|rapha|rafa)[,\\s]+"), "")
            .replace(Regex("(?i)^(?:por\\s+favor|podes?|pode|vais?|vai|quero\\s+que)\\s+"), "")
            .trim()
        val lowerStrippedUi = strippedForUi.lowercase()

        if (lowerTrimmed.contains("o que esta no ecra") || lowerTrimmed.contains("o que está no ecrã") ||
            lowerTrimmed.contains("mapeia o ecra") || lowerTrimmed.contains("mapeia o ecrã") ||
            lowerTrimmed.contains("mapear ecra") || lowerTrimmed.contains("mapear ecrã") ||
            lowerTrimmed.contains("botoes no ecra") || lowerTrimmed.contains("botões no ecrã") ||
            lowerTrimmed.contains("lê o ecrã") || lowerTrimmed.contains("le o ecra")
        ) {
            val snap = uiAuto.inspectActiveScreen()
            memoryRepository.addChatMessage("RAPHAEL", snap.readableSummary, "LEITOR DE ECRÃ", "ACESSIBILIDADE")
            return OrchestratorOutput(snap.readableSummary, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
        }

        // Chained command: "abre [app] e clica em [botão]"
        val openAndClickMatch = Regex(
            "(?i)^(?:abre|abrir)\\s+(?:o\\s+|a\\s+)?(.+?)\\s+e\\s+(?:clica|clicar|toca|tocar|aperta|pressiona)\\s+(?:no\\s+botao|no\\s+botão|no|na|em)\\s+(.+)$"
        ).find(strippedForUi)
        if (openAndClickMatch != null && forcedAgent == null) {
            val appName = openAndClickMatch.groupValues[1].trim()
            val btnLabel = openAndClickMatch.groupValues[2].trim().trim('"', '\'')
            val androidCtrlUi = deviceController as? RaphaelControleAndroid
            if (!uiAuto.isConnected()) {
                val msg = "O serviço de Acessibilidade do Raphael ainda não está ligado em segundo plano. Vá a Sistema > Permissões, ative 'Raphael AI — Automação Assistida' (ou desligue e religue se atualizou o app)."
                memoryRepository.addChatMessage("RAPHAEL", msg, "ACESSIBILIDADE", "AVISO")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
            if (androidCtrlUi != null && btnLabel.length >= 2) {
                uiAuto.armSteps(
                    steps = listOf(
                        com.example.system.UiActionStep.WaitMs(1100L),
                        com.example.system.UiActionStep.ClickLabel(btnLabel)
                    ),
                    ttlMs = 26_000L
                )
                val openRes = androidCtrlUi.openAppByNameOrPackage(appName)
                val msg = if (openRes.success) {
                    "A abrir $appName e a procurar o botão '$btnLabel' para clicar automaticamente."
                } else {
                    uiAuto.disarm()
                    openRes.message
                }
                memoryRepository.addChatMessage("RAPHAEL", msg, "AUTOMAÇÃO UI", "ACESSIBILIDADE")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
        }

        val uiClickMatch = Regex("(?i)^(?:clica|clicar|toca|tocar|aperta|apertar|pressiona)\\s+(?:no\\s+botao|no\\s+botão|no|na|em)\\s+(.+)$").find(strippedForUi)
        if (uiClickMatch != null && forcedAgent == null) {
            val btnLabel = uiClickMatch.groupValues[1].trim().trim('"', '\'')
            if (btnLabel.length >= 2) {
                if (!uiAuto.isConnected()) {
                    val msg = "Serviço de Acessibilidade desligado ou desconectado. Ative em Sistema > Permissões > 'Raphael AI' (desligue e religue se reinstalou)."
                    memoryRepository.addChatMessage("RAPHAEL", msg, "ACESSIBILIDADE", "AVISO")
                    return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
                }
                uiAuto.armSteps(listOf(com.example.system.UiActionStep.ClickLabel(btnLabel)))
                val msg = "Automação armada: mude para a aplicação alvo que eu procuro e clico em '$btnLabel' (ou diga 'abre [app] e clica em $btnLabel')."
                memoryRepository.addChatMessage("RAPHAEL", msg, "AUTOMAÇÃO UI", "ACESSIBILIDADE")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
        }
        val uiInputMatch = Regex("(?i)^(?:escreve|escrever|digita|digitar|insere|inserir|preenche|preencher)\\s+[\"']?(.+?)[\"']?\\s+(?:no\\s+campo|na\\s+caixa|em)\\s+(.+)$").find(strippedForUi)
        if (uiInputMatch != null && forcedAgent == null) {
            val content = uiInputMatch.groupValues[1].trim()
            val targetHint = uiInputMatch.groupValues[2].trim().trim('"', '\'')
            if (content.isNotBlank()) {
                if (!uiAuto.isConnected()) {
                    val msg = "Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para preencher campos."
                    memoryRepository.addChatMessage("RAPHAEL", msg, "ACESSIBILIDADE", "AVISO")
                    return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
                }
                uiAuto.armSteps(listOf(com.example.system.UiActionStep.InputText(content, targetHint)))
                val msg = "Automação armada: vou inserir \"$content\" no campo '$targetHint' (ignora campos de palavra-passe)."
                memoryRepository.addChatMessage("RAPHAEL", msg, "AUTOMAÇÃO UI", "ACESSIBILIDADE")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
        }
        if (lowerStrippedUi == "rola para baixo" || lowerStrippedUi == "desce a tela" || lowerStrippedUi == "descer ecra") {
            if (!uiAuto.isConnected()) {
                val msg = "Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para rolar o ecrã."
                memoryRepository.addChatMessage("RAPHAEL", msg, "ACESSIBILIDADE", "AVISO")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
            uiAuto.armSteps(listOf(com.example.system.UiActionStep.Scroll(forward = true)))
            val msg = "Automação armada: rolar ecrã para baixo."
            memoryRepository.addChatMessage("RAPHAEL", msg, "AUTOMAÇÃO UI", "ACESSIBILIDADE")
            return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
        }
        if (lowerStrippedUi == "rola para cima" || lowerStrippedUi == "sobe a tela" || lowerStrippedUi == "subir ecra") {
            if (!uiAuto.isConnected()) {
                val msg = "Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para rolar o ecrã."
                memoryRepository.addChatMessage("RAPHAEL", msg, "ACESSIBILIDADE", "AVISO")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
            uiAuto.armSteps(listOf(com.example.system.UiActionStep.Scroll(forward = false)))
            val msg = "Automação armada: rolar ecrã para cima."
            memoryRepository.addChatMessage("RAPHAEL", msg, "AUTOMAÇÃO UI", "ACESSIBILIDADE")
            return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
        }
        if (lowerStrippedUi == "volta atras" || lowerStrippedUi == "volta atrás" ||
            lowerStrippedUi == "voltar atras" || lowerStrippedUi == "voltar atrás"
        ) {
            if (!uiAuto.isConnected()) {
                val msg = "Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para voltar atrás automaticamente."
                memoryRepository.addChatMessage("RAPHAEL", msg, "ACESSIBILIDADE", "AVISO")
                return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
            }
            uiAuto.armSteps(listOf(com.example.system.UiActionStep.GoBack))
            val msg = "Automação armada: voltar ao ecrã anterior."
            memoryRepository.addChatMessage("RAPHAEL", msg, "AUTOMAÇÃO UI", "ACESSIBILIDADE")
            return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, "ACESSIBILIDADE")
        }

        // 0.5 Direct Play Store / VidMate / Smart Play / App finder intents
        val lowerCmd = trimmed.lowercase()
        val androidCtrl = deviceController as? RaphaelControleAndroid
        if (androidCtrl != null) {
            if (lowerCmd.contains("play store") || lowerCmd.contains("playstore") || lowerCmd.contains("baixar app")) {
                val query = trimmed.replace(Regex("(?i)(abrir|abre|procura|procurar|busca|buscar|baixa|baixar|instala|instalar|na|no|o|a|app|play\\s*store|playstore)"), " ").trim()
                val res = androidCtrl.openPlayStoreSearch(query)
                memoryRepository.addChatMessage("RAPHAEL", res.message, "CONTROLO ANDROID", "LOCAL")
                return OrchestratorOutput(res.message, RaphaelAgent.PESSOAL, "LOCAL")
            }
            if (lowerCmd.contains("encontra o app") || lowerCmd.contains("encontra aplicativo") ||
                lowerCmd.contains("encontra o aplicativo") || lowerCmd.contains("procura o app") ||
                lowerCmd.contains("procura aplicativo") || lowerCmd.contains("procura o aplicativo")
            ) {
                val query = trimmed.replace(Regex("(?i)(raphael|encontra|procura|busca|o|a|um|app|aplicativo|aplicacao|aplicação)"), " ").trim()
                val found = androidCtrl.searchInstalledApps(query)
                val reply = if (found.isNotEmpty()) {
                    val top = found.take(6).joinToString("\n") { "• ${it.label} (${it.packageName})" }
                    "Encontrei ${found.size} aplicação(ões) instalada(s) para \"$query\":\n$top\n\nDiga \"abrir ${found.first().label}\" para iniciar."
                } else {
                    androidCtrl.openPlayStoreSearch(query)
                    "Não encontrei \"$query\" instalado. Já abri a pesquisa na Google Play Store para você baixar."
                }
                memoryRepository.addChatMessage("RAPHAEL", reply, "BUSCA DE APPS", "LOCAL")
                return OrchestratorOutput(reply, RaphaelAgent.PESSOAL, "LOCAL")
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

                is OfflineResolution.RunRoutine -> {
                    val stepResults = mutableListOf<String>()
                    for (step in local.steps) {
                        when (val sub = offlineComandos.tryExecute(step, settings)) {
                            is OfflineResolution.Handled -> stepResults.add("✓ ${sub.responseText}")
                            is OfflineResolution.NeedsConfirmation -> {
                                _pendingAction.value = sub.pendingAction
                                stepResults.add("? ${sub.promptText}")
                            }
                            else -> stepResults.add("• $step")
                        }
                    }
                    val combined = "Rotina \"${local.trigger}\" executada:\n" + stepResults.joinToString("\n")
                    memoryRepository.addChatMessage(
                        role = "RAPHAEL",
                        content = combined,
                        agentTag = "ROTINA APRENDIDA",
                        providerTag = "MEMÓRIA"
                    )
                    return OrchestratorOutput(
                        text = combined,
                        primaryAgent = RaphaelAgent.PESSOAL,
                        providerName = "MEMÓRIA"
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

        // 3. Delegate to Central AI Orchestrator (force in-app web Researcher for "pesquisa no Google" queries!)
        val effectiveAgent = forcedAgent ?: if (
            lowerCmd.contains("pesquisa no google") || lowerCmd.contains("busca no google") ||
            lowerCmd.contains("procura no google") || lowerCmd.contains("pesquisar no google") ||
            lowerCmd.contains("pesquisa em tempo real") || lowerCmd.contains("pesquisar sobre") ||
            lowerCmd.contains("ultimas noticias") || lowerCmd.contains("últimas notícias")
        ) {
            RaphaelAgent.PESQUISA
        } else {
            null
        }
        _missionSteps.value = emptyList()
        val rawOutput = orchestrator.processTextOrMission(
            userInput = trimmed,
            settings = settings,
            forcedAgent = effectiveAgent,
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
                "NAVEGAR", "MAPA", "MAPS" -> if (rest.isNotBlank()) {
                    actionFeedbacks.add(mapsNavigator.navigateTo(rest).message)
                }
                "CALENDARIO" -> actionFeedbacks.add(deviceController.openCalendar().message)
                "CONFIGURACOES" -> actionFeedbacks.add(deviceController.openSystemSettings(arg1.ifBlank { "main" }).message)
                "UI_INSPECT" -> {
                    val snap = com.example.system.RaphaelUiAutomationEngine.inspectActiveScreen()
                    actionFeedbacks.add(snap.readableSummary)
                }
                "UI_CLICK" -> if (rest.isNotBlank()) {
                    if (!com.example.system.RaphaelUiAutomationEngine.isConnected()) {
                        actionFeedbacks.add("Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para clicar em '$rest'.")
                    } else {
                        com.example.system.RaphaelUiAutomationEngine.armSteps(
                            listOf(com.example.system.UiActionStep.ClickLabel(rest))
                        )
                        actionFeedbacks.add("Automação armada para clicar em '$rest'.")
                    }
                }
                "UI_INPUT" -> if (rest.isNotBlank()) {
                    if (!com.example.system.RaphaelUiAutomationEngine.isConnected()) {
                        actionFeedbacks.add("Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para preencher campos.")
                    } else {
                        val inParts = rest.split("|", limit = 2)
                        val targetHint = if (inParts.size == 2) inParts[0].trim() else ""
                        val content = if (inParts.size == 2) inParts[1].trim() else inParts[0].trim()
                        if (content.isNotBlank()) {
                            com.example.system.RaphaelUiAutomationEngine.armSteps(
                                listOf(com.example.system.UiActionStep.InputText(content, targetHint))
                            )
                            actionFeedbacks.add("Automação armada para preencher campo '${targetHint.ifBlank { "ativo" }}'.")
                        }
                    }
                }
                "UI_SCROLL" -> {
                    if (!com.example.system.RaphaelUiAutomationEngine.isConnected()) {
                        actionFeedbacks.add("Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para rolar o ecrã.")
                    } else {
                        val forward = !arg1.equals("up", true) && !arg1.equals("cima", true)
                        com.example.system.RaphaelUiAutomationEngine.armSteps(
                            listOf(com.example.system.UiActionStep.Scroll(forward))
                        )
                        actionFeedbacks.add("Automação armada para rolar o ecrã.")
                    }
                }
                "UI_BACK" -> {
                    if (!com.example.system.RaphaelUiAutomationEngine.isConnected()) {
                        actionFeedbacks.add("Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para voltar atrás.")
                    } else {
                        com.example.system.RaphaelUiAutomationEngine.armSteps(
                            listOf(com.example.system.UiActionStep.GoBack)
                        )
                        actionFeedbacks.add("Automação armada para voltar atrás.")
                    }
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
        _missionSteps.value = listOf(
            MissionStep(1, RaphaelAgent.IMAGENS, "A analisar conteúdo visual da imagem", completed = false),
            MissionStep(2, RaphaelAgent.PESSOAL, "A sintetizar e guardar aprendizagem", completed = false)
        )
        memoryRepository.addChatMessage(
            role = "USER",
            content = "[Imagem enviada] $promptLabel",
            agentTag = "VISÃO",
            providerTag = "MULTIMODAL"
        )
        val output = orchestrator.analyzeBitmap(bitmap, promptLabel, settings)
        _missionSteps.value = listOf(
            MissionStep(1, RaphaelAgent.IMAGENS, "A analisar conteúdo visual da imagem", completed = true),
            MissionStep(2, RaphaelAgent.PESSOAL, "A sintetizar e guardar aprendizagem", completed = true)
        )
        if (output.text.isNotBlank() && !output.text.contains("não foi possível analisar", ignoreCase = true)) {
            memoryRepository.saveMemory(
                category = "APRENDIZAGEM",
                title = "Imagem: ${promptLabel.take(36)}",
                content = output.text.take(420),
                importance = 3
            )
        }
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

    suspend fun handleVideoAnalysis(
        context: android.content.Context,
        uri: android.net.Uri,
        question: String
    ): OrchestratorOutput {
        val settings = config.currentSettings()
        val promptLabel = question.ifBlank { "Analisa o que este vídeo está a mostrar cena a cena, resume e destaca detalhes importantes." }
        _missionSteps.value = listOf(
            MissionStep(1, RaphaelAgent.VIDEO, "Extrair metadados e cenas-chave (Início, Meio, Fim)"),
            MissionStep(2, RaphaelAgent.IMAGENS, "Analisar visualmente os frames com IA"),
            MissionStep(3, RaphaelAgent.PESSOAL, "Aprender e memorizar conclusões do vídeo")
        )
        memoryRepository.addChatMessage(
            role = "USER",
            content = "[Vídeo enviado] $promptLabel",
            agentTag = "VÍDEO",
            providerTag = "ANÁLISE REAL"
        )

        val inspection = com.example.studio.RaphaelVideoAnalyzer.inspectVideo(context, uri)
        if (!inspection.ok || inspection.storyboardBitmap == null) {
            _missionSteps.value = emptyList()
            val errMsg = "${settings.userTitle}, não consegui extrair frames deste vídeo (${inspection.errorMessage ?: "formato não suportado"})."
            memoryRepository.addChatMessage("RAPHAEL", errMsg, "ANÁLISE DE VÍDEO", "LOCAL")
            return OrchestratorOutput(errMsg, RaphaelAgent.VIDEO, "LOCAL")
        }

        _missionSteps.value = listOf(
            MissionStep(1, RaphaelAgent.VIDEO, "Extrair metadados e cenas-chave (Início, Meio, Fim)", completed = true),
            MissionStep(2, RaphaelAgent.IMAGENS, "Analisar visualmente os frames com IA"),
            MissionStep(3, RaphaelAgent.PESSOAL, "Aprender e memorizar conclusões do vídeo")
        )

        val enrichedPrompt = "Este storyboard reúne ${inspection.framesExtracted} cenas reais do mesmo vídeo (INÍCIO, MEIO e FIM).\n" +
            "Dados técnicos: ${inspection.metadataSummary}.\n" +
            "Pedido do utilizador: $promptLabel\n" +
            "Descreve claramente o que o vídeo mostra em cada momento, ações, objetos, texto visível e conclusão prática em português."
        val analysis = orchestrator.analyzeBitmap(inspection.storyboardBitmap, enrichedPrompt, settings)
        runCatching { inspection.storyboardBitmap.recycle() }

        val fullReport = buildString {
            appendLine("Análise de Vídeo Concluída (${inspection.metadataSummary})")
            appendLine()
            append(analysis.text)
        }.trim()

        _missionSteps.value = listOf(
            MissionStep(1, RaphaelAgent.VIDEO, "Extrair metadados e cenas-chave (Início, Meio, Fim)", completed = true),
            MissionStep(2, RaphaelAgent.IMAGENS, "Analisar visualmente os frames com IA", completed = true),
            MissionStep(3, RaphaelAgent.PESSOAL, "Aprender e memorizar conclusões do vídeo", completed = true)
        )

        memoryRepository.saveCreation(
            com.example.data.CreationItemEntity(
                type = "VIDEO_BRIEF",
                prompt = "Análise: $promptLabel",
                content = fullReport,
                statusLabel = "Análise de vídeo (${inspection.framesExtracted} frames • ${analysis.providerName})"
            )
        )
        if (!analysis.text.contains("não foi possível analisar", ignoreCase = true)) {
            memoryRepository.saveMemory(
                category = "APRENDIZAGEM",
                title = "Vídeo: ${promptLabel.take(36)}",
                content = "${inspection.metadataSummary}\n${analysis.text.take(360)}",
                importance = 4
            )
        }

        val finalOut = OrchestratorOutput(
            text = fullReport,
            primaryAgent = RaphaelAgent.VIDEO,
            providerName = analysis.providerName,
            mediaStatus = "ANALYSIS"
        )
        memoryRepository.addChatMessage(
            role = "RAPHAEL",
            content = finalOut.text,
            agentTag = "ANÁLISE DE VÍDEO",
            providerTag = finalOut.providerName,
            mediaStatus = finalOut.mediaStatus
        )
        return finalOut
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
