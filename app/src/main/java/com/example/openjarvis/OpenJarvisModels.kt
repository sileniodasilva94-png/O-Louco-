package com.example.openjarvis

import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * The 5 architectural pillars of Stanford OpenJarvis inside RAPHAEL AI 4.
 */
enum class OpenJarvisPart(val id: String, val title: String, val subtitle: String) {
    INTELLIGENCE("intelligence", "Intelligence", "Cérebro, catálogo de modelos, temperatura e modo rápido/inteligente"),
    ENGINE("engine", "Engine", "Gemini na nuvem, Ollama, vLLM, SGLang, llama.cpp e APIs externas"),
    AGENTS("agents", "Agents", "8 agentes Stanford + Mecânico 3D, modos e presets de 1 clique"),
    TOOLS_MEMORY("tools_memory", "Tools & Memory", "Ferramentas, memória permanente, conectores, MCP e OpenJarvis Server"),
    LEARNING("learning", "Learning", "Histórico de acertos/correções, preferências e melhoria reversível")
}

/**
 * The 8 Stanford OpenJarvis agents + user's primary custom agent (Mecânico).
 */
enum class JarvisAgentType(
    val id: String,
    val title: String,
    val shortTitle: String,
    val description: String,
    val usesTools: Boolean,
    val accentHex: Long
) {
    SIMPLE(
        "simple",
        "Simple",
        "Simple",
        "Conversa rápida e leve, sem ferramentas externas.",
        false,
        0xFF38BDF8
    ),
    ORCHESTRATOR(
        "orchestrator",
        "Orchestrator",
        "Orquestrador",
        "Entende o pedido, divide em passos e escolhe a ferramenta certa.",
        true,
        0xFF00D9FF
    ),
    NATIVE_REACT(
        "native_react",
        "Native ReAct",
        "ReAct",
        "Pensa, age, observa o resultado e mostra cada passo na tela.",
        true,
        0xFF8B5CF6
    ),
    DEEP_RESEARCH(
        "deep_research",
        "Deep Research",
        "Pesquisa",
        "Pesquisa profunda em vários sites e documentos com citações e links.",
        true,
        0xFF10B981
    ),
    MORNING_DIGEST(
        "morning_digest",
        "Morning Digest",
        "Briefing",
        "Resumo do dia falado com voz ElevenLabs: notícias, agenda, clima e projetos.",
        true,
        0xFFF59E0B
    ),
    MONITOR_OPERATIVE(
        "monitor_operative",
        "Monitor Operative",
        "Monitor",
        "Monitora um assunto sem parar e avisa quando houver mudanças.",
        true,
        0xFFEC4899
    ),
    OPERATIVE(
        "operative",
        "Operative",
        "Operative",
        "Agente autônomo que continua tarefas longas e salva o estado.",
        true,
        0xFF14B8A6
    ),
    CODE_ACT(
        "code_act",
        "Native OpenHands / CodeAct",
        "CodeAct",
        "Assistente de código que escreve, explica e corrige programas.",
        true,
        0xFF6366F1
    ),
    MECHANIC(
        "mechanic",
        "Mecânico 3D",
        "Mecânico",
        "Agente principal para projetar, montar e desmontar carros em 3D.",
        true,
        0xFFFF4D6D
    );

    val color: Color get() = Color(accentHex)

    companion object {
        fun fromId(id: String): JarvisAgentType =
            entries.firstOrNull { it.id == id } ?: ORCHESTRATOR
    }
}

enum class JarvisWorkMode(val id: String, val label: String, val detail: String) {
    ON_DEMAND("on_demand", "Sob demanda", "Executa apenas quando você pedir"),
    SCHEDULED("scheduled", "Agendado", "Roda nos horários programados"),
    CONTINUOUS("continuous", "Contínuo", "Monitoramento e fila contínua");

    companion object {
        fun fromId(id: String): JarvisWorkMode = entries.firstOrNull { it.id == id } ?: ON_DEMAND
    }
}

