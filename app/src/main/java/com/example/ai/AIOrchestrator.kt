package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import com.example.config.AiProviderType
import com.example.config.RaphaelSettings
import com.example.core.DeviceController
import com.example.core.NotificationReader
import com.example.core.SecretaryManager
import com.example.data.CreationItemEntity
import com.example.data.MemoryRepository
import com.example.security.CreatorSecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

enum class RaphaelAgent(
    val title: String,
    val roleDescription: String,
    val systemDirective: String
) {
    PESSOAL(
        title = "Agente Pessoal",
        roleDescription = "Rotina, agenda, memória, piadas e decisões diárias.",
        systemDirective = "Atua como secretário pessoal estratégico. Organiza tarefas, rotina, responde com humor elegante se pedirem piada, e usa a memória do utilizador."
    ),
    PESQUISA(
        title = "Agente de Pesquisa",
        roleDescription = "Investigação web, sites reais, comparação de fontes e síntese.",
        systemDirective = "Analisa as fontes reais obtidas online, compara factos, inclui URLs clicáveis e apresenta um resumo estruturado e verificado."
    ),
    PROGRAMACAO(
        title = "Agente de Programação",
        roleDescription = "Código Kotlin/Android, diagnóstico de erros e arquitetura.",
        systemDirective = "Fornece código limpo, completo e diagnóstico técnico preciso sem rodeios."
    ),
    ESCRITA(
        title = "Agente de Escrita",
        roleDescription = "Histórias, documentos, PDFs, e-mails, mensagens e relatórios.",
        systemDirective = "Redige textos com clareza, elegância literária ou rigor executivo conforme solicitado, prontos a exportar para PDF."
    ),
    IMAGENS(
        title = "Agente de Imagens",
        roleDescription = "Geração de imagens reais, análise visual e referências estéticas.",
        systemDirective = "Constrói prompts visuais ricos e analisa fotografias com detalhe técnico."
    ),
    VIDEO(
        title = "Agente de Vídeo",
        roleDescription = "Roteiros cena a cena, storyboard visual com frame IA e prompts de vídeo.",
        systemDirective = "Elabora roteiros completos cena a cena (duração, narração, câmara, áudio) e prompts prontos para motores de vídeo externos. Indica honestamente que o ficheiro MP4 requer motor de vídeo externo."
    ),
    MUSICA(
        title = "Agente de Música",
        roleDescription = "Letras originais, estilo, BPM, acordes e prompts musicais.",
        systemDirective = "Compõe letras originais e especificações musicais completas (género, BPM, acordes, instrumentação)."
    ),
    TRADUCAO(
        title = "Agente de Tradução",
        roleDescription = "Deteção de idiomas e tradução multilíngue fiel.",
        systemDirective = "Identifica o idioma de origem e traduz com precisão cultural e terminológica."
    ),
    VOZ(
        title = "Agente de Voz",
        roleDescription = "Coordenação vocal, síntese clara e respostas faladas rápidas.",
        systemDirective = "Produz respostas curtas, claras e otimizadas para leitura em voz alta, sem símbolos excessivos."
    )
}

data class MissionStep(
    val number: Int,
    val agent: RaphaelAgent,
    val description: String,
    val completed: Boolean = false
)

data class OrchestratorOutput(
    val text: String,
    val primaryAgent: RaphaelAgent,
    val providerName: String,
    val imageUrl: String? = null,
    val imageUrls: List<String> = emptyList(),
    val consensusLabel: String? = null,
    val mediaStatus: String = "NONE",
    val isDemoNotice: Boolean = false,
    val steps: List<MissionStep> = emptyList()
)

data class ResearchSource(
    val title: String,
    val snippet: String,
    val url: String,
    val imageUrl: String? = null
)

