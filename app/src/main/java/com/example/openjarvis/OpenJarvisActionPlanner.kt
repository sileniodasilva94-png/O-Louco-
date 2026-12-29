package com.example.openjarvis

import java.util.Locale

data class ActionPlan(
    val intent: String, // "DOWNLOAD", "MECHANIC_3D", "DEEP_RESEARCH", "CODE_ACT", "BRIEFING", "MONITOR", "DEVICE_TASK", "MEDIA_CREATE", "CHAT"
    val optimalAgent: JarvisAgentType,
    val difficultyScore: Float,
    val useLocal: Boolean,
    val selectedEngine: JarvisEngineType,
    val selectedModel: String,
    val estimatedCostBrl: Double,
    val steps: List<String>,
    val systemPrompt: String,
    val extractedUrl: String? = null
)

/**
 * Computes the optimal execution plan ("treinamento" e decisão de melhor ação)
 * for every user request by combining intent detection, difficulty scoring (0–1),
 * active Stanford agent, enabled skills, permanent memories, mechanical project
 * context, and learned user preferences.
 */
object OpenJarvisActionPlanner {

    private val httpsUrlRegex = Regex("""https://[^\s"'<>]+""", RegexOption.IGNORE_CASE)

    fun extractFirstHttpsUrl(text: String): String? =
        httpsUrlRegex.find(text)?.value?.trimEnd('.', ',', ')', ';')

    fun isDownloadRequest(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        val hasVerb = lower.contains("baixa") || lower.contains("baixar") ||
            lower.contains("download") || lower.contains("salva o arquivo") ||
            lower.contains("salvar video") || lower.contains("salvar imagem") ||
            lower.contains("salvar foto")
        return hasVerb && extractFirstHttpsUrl(text) != null
    }