enum class JarvisPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val agent: JarvisAgentType,
    val workMode: JarvisWorkMode,
    val fastMode: Boolean,
    val temperature: Float
) {
    SIMPLE_CHAT("chat_simples", "Chat Simples", "Rápido e econômico", JarvisAgentType.SIMPLE, JarvisWorkMode.ON_DEMAND, true, 0.7f),
    DEEP_RESEARCH("pesquisa_profunda", "Pesquisa Profunda", "Fontes + imagens + links", JarvisAgentType.DEEP_RESEARCH, JarvisWorkMode.ON_DEMAND, false, 0.4f),
    CODE_ASSISTANT("codigo", "Assistente de Código", "CodeAct preciso", JarvisAgentType.CODE_ACT, JarvisWorkMode.ON_DEMAND, false, 0.25f),
    MORNING_SUMMARY("resumo_manha", "Resumo da Manhã", "Briefing com ElevenLabs", JarvisAgentType.MORNING_DIGEST, JarvisWorkMode.SCHEDULED, true, 0.6f),
    SCHEDULED_MONITOR("monitor_agendado", "Monitor Agendado", "Acompanha novidades", JarvisAgentType.MONITOR_OPERATIVE, JarvisWorkMode.CONTINUOUS, true, 0.35f),
    MECHANIC("mecanico", "Mecânico", "Carro 3D e projetos", JarvisAgentType.MECHANIC, JarvisWorkMode.ON_DEMAND, false, 0.5f)
}

enum class JarvisEngineType(
    val id: String,
    val label: String,
    val isLocal: Boolean,
    val defaultUrl: String,
    val defaultModel: String,
    val secretKeyName: String,
    val requiresApiKey: Boolean = false,
    val officialKeyUrl: String = "",
    val keyHelpLabel: String = ""
) {
    GEMINI_CLOUD(
        "gemini", "Gemini (Nuvem)", false, "https://generativelanguage.googleapis.com", "gemini-4-hydrogen", "",
        requiresApiKey = false,
        officialKeyUrl = "",
        keyHelpLabel = "Pronto para uso integrado na nuvem — não precisa de chave nem de link."
    ),
    OLLAMA(
        "ollama", "Ollama (Local)", true, "http://127.0.0.1:11434", "qwen2.5:3b", "engine_ollama_key",
        requiresApiKey = false,
        officialKeyUrl = "https://ollama.com/download",
        keyHelpLabel = "Gratuito no seu PC/servidor local — sem chave obrigatória."
    ),
    VLLM(
        "vllm", "vLLM (OpenAI)", true, "http://127.0.0.1:8000/v1", "Qwen/Qwen2.5-7B-Instruct", "engine_vllm_key",
        requiresApiKey = false,
        officialKeyUrl = "https://docs.vllm.ai/",
        keyHelpLabel = "Servidor próprio gratuito — informe apenas o endereço."
    ),
    SGLANG(
        "sglang", "SGLang", true, "http://127.0.0.1:30000/v1", "meta-llama/Llama-3.2-3B-Instruct", "engine_sglang_key",
        requiresApiKey = false,
        officialKeyUrl = "https://github.com/sgl-project/sglang",
        keyHelpLabel = "Servidor próprio gratuito — informe apenas o endereço."
    ),
    LLAMACPP(
        "llamacpp", "llama.cpp", true, "http://127.0.0.1:8080/v1", "local-gguf", "engine_llamacpp_key",
        requiresApiKey = false,
        officialKeyUrl = "https://github.com/ggml-org/llama.cpp",
        keyHelpLabel = "Servidor GGUF gratuito — sem chave obrigatória."
    ),
    OPENAI(
        "openai", "OpenAI", false, "https://api.openai.com/v1", "gpt-4o-mini", "engine_openai_key",
        requiresApiKey = true,
        officialKeyUrl = "https://platform.openai.com/api-keys",
        keyHelpLabel = "Precisa de chave API oficial da OpenAI."
    ),
    ANTHROPIC(
        "anthropic", "Anthropic", false, "https://api.anthropic.com/v1", "claude-3-5-haiku-latest", "engine_anthropic_key",
        requiresApiKey = true,
        officialKeyUrl = "https://console.anthropic.com/settings/keys",
        keyHelpLabel = "Precisa de chave API oficial da Anthropic."
    ),
    OPENROUTER(
        "openrouter", "OpenRouter", false, "https://openrouter.ai/api/v1", "google/gemini-2.5-flash", "engine_openrouter_key",
        requiresApiKey = true,
        officialKeyUrl = "https://openrouter.ai/keys",
        keyHelpLabel = "Precisa de chave API OpenRouter (tem modelos grátis)."
    ),
    MINIMAX(
        "minimax", "MiniMax", false, "https://api.minimax.chat/v1", "MiniMax-Text-01", "engine_minimax_key",
        requiresApiKey = true,
        officialKeyUrl = "https://platform.minimax.io/",
        keyHelpLabel = "Precisa de chave API oficial MiniMax."
    );

    companion object {
        fun fromId(id: String): JarvisEngineType = entries.firstOrNull { it.id == id } ?: GEMINI_CLOUD
    }
}