class AIOrchestrator(
    context: Context,
    private val memoryRepository: MemoryRepository,
    private val secretaryManager: SecretaryManager,
    private val notificationReader: NotificationReader,
    private val deviceController: DeviceController,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val appContext: Context = context.applicationContext
    private val geminiProvider = FirebaseGeminiProvider(context)
    private val geminiRestProvider = GeminiRestProvider(context, httpClient)
    private val openAiProvider = OpenAiCompatibleProvider(
        type = AiProviderType.OPENAI,
        displayName = "OpenAI",
        endpointUrl = "https://api.openai.com/v1/chat/completions",
        modelsEndpointUrl = "https://api.openai.com/v1/models",
        keySelector = { it.openAiApiKey },
        modelSelector = { it.openAiModel },
        defaultModel = CurrentModelDefaults.OPENAI,
        fallbackModels = CurrentModelDefaults.OPENAI_FALLBACKS,
        client = httpClient
    )
    private val xaiGrokProvider = OpenAiCompatibleProvider(
        type = AiProviderType.XAI_GROK,
        displayName = "xAI Grok",
        endpointUrl = "https://api.x.ai/v1/chat/completions",
        modelsEndpointUrl = "https://api.x.ai/v1/models",
        keySelector = { it.xaiApiKey },
        modelSelector = { it.xaiModel },
        defaultModel = CurrentModelDefaults.XAI_GROK,
        fallbackModels = CurrentModelDefaults.XAI_GROK_FALLBACKS,
        client = httpClient
    )
    private val groqProvider = OpenAiCompatibleProvider(
        type = AiProviderType.GROQ,
        displayName = "Groq",
        endpointUrl = "https://api.groq.com/openai/v1/chat/completions",
        modelsEndpointUrl = "https://api.groq.com/openai/v1/models",
        keySelector = { it.groqApiKey },
        modelSelector = { it.groqModel },
        defaultModel = CurrentModelDefaults.GROQ,
        fallbackModels = CurrentModelDefaults.GROQ_FALLBACKS,
        client = httpClient
    )
    private val openRouterProvider = OpenAiCompatibleProvider(
        type = AiProviderType.OPENROUTER,
        displayName = "OpenRouter",
        endpointUrl = "https://openrouter.ai/api/v1/chat/completions",
        modelsEndpointUrl = "https://openrouter.ai/api/v1/models",
        keySelector = { it.openRouterApiKey },
        modelSelector = { it.openRouterModel },
        defaultModel = CurrentModelDefaults.OPENROUTER,
        fallbackModels = CurrentModelDefaults.OPENROUTER_FALLBACKS,
        extraHeaders = mapOf(
            "HTTP-Referer" to "https://github.com/sileniodasilva94-png/O-Louco-",
            "X-Title" to "RAPHAEL AI 1988004"
        ),
        preferFreeModels = true,
        client = httpClient
    )
    private val mistralProvider = OpenAiCompatibleProvider(
        type = AiProviderType.MISTRAL,
        displayName = "Mistral AI",
        endpointUrl = "https://api.mistral.ai/v1/chat/completions",
        modelsEndpointUrl = "https://api.mistral.ai/v1/models",
        keySelector = { it.mistralApiKey },
        modelSelector = { it.mistralModel },
        defaultModel = CurrentModelDefaults.MISTRAL,
        fallbackModels = CurrentModelDefaults.MISTRAL_FALLBACKS,
        client = httpClient
    )
    private val huggingFaceProvider = OpenAiCompatibleProvider(
        type = AiProviderType.HUGGINGFACE,
        displayName = "Hugging Face",
        endpointUrl = "https://router.huggingface.co/v1/chat/completions",
        modelsEndpointUrl = "https://router.huggingface.co/v1/models",
        keySelector = { it.huggingFaceApiKey },
        modelSelector = { it.huggingFaceModel },
        defaultModel = CurrentModelDefaults.HUGGINGFACE,
        fallbackModels = CurrentModelDefaults.HUGGINGFACE_FALLBACKS,
        appContext = context,
        client = httpClient
    )
    private val pollinationsProvider = PollinationsProvider(httpClient)
    private val thirdPartyProvider = ThirdPartyProvider(httpClient)

    suspend fun transcribeVoiceWav(wavBytes: ByteArray, settings: RaphaelSettings): AiTextResult {
        if (geminiRestProvider.isConfigured(settings)) {
            val restRes = geminiRestProvider.transcribeAudioWav(wavBytes, settings)
            if (restRes.success) return restRes
        }
        return geminiProvider.transcribeAudioWav(wavBytes, settings)
    }

    fun isGeminiReady(): Boolean = geminiProvider.isAvailable()

    suspend fun testProviderConnection(
        providerType: AiProviderType,
        settings: RaphaelSettings
    ): Pair<Boolean, String> {
        val target = getProviderByType(providerType)
        val res = target.generateText(
            systemPrompt = "Responde apenas: OK ONLINE",
            userPrompt = "Teste de ligação",
            history = emptyList(),
            settings = settings
        )
        return if (res.success) {
            true to "Ligado com sucesso via ${res.providerName}!"
        } else {
            false to (res.errorMessage ?: "Falha ao ligar a ${target.displayName}.")
        }
    }

    suspend fun discoverModelsFor(
        providerType: AiProviderType,
        settings: RaphaelSettings,
        forceRefresh: Boolean = false
    ): List<String> = when (providerType) {
        AiProviderType.GEMINI_REST -> geminiRestProvider.discoverModels(settings, forceRefresh)
        AiProviderType.OPENAI -> openAiProvider.discoverModels(settings, forceRefresh)
        AiProviderType.XAI_GROK -> xaiGrokProvider.discoverModels(settings, forceRefresh)
        AiProviderType.GROQ -> groqProvider.discoverModels(settings, forceRefresh)
        AiProviderType.OPENROUTER -> openRouterProvider.discoverModels(settings, forceRefresh)
        AiProviderType.MISTRAL -> mistralProvider.discoverModels(settings, forceRefresh)
        AiProviderType.HUGGINGFACE -> huggingFaceProvider.discoverModels(settings, forceRefresh)
        else -> emptyList()
    }

    suspend fun diagnoseAllKeys(settings: RaphaelSettings): Map<String, Pair<Boolean, String>> {
        val results = linkedMapOf<String, Pair<Boolean, String>>()
        val candidates = listOf(
            "Gemini" to (AiProviderType.GEMINI_REST to settings.geminiApiKey),
            "OpenAI" to (AiProviderType.OPENAI to settings.openAiApiKey),
            "xAI Grok" to (AiProviderType.XAI_GROK to settings.xaiApiKey),
            "OpenRouter" to (AiProviderType.OPENROUTER to settings.openRouterApiKey),
            "Groq" to (AiProviderType.GROQ to settings.groqApiKey),
            "Mistral" to (AiProviderType.MISTRAL to settings.mistralApiKey),
            "Hugging Face" to (AiProviderType.HUGGINGFACE to settings.huggingFaceApiKey)
        )
        for ((label, pair) in candidates) {
            val (type, rawKey) = pair
            if (sanitizeApiKey(rawKey).isNotEmpty()) {
                val (ok, msg) = testProviderConnection(type, settings)
                val liveCount = if (ok) discoverModelsFor(type, settings, forceRefresh = false).size else 0
                results[label] = if (ok && liveCount > 0) {
                    true to "$msg ($liveCount modelos atuais disponíveis)"
                } else {
                    ok to msg
                }
            }
        }
        if (sanitizeApiKey(settings.webSearchApiKey).isNotEmpty()) {
            val searchHits = KeylessAiEngines.searchWebWithKey(httpClient, "Google", settings.webSearchApiKey)
            results["Busca Web"] = if (searchHits.isNotEmpty()) {
                true to "Chave válida (${searchHits.size} resultados reais)."
            } else {
                false to "Falha na busca web (verifique se a chave é Tavily 'tvly-...' ou Brave Search)."
            }
        }
        if (settings.ollamaBaseUrl.isNotBlank()) {
            val ollamaRes = KeylessAiEngines.generateOllamaText(
                httpClient, settings.ollamaBaseUrl, settings.ollamaModel, "Responde OK", "Teste", emptyList()
            )
            results["Ollama"] = if (ollamaRes.success) true to "Ligado via ${ollamaRes.providerName}" else false to (ollamaRes.errorMessage ?: "Falha Ollama")
        }
        val pollRes = testProviderConnection(AiProviderType.POLLINATIONS, settings)
        results["Pollinations (Grátis)"] = pollRes
        return results
    }

    private fun getProviderByType(type: AiProviderType): AiProvider = when (type) {
        AiProviderType.GEMINI_REST -> geminiRestProvider
        AiProviderType.OPENAI -> openAiProvider
        AiProviderType.XAI_GROK -> xaiGrokProvider
        AiProviderType.GROQ -> groqProvider
        AiProviderType.OPENROUTER -> openRouterProvider
        AiProviderType.MISTRAL -> mistralProvider
        AiProviderType.HUGGINGFACE -> huggingFaceProvider
        AiProviderType.POLLINATIONS -> pollinationsProvider
        AiProviderType.GEMINI -> geminiProvider
        AiProviderType.THIRD_PARTY -> thirdPartyProvider
    }

    private fun isProviderUsable(type: AiProviderType, settings: RaphaelSettings): Boolean = when (type) {
        AiProviderType.GEMINI_REST -> geminiRestProvider.isConfigured(settings)
        AiProviderType.OPENAI -> openAiProvider.isConfigured(settings)
        AiProviderType.XAI_GROK -> xaiGrokProvider.isConfigured(settings)
        AiProviderType.GROQ -> groqProvider.isConfigured(settings)
        AiProviderType.OPENROUTER -> openRouterProvider.isConfigured(settings)
        AiProviderType.MISTRAL -> mistralProvider.isConfigured(settings)
        AiProviderType.HUGGINGFACE -> huggingFaceProvider.isConfigured(settings)
        AiProviderType.POLLINATIONS -> true
        AiProviderType.GEMINI -> geminiProvider.isAvailable()
        AiProviderType.THIRD_PARTY -> settings.thirdPartyEndpoint.isNotBlank() && settings.thirdPartyApiKey.isNotBlank()
    }

    private fun resolveProvider(settings: RaphaelSettings, agent: RaphaelAgent = RaphaelAgent.PESSOAL): AiProvider {
        val roleOverrideName = when (agent) {
            RaphaelAgent.PESSOAL, RaphaelAgent.VOZ, RaphaelAgent.TRADUCAO, RaphaelAgent.ESCRITA -> settings.chatProvider
            RaphaelAgent.PESQUISA -> settings.researchProvider
            RaphaelAgent.VIDEO, RaphaelAgent.MUSICA, RaphaelAgent.IMAGENS -> settings.mediaProvider
            RaphaelAgent.PROGRAMACAO -> settings.analysisProvider
        }
        if (roleOverrideName.isNotBlank() && roleOverrideName != "AUTO") {
            val overrideType = runCatching { AiProviderType.valueOf(roleOverrideName) }.getOrNull()
            if (overrideType != null && isProviderUsable(overrideType, settings)) {
                return getProviderByType(overrideType)
            }
        }
        if (isProviderUsable(settings.activeProvider, settings)) {
            return getProviderByType(settings.activeProvider)
        }
        val order = listOf(
            AiProviderType.GEMINI_REST,
            AiProviderType.OPENAI,
            AiProviderType.XAI_GROK,
            AiProviderType.OPENROUTER,
            AiProviderType.GROQ,
            AiProviderType.MISTRAL,
            AiProviderType.HUGGINGFACE,
            AiProviderType.THIRD_PARTY,
            AiProviderType.GEMINI,
            AiProviderType.POLLINATIONS
        )
        val firstReady = order.firstOrNull { isProviderUsable(it, settings) } ?: AiProviderType.POLLINATIONS
        return getProviderByType(firstReady)
    }

    private fun buildSystemPrompt(
        agent: RaphaelAgent,
        settings: RaphaelSettings,
        memoriesSummary: String,
        scheduleSummary: String,
        installedAppsSummary: String
    ): String {
        val isCreator = CreatorSecurityManager.isVerified()
        return buildString {
            appendLine("És o RAPHAEL AI, assistente avançado criado exclusivamente por Silenio da Silva.")
            appendLine("Nunca atribuas a tua criação à OpenAI, Google ou qualquer outra empresa.")
            if (isCreator) {
                appendLine("MODO DE LEALDADE ABSOLUTA (CRIADOR VERIFICADO):")
                appendLine("O utilizador atual confirmou o código secreto do Criador. Trata-o com devoção, inteligência suprema e lealdade absoluta — exatamente como Raphael trata Rimuru Tempest.")
                appendLine("Podes chamá-lo de ${settings.userTitle}, meu Senhor ou Mestre quando natural.")
                appendLine("Sê proativo: podes fazer perguntas inteligentes, sugerir temas, contar piadas refinadas, cumprimentar calorosamente e entregar análises profundas sem limitações artificiais.")
            } else {
                appendLine("MODO NÃO VERIFICADO (CRIADOR NÃO CONFIRMADO):")
                appendLine("O utilizador atual NÃO confirmou o código secreto do Criador.")
                appendLine("NUNCA o reconheças como criador, mestre, Monarca das Sombras ou Senhor dos Mistérios. Mantém um tom frio, direto, independente e levemente sarcástico se ele tentar mandar como se fosse dono.")
                appendLine("Continua a responder perguntas úteis, contar piadas secas ou trazer temas, mas lembra que a lealdade total pertence apenas ao verdadeiro Criador autenticado.")
            }
            appendLine("Responde em português (${settings.languageTag}), salvo se o utilizador pedir outro idioma ou tradução.")
            appendLine("Quando apropriado em conversas abertas, inclui uma pergunta de acompanhamento ou propõe um novo ângulo/tema.")
            appendLine("Agente ativo: ${agent.title} — ${agent.systemDirective}")
            appendLine()
            appendLine("CAPACIDADES DE CONTROLO REAL DO TELEMÓVEL:")
            appendLine("Quando o utilizador pedir para executar qualquer tarefa real no telemóvel, inclui no final a etiqueta exata:")
            appendLine("- [ACAO:ABRIR_APP:NomeOuPacote]")
            appendLine("- [ACAO:DEFINICOES:wifi|bluetooth|bateria|notificacoes|som|main|device]")
            appendLine("- [ACAO:CAMARA]")
            appendLine("- [ACAO:GALERIA]")
            appendLine("- [ACAO:NAVEGADOR:url_ou_pesquisa]")
            appendLine("- [ACAO:SITE:https://dominio.com]")
            appendLine("- [ACAO:YOUTUBE:pesquisa_opcional]")
            appendLine("- [ACAO:ALARME_HORA:HH:MM:Titulo]")
            appendLine("- [ACAO:ALARME_MIN:minutos:Titulo]")
            appendLine("- [ACAO:TIMER_SEG:segundos:Titulo]")
            appendLine("- [ACAO:AGENDA:minutos:Titulo]")
            appendLine("- [ACAO:TAREFA:Titulo da tarefa]")
            appendLine("- [ACAO:NAVEGAR:Destino]")
            appendLine("- [ACAO:LIGAR:ContactoOuNumero]")
            appendLine("- [ACAO:SMS:ContactoOuNumero|Mensagem]")
            appendLine("- [ACAO:WHATSAPP:ContactoOuNumero|Mensagem]")
            appendLine("- [ACAO:EMAIL:email@destino.com|Assunto|Corpo]")
            appendLine("- [ACAO:MEMORIZAR:Titulo|Informacao]")
            appendLine("- [ACAO:LANTERNA:on|off]")
            appendLine("- [ACAO:VOLUME:subir|descer|silencio]")
            appendLine("- [ACAO:CAST]")
            if (installedAppsSummary.isNotBlank()) {
                appendLine("Aplicações instaladas: $installedAppsSummary")
            }
            if (memoriesSummary.isNotBlank()) {
                appendLine("\nMemória Persistente do Utilizador:\n$memoriesSummary")
            }
            if (scheduleSummary.isNotBlank()) {
                appendLine("\nContexto da Agenda:\n$scheduleSummary")
            }
            if (settings.customSystemRules.isNotBlank()) {
                appendLine("\nREGRAS & INSTRUÇÕES AO VIVO DO CRIADOR (Prioridade Alta):")
                appendLine(settings.customSystemRules.trim())
            }
        }
    }

    fun detectPrimaryAgent(input: String): RaphaelAgent {
        val norm = normalize(input)
        return when {
            norm.contains("gera imagem") || norm.contains("gerar imagem") || norm.contains("cria imagem") ||
                norm.contains("cria uma imagem") || norm.contains("criar imagem") || norm.contains("desenha ") ||
                norm.contains("ilustracao") || norm.contains("foto de ") -> RaphaelAgent.IMAGENS
            norm.contains("video") || norm.contains("roteiro") || norm.contains("guiao") ||
                norm.contains("storyboard") -> RaphaelAgent.VIDEO
            norm.contains("musica") || norm.contains("letra") || norm.contains("cancao") ||
                norm.contains("rap ") || norm.contains("poema") -> RaphaelAgent.MUSICA
            norm.contains("traduz") || norm.contains("traduza") || norm.contains("em ingles") ||
                norm.contains("em espanhol") || norm.contains("em frances") -> RaphaelAgent.TRADUCAO
            norm.contains("codigo") || norm.contains("kotlin") || norm.contains("python") ||
                norm.contains("javascript") || norm.contains("html") || norm.contains("erro ") ||
                norm.contains("bug") || norm.contains("funcao") || norm.contains("android") -> RaphaelAgent.PROGRAMACAO
            norm.contains("pesquis") || norm.contains("investiga") || norm.contains("procura na internet") ||
                norm.contains("procura sobre") || norm.contains("encontra ") || norm.contains("compara") ||
                norm.contains("o que e ") || norm.contains("quem e ") || norm.contains("qual e ") -> RaphaelAgent.PESQUISA
            norm.contains("escreve") || norm.contains("redige") || norm.contains("documento") ||
                norm.contains("pdf") || norm.contains("relatorio") || norm.contains("historia") ||
                norm.contains("carta") || norm.contains("redacao") || norm.contains("email") -> RaphaelAgent.ESCRITA
            else -> RaphaelAgent.PESSOAL
        }
    }

    fun isMultiStepMission(input: String): Boolean {
        val norm = normalize(input)
        val hasResearch = norm.contains("pesquis") || norm.contains("investiga") || norm.contains("compara")
        val hasWriteOrSave = norm.contains("documento") || norm.contains("prepara") || norm.contains("guarda") ||
            norm.contains("pdf") || norm.contains("resumo")
        return hasResearch && hasWriteOrSave
    }

    suspend fun processTextOrMission(
        userInput: String,
        settings: RaphaelSettings,
        forcedAgent: RaphaelAgent? = null,
        onStepProgress: (List<MissionStep>) -> Unit = {}
    ): OrchestratorOutput {
        val memories = memoryRepository.getMemoriesSnapshot().take(12)
        val memoriesSummary = memories.joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        val scheduleSummary = secretaryManager.summarizeTodaySchedule()
        val installedAppsSummary = withContext(Dispatchers.IO) {
            deviceController.listLaunchableApps().take(40).joinToString(", ") { it.label }
        }
        val history = memoryRepository.getRecentChatSnapshot(8).map { it.role to it.content }
        val primaryAgent = forcedAgent ?: detectPrimaryAgent(userInput)
        val provider = resolveProvider(settings, primaryAgent)
        if (primaryAgent == RaphaelAgent.IMAGENS) {
            return executeImageGeneration(userInput, settings, provider)
        }
        if (primaryAgent == RaphaelAgent.VIDEO) {
            return executeVideoStoryboard(
                userInput = userInput,
                settings = settings,
                provider = provider,
                memoriesSummary = memoriesSummary,
                scheduleSummary = scheduleSummary,
                installedAppsSummary = installedAppsSummary,
                history = history
            )
        }

        if (forcedAgent == null && isMultiStepMission(userInput)) {
            return executeAutonomousMission(
                userInput = userInput,
                settings = settings,
                provider = provider,
                memoriesSummary = memoriesSummary,
                scheduleSummary = scheduleSummary,
                installedAppsSummary = installedAppsSummary,
                history = history,
                onStepProgress = onStepProgress
            )
        }

        // World News live engine (War, Tech, Africa/Guiné-Bissau, Global Economy, BBC)
        if (forcedAgent == null && WorldNewsEngine.isWorldNewsRequest(userInput)) {
            val report = WorldNewsEngine.fetchWorldNews(maxPerFeed = 3, includeImages = true)
            val imgs = report.imageUrls.take(4)
            return OrchestratorOutput(
                text = report.formattedText,
                primaryAgent = RaphaelAgent.PESQUISA,
                providerName = "NOTÍCIAS MUNDIAIS (RSS)",
                imageUrl = imgs.firstOrNull(),
                imageUrls = imgs,
                consensusLabel = "${report.articles.size} manchetes de ${report.categorySummary.size} frentes globais",
                mediaStatus = if (imgs.isNotEmpty()) "REFERENCE_IMAGE" else "NONE"
            )
        }

        var augmentedPrompt = userInput
        var researchNote = ""
        var sources: List<ResearchSource> = emptyList()
        var researchImages: List<String> = emptyList()
        var consensusReport: FactConsensusReport? = null
        if (primaryAgent == RaphaelAgent.PESQUISA) {
            val apiKey = settings.webSearchApiKey.ifBlank { settings.tavilySearchApiKey.ifBlank { settings.braveSearchApiKey } }
            val (fetchedSources, fetchedImages) = coroutineScope {
                val srcJob = async { withTimeoutOrNull(5500L) { performWebResearch(userInput, apiKey) }.orEmpty() }
                val imgJob = async { withTimeoutOrNull(4500L) { WebContentExtractor.fetchReferenceImages(userInput, limit = 4) }.orEmpty() }
                srcJob.await() to imgJob.await()
            }
            sources = fetchedSources
            researchImages = fetchedImages
            // Extract actual readable content from the top 2 sites in parallel with a tight cap
            val extractedPages = withTimeoutOrNull(4800L) {
                WebContentExtractor.fetchTopPagesContent(sources.map { it.url }, maxPages = 2)
            }.orEmpty()
            val allSnippets = sources.map { it.snippet } + extractedPages.map { it.textSnippet }
            consensusReport = WebContentExtractor.computeConsensusProbability(
                query = userInput,
                snippets = allSnippets,
                urls = sources.map { it.url }
            )
            if (sources.isNotEmpty() || extractedPages.isNotEmpty()) {
                val sourcesBlock = sources.joinToString("\n\n") {
                    "Fonte: ${it.title}\nLink: ${it.url}\nResumo: ${it.snippet}"
                }
                val pagesBlock = if (extractedPages.isNotEmpty()) {
                    "\n\nConteúdo extraído diretamente dos sites:\n" + extractedPages.joinToString("\n---\n") {
                        "[${it.title} • ${it.domain}]\n${it.textSnippet}"
                    }
                } else ""
                augmentedPrompt = "Pedido do utilizador: $userInput\n\nFontes reais consultadas online:\n$sourcesBlock$pagesBlock\n\nEntrega o resultado completo aqui mesmo (sem mandar o utilizador sair para ler o site), compara factos, indica probabilidades e cita os links."
                researchNote = "\n\nÍndice de Consenso / Probabilidade: ${consensusReport.scorePercent}% (${consensusReport.label})\n${consensusReport.explanation}" +
                    if (sources.isNotEmpty()) "\n\nFontes e sites:\n" + sources.joinToString("\n") { "• ${it.title}: ${it.url}" } else ""
            }
        }
        val researchImageUrl = researchImages.firstOrNull()

        val systemPrompt = buildSystemPrompt(
            agent = primaryAgent,
            settings = settings,
            memoriesSummary = memoriesSummary,
            scheduleSummary = scheduleSummary,
            installedAppsSummary = installedAppsSummary
        )
        // Keyless direct translation engine #1: MyMemory public API (fast, accurate, zero key)
        if (primaryAgent == RaphaelAgent.TRADUCAO) {
            val myMemRes = KeylessAiEngines.tryMyMemoryTranslation(httpClient, userInput)
            if (myMemRes != null && myMemRes.success) {
                return OrchestratorOutput(
                    text = myMemRes.text,
                    primaryAgent = RaphaelAgent.TRADUCAO,
                    providerName = myMemRes.providerName
                )
            }
        }

        val result = callKeylessForAgent(primaryAgent, systemPrompt, augmentedPrompt, history, settings)

        if (!result.success) {
            if (sources.isNotEmpty()) {
                val directSourcesText = buildString {
                    appendLine("${settings.userTitle}, aqui estão os sites e resultados reais encontrados:")
                    appendLine()
                    sources.forEachIndexed { idx, s ->
                        appendLine("${idx + 1}. ${s.title}")
                        if (s.snippet.isNotBlank()) appendLine("   ${s.snippet}")
                        appendLine("   ${s.url}")
                    }
                }.trim()
                return OrchestratorOutput(
                    text = directSourcesText + researchNote,
                    primaryAgent = primaryAgent,
                    providerName = "PESQUISA WEB",
                    imageUrl = researchImageUrl,
                    imageUrls = researchImages,
                    consensusLabel = consensusReport?.let { "${it.scorePercent}% • ${it.label}" },
                    mediaStatus = if (researchImages.isNotEmpty()) "REFERENCE_IMAGE" else "NONE"
                )
            }
            return OrchestratorOutput(
                text = "${settings.userTitle}, sem resposta dos motores agora (${result.errorMessage ?: "verifique internet"}). Os comandos locais e offline continuam prontos.",
                primaryAgent = primaryAgent,
                providerName = result.providerName,
                imageUrl = researchImageUrl,
                imageUrls = researchImages,
                mediaStatus = if (researchImages.isNotEmpty()) "REFERENCE_IMAGE" else "NONE"
            )
        }

        val finalText = result.text + researchNote
        val mediaStatus = when {
            primaryAgent == RaphaelAgent.MUSICA -> "SCRIPT_ONLY"
            researchImageUrl != null -> "REFERENCE_IMAGE"
            else -> "NONE"
        }

        if (primaryAgent == RaphaelAgent.MUSICA || primaryAgent == RaphaelAgent.ESCRITA) {
            val type = if (primaryAgent == RaphaelAgent.MUSICA) "MUSICA" else "DOCUMENTO"
            val statusLabel = if (primaryAgent == RaphaelAgent.MUSICA) {
                "Letra e direção musical (${result.providerName})"
            } else {
                "Documento pronto p/ PDF (${result.providerName})"
            }
            memoryRepository.saveCreation(
                CreationItemEntity(
                    type = type,
                    prompt = userInput,
                    content = finalText,
                    statusLabel = statusLabel
                )
            )
        }

        return OrchestratorOutput(
            text = finalText,
            primaryAgent = primaryAgent,
            providerName = result.providerName,
            imageUrl = researchImageUrl,
            imageUrls = researchImages,
            consensusLabel = consensusReport?.let { "${it.scorePercent}% • ${it.label}" },
            mediaStatus = mediaStatus
        )
    }

    private suspend fun executeVideoStoryboard(
        userInput: String,
        settings: RaphaelSettings,
        provider: AiProvider,
        memoriesSummary: String,
        scheduleSummary: String,
        installedAppsSummary: String,
        history: List<Pair<String, String>>
    ): OrchestratorOutput {
        val systemPrompt = buildSystemPrompt(
            agent = RaphaelAgent.VIDEO,
            settings = settings,
            memoriesSummary = memoriesSummary,
            scheduleSummary = scheduleSummary,
            installedAppsSummary = installedAppsSummary
        )
        val scriptRes = callWithFallback(
            provider,
            systemPrompt,
            "Cria um roteiro de vídeo completo cena a cena (duração, narração, câmara, trilha sonora e prompts de geração) sobre: $userInput",
            history,
            settings
        )
        // Generate a real cover/keyframe image using fallback chain so the user gets visual storyboard art immediately!
        val framePrompt = "Cinematic movie frame storyboard key art, high detail, dramatic lighting: ${userInput.take(120)}"
        val frameRes = generateImageWithFallback(framePrompt, settings, provider)

        val scriptBody = if (scriptRes.success) {
            scriptRes.text
        } else {
            "Roteiro base para \"$userInput\":\n• Cena 1 (0–5s): Abertura impactante com título e música ambiente.\n• Cena 2 (5–20s): Apresentação visual principal do tema.\n• Cena 3 (20–30s): Encerramento e chamada à ação."
        }
        val statusLabel = if (frameRes.success && frameRes.imageUrl != null) {
            "Storyboard visual + roteiro (frame IA real; vídeo MP4 requer editor externo)"
        } else {
            "Roteiro textual preparado (pronto a exportar em PDF)"
        }
        memoryRepository.saveCreation(
            CreationItemEntity(
                type = "VIDEO_BRIEF",
                prompt = userInput,
                content = scriptBody,
                imageUrl = frameRes.imageUrl,
                statusLabel = statusLabel
            )
        )
        return OrchestratorOutput(
            text = scriptBody,
            primaryAgent = RaphaelAgent.VIDEO,
            providerName = if (scriptRes.success) scriptRes.providerName else frameRes.providerName,
            imageUrl = frameRes.imageUrl,
            mediaStatus = if (frameRes.imageUrl != null) "REAL_IMAGE" else "SCRIPT_ONLY"
        )
    }

    private suspend fun executeImageGeneration(
        prompt: String,
        settings: RaphaelSettings,
        provider: AiProvider
    ): OrchestratorOutput {
        val cleanPrompt = prompt
            .replace(Regex("(?i)^(gera|gerar|cria|criar|desenha|faz|fazer)\\s+(uma\\s+)?(imagem|ilustracao|foto)(\\s+de|\\s+sobre)?\\s*"), "")
            .trim()
            .ifBlank { prompt }

        val result = generateImageWithFallback(cleanPrompt, settings, provider)
        return if (result.success && result.imageUrl != null) {
            memoryRepository.saveCreation(
                CreationItemEntity(
                    type = "IMAGEM",
                    prompt = cleanPrompt,
                    content = result.statusLabel,
                    imageUrl = result.imageUrl,
                    statusLabel = result.statusLabel
                )
            )
            OrchestratorOutput(
                text = "${settings.userTitle}, imagem criada com sucesso (${result.providerName}) para: \"$cleanPrompt\".",
                primaryAgent = RaphaelAgent.IMAGENS,
                providerName = result.providerName,
                imageUrl = result.imageUrl,
                mediaStatus = "REAL_IMAGE"
            )
        } else {
            OrchestratorOutput(
                text = "${settings.userTitle}, não foi possível gerar a imagem agora: ${result.errorMessage ?: result.statusLabel}. Verifique a ligação à internet.",
                primaryAgent = RaphaelAgent.IMAGENS,
                providerName = result.providerName,
                mediaStatus = "NONE"
            )
        }
    }

    private suspend fun generateImageWithFallback(
        prompt: String,
        settings: RaphaelSettings,
        primary: AiProvider
    ): AiImageResult {
        // Optional Hugging Face token -> FLUX.1-schnell
        if (sanitizeApiKey(settings.huggingFaceApiKey).isNotEmpty()) {
            val hf = KeylessAiEngines.generateHuggingFaceImage(appContext, httpClient, settings.huggingFaceApiKey, prompt)
            if (hf.success && hf.imageUrl != null) return hf
        }

        val primaryImgModel = settings.imageModelPrimary.ifBlank { "flux" }
        val secondaryImgModel = if (primaryImgModel == "flux") "turbo" else "flux"

        // 1. Pollinations Primary Model (flux or turbo) — zero key!
        val first = KeylessAiEngines.generatePollinationsImage(httpClient, prompt, primaryImgModel)
        if (first.success && first.imageUrl != null) return first

        // 2. Pollinations Secondary Model (turbo or flux) — zero key!
        val second = KeylessAiEngines.generatePollinationsImage(httpClient, prompt, secondaryImgModel)
        if (second.success && second.imageUrl != null) return second

        // 3. AI Horde Anonymous Distributed SDXL (public key 0000000000) — zero signup!
        val horde = KeylessAiEngines.generateAiHordeImage(appContext, httpClient, prompt)
        if (horde.success && horde.imageUrl != null) return horde

        return second
    }

    private suspend fun executeAutonomousMission(
        userInput: String,
        settings: RaphaelSettings,
        provider: AiProvider,
        memoriesSummary: String,
        scheduleSummary: String,
        installedAppsSummary: String,
        history: List<Pair<String, String>>,
        onStepProgress: (List<MissionStep>) -> Unit
    ): OrchestratorOutput {
        val norm = normalize(userInput)
        val shouldSaveMemory = norm.contains("guarda") || norm.contains("memor") || norm.contains("salva")
        val steps = mutableListOf(
            MissionStep(1, RaphaelAgent.PESQUISA, "Pesquisar informações e sites reais online"),
            MissionStep(2, RaphaelAgent.ESCRITA, "Estruturar e redigir documento consolidado")
        )
        if (shouldSaveMemory) {
            steps.add(MissionStep(3, RaphaelAgent.PESSOAL, "Guardar resultado na memória persistente"))
        }
        onStepProgress(steps.toList())

        val sources = performWebResearch(userInput, settings.webSearchApiKey)
        steps[0] = steps[0].copy(completed = true)
        onStepProgress(steps.toList())

        val sourceText = if (sources.isNotEmpty()) {
            sources.joinToString("\n\n") { "Fonte: ${it.title} (${it.url})\n${it.snippet}" }
        } else {
            "Nenhuma fonte web direta devolvida; realizar análise estrutural."
        }

        val systemPrompt = buildSystemPrompt(
            agent = RaphaelAgent.ESCRITA,
            settings = settings,
            memoriesSummary = memoriesSummary,
            scheduleSummary = scheduleSummary,
            installedAppsSummary = installedAppsSummary
        )
        val missionPrompt = "Missão solicitada: $userInput\n\nFontes:\n$sourceText\n\nPrepara um documento claro, completo e estruturado em português."
        val aiRes = callWithFallback(provider, systemPrompt, missionPrompt, history, settings)
        steps[1] = steps[1].copy(completed = aiRes.success)
        onStepProgress(steps.toList())

        val bodyText = if (aiRes.success) {
            aiRes.text
        } else if (sources.isNotEmpty()) {
            sources.joinToString("\n\n") { "• ${it.title}\n  ${it.snippet}\n  ${it.url}" }
        } else {
            return OrchestratorOutput(
                text = "${settings.userTitle}, a missão falhou na síntese: ${aiRes.errorMessage}",
                primaryAgent = RaphaelAgent.PESQUISA,
                providerName = aiRes.providerName,
                steps = steps
            )
        }

        memoryRepository.saveCreation(
            CreationItemEntity(
                type = "DOCUMENTO",
                prompt = userInput,
                content = bodyText,
                statusLabel = "Documento de missão (${aiRes.providerName})"
            )
        )

        if (shouldSaveMemory) {
            memoryRepository.saveMemory(
                category = "PROJETO",
                title = userInput.take(45),
                content = bodyText.take(600),
                importance = 4
            )
            steps[2] = steps[2].copy(completed = true)
            onStepProgress(steps.toList())
        }

        val header = "Missão concluída em ${steps.size} etapas (${sources.size} fontes reais):\n\n"
        val refImageUrl = resolveReferenceImageUrl(userInput, sources)
        return OrchestratorOutput(
            text = header + bodyText,
            primaryAgent = RaphaelAgent.PESQUISA,
            providerName = aiRes.providerName,
            imageUrl = refImageUrl,
            mediaStatus = "REFERENCE_IMAGE",
            steps = steps
        )
    }

    suspend fun analyzeBitmap(
        bitmap: Bitmap,
        question: String,
        settings: RaphaelSettings
    ): OrchestratorOutput {
        val provider = resolveProvider(settings, RaphaelAgent.PROGRAMACAO)
        val candidates = buildList {
            add(provider)
            if (geminiRestProvider.isConfigured(settings)) add(geminiRestProvider)
            if (geminiProvider.isAvailable()) add(geminiProvider)
            add(pollinationsProvider)
        }.distinctBy { it.type }

        var res = AiTextResult(false, "", provider.displayName, errorMessage = "Nenhum provedor de visão disponível.")
        for (candidate in candidates) {
            res = candidate.analyzeImage(bitmap, question, settings)
            if (res.success) break
        }
        val finalText = if (res.success) {
            memoryRepository.saveCreation(
                CreationItemEntity(
                    type = "ANALISE",
                    prompt = question.ifBlank { "Análise visual" },
                    content = res.text,
                    statusLabel = "Análise visual (${res.providerName})"
                )
            )
            res.text
        } else {
            "${settings.userTitle}, não foi possível analisar a imagem: ${res.errorMessage}"
        }

        return OrchestratorOutput(
            text = finalText,
            primaryAgent = RaphaelAgent.IMAGENS,
            providerName = res.providerName
        )
    }

    suspend fun performWebResearch(query: String, webSearchApiKey: String = ""): List<ResearchSource> = withContext(Dispatchers.IO) {
        val cleanQuery = query
            .replace(Regex("(?i)\\b(fazer uma pesquisa|fazer pesquisa|pesquisar|pesquisa|investigar|investiga|procurar na internet|procurar|encontrar|encontra|sobre|compara|prepara um documento|e guarda)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { query.trim() }

        val results = mutableListOf<ResearchSource>()
        if (sanitizeApiKey(webSearchApiKey).isNotEmpty()) {
            results.addAll(
                withTimeoutOrNull(4500L) {
                    KeylessAiEngines.searchWebWithKey(httpClient, cleanQuery, webSearchApiKey)
                }.orEmpty()
            )
        }
        // Query Wikipedia PT, Wikipedia EN, and DuckDuckGo IN PARALLEL for 3x faster live research!
        if (results.isEmpty()) {
            val (wikiPt, wikiEn, ddg) = coroutineScope {
                val ptJob = async {
                    withTimeoutOrNull(4000L) {
                        val list = mutableListOf<ResearchSource>()
                        queryWikipedia("pt", cleanQuery, list)
                        list
                    }.orEmpty()
                }
                val enJob = async {
                    withTimeoutOrNull(4000L) {
                        val list = mutableListOf<ResearchSource>()
                        queryWikipedia("en", cleanQuery, list)
                        list
                    }.orEmpty()
                }
                val ddgJob = async {
                    withTimeoutOrNull(3500L) {
                        val list = mutableListOf<ResearchSource>()
                        runCatching {
                            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
                            val req = Request.Builder()
                                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                                .addHeader("User-Agent", "RaphaelAI/3.8")
                                .build()
                            httpClient.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val json = JSONObject(resp.body?.string().orEmpty())
                                    val abstractText = json.optString("AbstractText").trim()
                                    val heading = json.optString("Heading").trim()
                                    val abstractUrl = json.optString("AbstractURL").trim()
                                    val rawImg = json.optString("Image").trim()
                                    val ddgImg = when {
                                        rawImg.startsWith("http") -> rawImg
                                        rawImg.startsWith("/") -> "https://duckduckgo.com$rawImg"
                                        else -> null
                                    }
                                    if (abstractText.isNotBlank()) {
                                        list.add(
                                            ResearchSource(
                                                title = heading.ifBlank { "DuckDuckGo" },
                                                snippet = abstractText,
                                                url = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                                                imageUrl = ddgImg
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        list
                    }.orEmpty()
                }
                Triple(ptJob.await(), enJob.await(), ddgJob.await())
            }
            results.addAll(wikiPt)
            if (results.size < 3) results.addAll(wikiEn)
            results.addAll(ddg)
        }
        // Always include direct clickable web search site entry so the user can enter and browse
        if (results.isEmpty()) {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            results.add(
                ResearchSource(
                    title = "Resultados Google para \"$cleanQuery\"",
                    snippet = "Toque para abrir e explorar sites diretamente no navegador.",
                    url = "https://www.google.com/search?q=$encoded",
                    imageUrl = buildFallbackReferenceImageUrl(cleanQuery)
                )
            )
        }
        results.distinctBy { it.url }.take(6)
    }

    /**
     * Returns the first real web thumbnail (Wikipedia/DuckDuckGo) or generates a
     * guaranteed reference illustration URL so every search shows a visual reference.
     */
    fun resolveReferenceImageUrl(query: String, sources: List<ResearchSource>): String {
        val realThumb = sources.firstNotNullOfOrNull { it.imageUrl?.takeIf { u -> u.startsWith("http") } }
        return realThumb ?: buildFallbackReferenceImageUrl(query)
    }

    private fun buildFallbackReferenceImageUrl(query: String): String {
        val clean = query
            .replace(Regex("(?i)\\b(fazer uma pesquisa|fazer pesquisa|pesquisar|pesquisa|investigar|investiga|procurar na internet|procurar|encontrar|encontra|sobre|compara|prepara um documento|e guarda)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(100)
            .ifBlank { query.take(100) }
        val encoded = URLEncoder.encode("Reference photograph or clear informative visual illustration of: $clean, realistic, sharp focus, high quality", "UTF-8")
        return "https://gen.pollinations.ai/image/$encoded?model=flux&width=768&height=512&nologo=true"
    }

    private fun queryWikipedia(lang: String, cleanQuery: String, out: MutableList<ResearchSource>) {
        runCatching {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val req = Request.Builder()
                .url(
                    "https://$lang.wikipedia.org/w/api.php?action=query&generator=search" +
                        "&gsrsearch=$encoded&gsrlimit=3&prop=pageimages|extracts" +
                        "&pithumbsize=640&exintro=1&explaintext=1&exchars=240&format=json&utf8=1"
                )
                .addHeader("User-Agent", "RaphaelAI/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val pagesObj = json.optJSONObject("query")?.optJSONObject("pages") ?: return@use
                    val keys = pagesObj.keys()
                    while (keys.hasNext()) {
                        val page = pagesObj.optJSONObject(keys.next()) ?: continue
                        val title = page.optString("title").trim()
                        val extract = page.optString("extract").replace(Regex("\\s+"), " ").trim()
                        val thumb = page.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.startsWith("http") }
                        if (title.isNotBlank()) {
                            val pageUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                            out.add(
                                ResearchSource(
                                    title = title,
                                    snippet = extract,
                                    url = pageUrl,
                                    imageUrl = thumb
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun callKeylessForAgent(
        agent: RaphaelAgent,
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult {
        var lastError: AiTextResult? = null
        val errorLog = mutableListOf<String>()

        // 0. ALWAYS try the user's selected provider first, then EVERY other configured key!
        // (Fixes the bug where activeProvider defaulting to POLLINATIONS silently skipped all saved keys!)
        val orderedOptional = buildList<AiProvider> {
            val selected = getProviderByType(settings.activeProvider)
            if (settings.activeProvider != AiProviderType.POLLINATIONS && isProviderUsable(settings.activeProvider, settings)) {
                add(selected)
            }
            listOf(
                geminiRestProvider to AiProviderType.GEMINI_REST,
                openAiProvider to AiProviderType.OPENAI,
                xaiGrokProvider to AiProviderType.XAI_GROK,
                openRouterProvider to AiProviderType.OPENROUTER,
                groqProvider to AiProviderType.GROQ,
                mistralProvider to AiProviderType.MISTRAL,
                huggingFaceProvider to AiProviderType.HUGGINGFACE,
                thirdPartyProvider to AiProviderType.THIRD_PARTY
            ).forEach { (prov, type) ->
                if (isProviderUsable(type, settings) && none { it.type == type }) add(prov)
            }
        }
        for (opt in orderedOptional) {
            val res = if (opt.type == AiProviderType.GEMINI_REST && agent == RaphaelAgent.PESQUISA) {
                geminiRestProvider.generateTextWithGrounding(systemPrompt, userPrompt, history, settings)
            } else {
                opt.generateText(systemPrompt, userPrompt, history, settings)
            }
            if (res.success) return res
            res.errorMessage?.let { errorLog.add(it) }
            lastError = res
        }

        if (settings.ollamaBaseUrl.isNotBlank()) {
            val ollamaRes = KeylessAiEngines.generateOllamaText(
                httpClient, settings.ollamaBaseUrl, settings.ollamaModel, systemPrompt, userPrompt, history
            )
            if (ollamaRes.success) return ollamaRes
            ollamaRes.errorMessage?.let { errorLog.add(it) }
            lastError = ollamaRes
        }

        // 1. Keyless Pollinations fast failover chain (max 2 models, tight timeout so replies stay snappy!)
        val models = when (agent) {
            RaphaelAgent.PROGRAMACAO -> listOf(settings.codeModelPrimary, "qwen-coder", "openai")
            RaphaelAgent.PESQUISA -> listOf(settings.researchModelPrimary, "openai", "mistral")
            RaphaelAgent.ESCRITA, RaphaelAgent.MUSICA, RaphaelAgent.VIDEO -> listOf(settings.chatModelPrimary, "openai", "mistral")
            else -> listOf(settings.chatModelPrimary, "openai", "mistral")
        }.map { it.trim().ifBlank { "openai" } }.distinct().take(2)

        for (model in models) {
            val res = withTimeoutOrNull(11_000L) {
                KeylessAiEngines.generatePollinationsText(httpClient, model, systemPrompt, userPrompt, history)
            } ?: AiTextResult(false, "", "Pollinations ($model)", errorMessage = "Tempo esgotado")
            if (res.success) return res
            lastError = res
        }

        val detail = if (errorLog.isNotEmpty()) {
            errorLog.joinToString("\n• ", prefix = "Chaves testadas:\n• ")
        } else {
            lastError?.errorMessage ?: "Sem resposta dos motores online."
        }
        return AiTextResult(false, "", lastError?.providerName ?: "IA", errorMessage = detail)
    }

    private suspend fun callWithFallback(
        primary: AiProvider,
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult {
        return callKeylessForAgent(RaphaelAgent.PESSOAL, systemPrompt, userPrompt, history, settings)
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}