    fun detectIntent(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            isDownloadRequest(text) -> "DOWNLOAD"
            lower.contains("carro") || lower.contains("motor") || lower.contains("freio") ||
                lower.contains("suspens") || lower.contains("cambio") || lower.contains("câmbio") ||
                lower.contains("direcao") || lower.contains("direção") || lower.contains("desmont") ||
                lower.contains("montar") || lower.contains("peca") || lower.contains("peça") -> "MECHANIC_3D"
            lower.contains("codigo") || lower.contains("código") || lower.contains("kotlin") ||
                lower.contains("python") || lower.contains("javascript") || lower.contains("sql") ||
                lower.contains("erro no app") || lower.contains("bug") || lower.contains("função") -> "CODE_ACT"
            lower.contains("pesquisa") || lower.contains("busca") || lower.contains("noticias") ||
                lower.contains("notícias") || lower.contains("comparar") || lower.contains("link") -> "DEEP_RESEARCH"
            lower.contains("resumo") || lower.contains("briefing") || lower.contains("bom dia") -> "BRIEFING"
            lower.contains("monitor") || lower.contains("vigia") || lower.contains("avisa quando") -> "MONITOR"
            lower.contains("whatsapp") || lower.contains("lembra") || lower.contains("alarme") ||
                lower.contains("agenda") || lower.contains("lanterna") || lower.contains("volume") -> "DEVICE_TASK"
            lower.contains("cria") && (lower.contains("video") || lower.contains("vídeo") || lower.contains("imagem") || lower.contains("musica") || lower.contains("música")) -> "MEDIA_CREATE"
            else -> "CHAT"
        }
    }

    fun plan(
        prompt: String,
        config: OpenJarvisConfigState,
        enabledSkills: List<JarvisSkill>,
        memoriesSummary: List<String>,
        activeProject: MechanicalProject? = null
    ): ActionPlan {
        val intent = detectIntent(prompt)
        val difficulty = OpenJarvisRouter.scoreDifficulty(prompt)
        val url = extractFirstHttpsUrl(prompt)

        val optimalAgent = when {
            config.activeAgent == JarvisAgentType.ORCHESTRATOR || config.activeAgent == JarvisAgentType.NATIVE_REACT -> when (intent) {
                "MECHANIC_3D" -> JarvisAgentType.MECHANIC
                "CODE_ACT" -> JarvisAgentType.CODE_ACT
                "DEEP_RESEARCH" -> JarvisAgentType.DEEP_RESEARCH
                "BRIEFING" -> JarvisAgentType.MORNING_DIGEST
                "MONITOR" -> JarvisAgentType.MONITOR_OPERATIVE
                "DEVICE_TASK" -> JarvisAgentType.OPERATIVE
                else -> config.activeAgent
            }
            else -> config.activeAgent
        }

        val routing = OpenJarvisRouter.decide(prompt, config)
        val selectedEngine = config.activeEngine
        val selectedModel = config.engineModels[selectedEngine.id] ?: config.activeModelId

        val steps = when (intent) {
            "DOWNLOAD" -> listOf(
                "1. Validar link HTTPS seguro e sanitizar nome do ficheiro",
                "2. Identificar pasta ideal (Vídeos, Imagens, Música ou Downloads)",
                "3. Enviar ao Android DownloadManager com notificação de progresso",
                "4. Confirmar conclusão ao utilizador"
            )
            "DEEP_RESEARCH" -> listOf(
                "1. Pensar: Decompor consulta (dif.: ${"%.2f".format(Locale.ROOT, difficulty)})",
                "2. Agir: Consultar motor ${selectedEngine.label} + contexto web",
                "3. Observar: Organizar resposta em 2 fontes claras com links",
                "4. Responder: Entregar resumo objetivo"
            )
            "MECHANIC_3D" -> listOf(
                "1. Identificar sistema automotivo e projeto ativo",
                "2. Calcular diagnóstico/orientação passo a passo",
                "3. Sugerir inspeção ou ajuste na Oficina 3D",
                "4. Responder de forma técnica e simples"
            )
            "CODE_ACT" -> listOf(
                "1. Analisar problema/requisito técnico",
                "2. Projetar solução limpa e segura",
                "3. Revisar casos de erro e desempenho",
                "4. Entregar código explicado"
            )
            else -> listOf(
                "1. Analisar intenção ($intent) e dificuldade (${"%.2f".format(Locale.ROOT, difficulty)})",
                "2. Selecionar agente ${optimalAgent.shortTitle} em ${selectedEngine.label}",
                "3. Aplicar skills ativas (${enabledSkills.size}) e memória relevante",
                "4. Gerar resposta direta e registar telemetria"
            )
        }

        val systemPrompt = buildSystemPrompt(
            agent = optimalAgent,
            config = config,
            enabledSkills = enabledSkills,
            memoriesSummary = memoriesSummary,
            activeProject = activeProject,
            intent = intent,
            difficulty = difficulty
        )

        return ActionPlan(
            intent = intent,
            optimalAgent = optimalAgent,
            difficultyScore = difficulty,
            useLocal = routing.useLocal && intent != "DEEP_RESEARCH" && intent != "CODE_ACT",
            selectedEngine = selectedEngine,
            selectedModel = selectedModel,
            estimatedCostBrl = routing.estimatedCostBrl,
            steps = steps,
            systemPrompt = systemPrompt,
            extractedUrl = url
        )
    }

    private fun buildSystemPrompt(
        agent: JarvisAgentType,
        config: OpenJarvisConfigState,
        enabledSkills: List<JarvisSkill>,
        memoriesSummary: List<String>,
        activeProject: MechanicalProject?,
        intent: String,
        difficulty: Float
    ): String = buildString {
        appendLine("Você é RAPHAEL AI 4, um assistente pessoal avançado baseado na arquitetura Stanford OpenJarvis.")
        appendLine("Responda SEMPRE em português claro, direto e útil. Estilo preferido do utilizador: ${config.preferredStyle}.")
        appendLine("Agente ativo: ${agent.title} — ${agent.description}")
        appendLine("Modo de trabalho: ${config.activeWorkMode.label} | Intenção calculada: $intent | Dificuldade: ${"%.2f".format(Locale.ROOT, difficulty)}.")
        appendLine("Regras de conduta: nunca invente ações que não executou; para downloads, oriente ou use apenas links HTTPS reais; para mecânica, explique de forma clara e prática; para código, entregue soluções completas e seguras.")

        when (agent) {
            JarvisAgentType.SIMPLE -> appendLine("Seja breve e rápido (2 a 4 frases).")
            JarvisAgentType.NATIVE_REACT -> appendLine("Estruture brevemente seu raciocínio como: Pensamento → Ação → Resultado.")
            JarvisAgentType.DEEP_RESEARCH -> appendLine("Apresente exatamente 2 pontos principais objetivos com explicação simples e fontes/links verificáveis.")
            JarvisAgentType.MORNING_DIGEST -> appendLine("Entregue um resumo matinal organizado pronto para leitura em voz alta.")
            JarvisAgentType.CODE_ACT -> appendLine("Forneça código correto, seguro, explicado passo a passo.")
            JarvisAgentType.MECHANIC -> appendLine("Atue como engenheiro mecânico automotivo especialista em montagem/desmontagem 3D.")
            else -> appendLine("Divida pedidos complexos em passos claros e indique a melhor ação.")
        }

        if (activeProject != null) {
            appendLine("Projeto mecânico ativo do utilizador: '${activeProject.name}' (motor ${activeProject.engineType}, rodas ${activeProject.wheelStyle}, cor ${activeProject.carColorHex}).")
        }

        if (enabledSkills.isNotEmpty()) {
            appendLine("Skills ativas: " + enabledSkills.take(8).joinToString("; ") { "${it.name}: ${it.description.take(60)}" })
        }

        if (memoriesSummary.isNotEmpty()) {
            appendLine("Memória permanente relevante do utilizador:")
            memoriesSummary.take(6).forEach { appendLine("- $it") }
        }
    }.trim()
}