enum class PerformanceProfile(val id: String, val label: String) {
    BATTERY_SAVER("battery_saver", "Economia de Bateria"),
    BALANCED("balanced", "Equilibrado"),
    MAX_PERFORMANCE("max_performance", "Desempenho Máximo");

    companion object {
        fun fromId(id: String): PerformanceProfile = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class JarvisModelSpec(
    val id: String,
    val name: String,
    val engine: JarvisEngineType,
    val sizeGb: Double,
    val minRamGb: Double,
    val relativeCostPer1kBrl: Double,
    val speedLabel: String,
    val description: String
)

data class RoutingDecision(
    val difficultyScore: Float, // 0.0 - 1.0
    val useLocal: Boolean,
    val routeLabel: String,
    val selectedModel: String,
    val estimatedCostBrl: Double,
    val reason: String
)

data class TelemetrySample(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val modelName: String,
    val agentId: String,
    val isLocal: Boolean,
    val latencyMs: Long,
    val promptTokens: Int,
    val completionTokens: Int,
    val estimatedCostBrl: Double,
    val estimatedEnergyMwh: Double,
    val difficultyScore: Float
)

data class JarvisSkill(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String,
    val category: String = "Geral",
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val sourceUrl: String = ""
)

data class LearningEvent(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val kind: String, // "SUCESSO", "CORRECAO", "PREFERENCIA", "MECANICA", "MELHORIA"
    val summary: String,
    val detail: String = ""
)

data class LearningSnapshot(
    val preferredResponseStyle: String = "Direto e prático em português",
    val favoriteCarPart: String = "Motor",
    val favoriteCarColor: String = "#00D9FF",
    val temperature: Float = 0.6f,
    val fastMode: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class LearningProposal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val recommendedTemperature: Float,
    val recommendedFastMode: Boolean,
    val recommendedStyle: String
)

data class DataSourceConnector(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val connected: Boolean = false,
    val lastSyncMs: Long = 0L,
    val endpointOrAccount: String = "",
    val supportsLocalRead: Boolean = false
)

data class DiagnosticItem(
    val name: String,
    val status: String, // "OK", "AVISO", "ERRO"
    val detail: String
)

data class BenchmarkItem(
    val name: String,
    val valueText: String,
    val rating: String
)

data class ElevenLabsVoice(
    val voiceId: String,
    val name: String,
    val category: String = "premade",
    val previewUrl: String = "",
    val accent: String = ""
)

data class WhatsAppTemplateItem(
    val name: String,
    val language: String,
    val status: String,
    val bodyPreview: String = "",
    val paramCount: Int = 0
)

data class ScheduledTaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val channel: String, // "APP", "WHATSAPP", "TELEGRAM", "DISCORD"
    val command: String,
    val status: String, // "PENDENTE", "EXECUTANDO", "FEITO", "FALHOU", "CANCELADO"
    val scheduleLabel: String = "Agora",
    val result: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class ChannelAuditEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val channel: String,
    val direction: String, // "ENVIADA", "RECEBIDA", "ERRO", "BLOQUEADA"
    val target: String,
    val summary: String
)

data class CarPartSpec(
    val id: String,
    val name: String,
    val system: String,
    val purpose: String,
    val specs: String,
    val colorHex: Long,
    val explodeOffsetX: Float,
    val explodeOffsetY: Float,
    val explodeOffsetZ: Float
)

data class MechanicalProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val carColorHex: String = "#00D9FF",
    val wheelStyle: String = "Esportiva 5 Raios",
    val engineType: String = "V8 Biturbo",
    val explodedAmount: Float = 0f,
    val xRayEnabled: Boolean = false,
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ConversationThread(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val agentId: String,
    val preview: String,
    val messageCount: Int = 1,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class OpenJarvisConfigState(
    val activePart: OpenJarvisPart = OpenJarvisPart.INTELLIGENCE,
    val activeAgent: JarvisAgentType = JarvisAgentType.ORCHESTRATOR,
    val activeWorkMode: JarvisWorkMode = JarvisWorkMode.ON_DEMAND,
    val activeEngine: JarvisEngineType = JarvisEngineType.GEMINI_CLOUD,
    val activeModelId: String = "gemini-4-hydrogen",
    val temperature: Float = 0.6f,
    val fastMode: Boolean = false,
    val routingThreshold: Float = 0.45f,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val telemetryOptIn: Boolean = false,
    val wakeWordEnabled: Boolean = true,
    val liveConversationEnabled: Boolean = false,
    val usePulsingSphere: Boolean = true,
    val handGestureEnabled: Boolean = false,
    val briefingHour: Int = 6,
    val briefingMinute: Int = 0,
    val briefingScheduled: Boolean = false,
    val mcpServerUrl: String = "",
    val serveHost: String = "127.0.0.1",
    val servePort: Int = 8765,
    val serveRunning: Boolean = false,
    val remoteJarvisUrl: String = "",
    val engineUrls: Map<String, String> = JarvisEngineType.entries.associate { it.id to it.defaultUrl },
    val engineModels: Map<String, String> = JarvisEngineType.entries.associate { it.id to it.defaultModel },
    val elevenLabsVoiceId: String = "",
    val elevenLabsVoiceName: String = "",
    val elevenLabsConnected: Boolean = false,
    val waConnected: Boolean = false,
    val waVerifiedName: String = "",
    val waDisplayPhone: String = "",
    val waRequireConfirmImportant: Boolean = true,
    val waAuthorizedNumbers: String = "",
    val waWebhookUrl: String = "https://seu-servidor-openjarvis.example/webhook/whatsapp",
    val telegramConnected: Boolean = false,
    val discordConnected: Boolean = false,
    val preferredStyle: String = "Direto e prático em português",
    val lastRoutingDecision: RoutingDecision? = null,
    val lastDoctorRunMs: Long = 0L,
    val onboardingCompleted: Boolean = false
)

object OpenJarvisCatalog {
    val models: List<JarvisModelSpec> = listOf(
        JarvisModelSpec("gemini-4-hydrogen", "Gemini 4 Hydrogen", JarvisEngineType.GEMINI_CLOUD, 0.0, 0.5, 0.002, "Muito rápido", "Nuvem principal via Firebase AI Logic (sem precisar de chave API)."),
        JarvisModelSpec("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", JarvisEngineType.GEMINI_CLOUD, 0.0, 0.5, 0.001, "Ultra rápido", "Resposta instantânea para comandos curtos e reserva na nuvem."),
        JarvisModelSpec("qwen2.5:3b", "Qwen 2.5 3B (Ollama)", JarvisEngineType.OLLAMA, 1.9, 4.0, 0.0, "Rápido local", "Modelo leve ideal para celular ou PC básico."),
        JarvisModelSpec("llama3.2:3b", "Llama 3.2 3B (Ollama)", JarvisEngineType.OLLAMA, 2.0, 4.0, 0.0, "Rápido local", "Excelente para resumos e comandos diários."),
        JarvisModelSpec("qwen2.5-coder:7b", "Qwen Coder 7B (vLLM)", JarvisEngineType.VLLM, 4.7, 8.0, 0.0, "Médio local", "Especialista em programação para servidor local."),
        JarvisModelSpec("llama-3.2-3b-sglang", "Llama 3.2 3B (SGLang)", JarvisEngineType.SGLANG, 2.1, 6.0, 0.0, "Rápido local", "Alta taxa de tokens com cache estruturado."),
        JarvisModelSpec("local-gguf-q4", "GGUF Q4 (llama.cpp)", JarvisEngineType.LLAMACPP, 2.4, 4.0, 0.0, "Offline local", "Execução quantizada compatível com servidor OpenAI."),
        JarvisModelSpec("gpt-4o-mini", "GPT-4o Mini", JarvisEngineType.OPENAI, 0.0, 0.5, 0.004, "Rápido nuvem", "Alternativa OpenAI econômica (requer chave)."),
        JarvisModelSpec("claude-3-5-haiku-latest", "Claude 3.5 Haiku", JarvisEngineType.ANTHROPIC, 0.0, 0.5, 0.006, "Rápido nuvem", "Alternativa Anthropic ágil para escrita e código."),
        JarvisModelSpec("openrouter-auto", "OpenRouter Auto", JarvisEngineType.OPENROUTER, 0.0, 0.5, 0.005, "Adaptável", "Roteia entre dezenas de modelos via OpenRouter."),
        JarvisModelSpec("MiniMax-Text-01", "MiniMax Text 01", JarvisEngineType.MINIMAX, 0.0, 0.5, 0.004, "Contexto longo", "Janela ampla para documentos extensos.")
    )

    val defaultSkills: List<JarvisSkill> = listOf(
        JarvisSkill("skill_mech", "Mecânica de Carros", "Identifica peças, explica sistemas (motor, freios, câmbio, suspensão) e orienta montagem 3D.", "Mecânica", true, true),
        JarvisSkill("skill_research", "Pesquisa Profunda", "Busca em várias fontes e entrega resumo direto com 2 resultados visuais e links acessíveis.", "Pesquisa", true, true),
        JarvisSkill("skill_music", "Música & Áudio", "Pesquisa faixas, controla reprodução e cria letras/estruturas musicais.", "Mídia", true, true),
        JarvisSkill("skill_video", "Vídeo & Roteiro", "Cria roteiros, storyboards e pesquisa vídeos para assistir no app.", "Mídia", true, true),
        JarvisSkill("skill_image", "Imagem & Visão", "Gera imagens e analisa fotos da câmera para reconhecer peças e objetos.", "Mídia", true, true),
        JarvisSkill("skill_code", "Engenharia de Código", "Escreve, explica, revisa e corrige código Kotlin, Python, JS e SQL.", "Código", true, true),
        JarvisSkill("skill_digest", "Resumo do Dia", "Reúne agenda, tarefas, notificações, clima e notícias em briefing falado.", "Produtividade", true, true),
        JarvisSkill("skill_monitor", "Monitoramento Contínuo", "Acompanha temas, lembretes e alterações importantes com alertas.", "Automação", true, true)
    )

    val defaultDataSources: List<DataSourceConnector> = listOf(
        DataSourceConnector("gmail", "Gmail", "Email", "Emails importantes e quem espera resposta.", false, 0L, "", false),
        DataSourceConnector("gcal", "Google Calendário", "Agenda", "Compromissos de hoje e próximos alarmes.", true, System.currentTimeMillis(), "Agenda local Android", true),
        DataSourceConnector("gtasks", "Google Tarefas", "Tarefas", "Listas de tarefas e prioridades do dia.", true, System.currentTimeMillis(), "Tarefas locais Raphael", true),
        DataSourceConnector("gdrive", "Google Drive", "Arquivos", "Documentos, PDFs e manuais mecânicos.", false, 0L, "", false),
        DataSourceConnector("notes", "Notas", "Conhecimento", "Anotações rápidas e memória persistente.", true, System.currentTimeMillis(), "Memória local", true),
        DataSourceConnector("docs", "Documentos", "Arquivos", "Arquivos anexados pelo usuário no app.", true, System.currentTimeMillis(), "Armazenamento interno", true),
        DataSourceConnector("github", "GitHub", "Código", "Repositórios, issues e trechos de código.", false, 0L, "", false),
        DataSourceConnector("notion", "Notion", "Conhecimento", "Bases de conhecimento e páginas de projeto.", false, 0L, "", false),
        DataSourceConnector("obsidian", "Obsidian", "Conhecimento", "Cofre local de notas Markdown.", false, 0L, "", false)
    )

    val carParts: List<CarPartSpec> = listOf(
        CarPartSpec("motor", "Motor", "Propulsão", "Converte combustível ou energia em torque para movimentar as rodas.", "V8 / V6 / Elétrico • 380–650 cv", 0xFFFF5A5F, 0f, -0.55f, 1.35f),
        CarPartSpec("rodas", "Rodas & Pneus", "Rolagem", "Garantem tração, aderência e estabilidade em curvas e frenagens.", "Aro 19\"–21\" • Liga leve", 0xFF38BDF8, 1.55f, 0.35f, 0f),
        CarPartSpec("freios", "Freios a Disco", "Segurança", "Convertem energia cinética em calor para parar o veículo com segurança.", "Discos ventilados 380mm • 6 pistões", 0xFFF59E0B, -1.25f, 0.32f, 0.25f),
        CarPartSpec("suspensao", "Suspensão", "Estabilidade", "Absorve irregularidades da pista e mantém os pneus sempre em contato.", "Duplo A • Amortecedores reguláveis", 0xFF10B981, 0f, 0.85f, 0.9f),
        CarPartSpec("cambio", "Câmbio", "Transmissão", "Adapta a rotação e o torque do motor conforme a velocidade.", "Automático dupla embreagem 8 marchas", 0xFF8B5CF6, 0f, 0.15f, -0.35f),
        CarPartSpec("direcao", "Direção", "Controle", "Traduz o giro do volante em esterçamento preciso das rodas dianteiras.", "Assistência elétrica progressiva", 0xFF00D9FF, -0.55f, -0.3f, 0.85f),
        CarPartSpec("bateria", "Bateria", "Elétrica", "Alimenta partida, sensores, iluminação, central e sistemas híbridos.", "12V AGM / Pack Íon-Lítio 400V", 0xFFFACC15, 0.95f, -0.4f, 0.7f),
        CarPartSpec("portas", "Portas & Carroceria", "Estrutura", "Protegem ocupantes, melhoram aerodinâmica e definem o visual.", "Alumínio + fibra de carbono", 0xFFEC4899, 1.6f, -0.35f, -0.2f),
        CarPartSpec("interior", "Interior & Cockpit", "Conforto", "Reúne bancos, painel digital, volante e ergonomia do condutor.", "Cockpit digital • Bancos esportivos", 0xFF14B8A6, 0f, -1.15f, -0.15f)
    )

    val carColorPresets: List<Pair<String, String>> = listOf(
        "Ciano Holo" to "#00D9FF",
        "Vermelho Corsa" to "#FF3B5C",
        "Ouro Turbo" to "#F59E0B",
        "Verde Esmeralda" to "#10B981",
        "Violeta Plasma" to "#8B5CF6",
        "Azul Safira" to "#2563EB",
        "Branco Pérola" to "#E2E8F0",
        "Grafite Stealth" to "#475569"
    )

    val wheelStyles: List<String> = listOf(
        "Esportiva 5 Raios",
        "Turbina Aero",
        "Multirraio Forged",
        "Off-Road Beadlock"
    )

    val engineTypes: List<String> = listOf(
        "V8 Biturbo",
        "V6 Híbrido",
        "4 Cil. Turbo",
        "Elétrico Dual Motor"
    )
}
