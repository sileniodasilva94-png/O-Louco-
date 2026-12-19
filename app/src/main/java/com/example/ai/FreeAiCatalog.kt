package com.example.ai

/**
 * Pure KEYLESS AI architecture catalog: every functional area of RAPHAEL AI 1988004
 * has at least 2 real engines/sources assigned with ZERO API keys required.
 */
enum class KeylessArea(val label: String, val badge: String, val summary: String) {
    TODAS("Todas", "MULTI-IA", "Todos os motores sem chave ligados ao Raphael"),
    CONVERSA("Conversa", "4 MOTORES", "Pollinations multi-modelo com troca automática se um ficar lento"),
    IMAGEM("Imagens", "3 MOTORES", "Pollinations Flux + Turbo + rede comunitária AI Horde"),
    PESQUISA("Pesquisa", "3 FONTES", "Wikipédia + DuckDuckGo + Pollinations Search com imagens reais"),
    CODIGO("Código", "2 MOTORES", "Qwen-Coder e OpenAI via Pollinations sem chave"),
    ESCRITA("Escrita & PDF", "3 MOTORES", "Pollinations OpenAI + Mistral + gerador PDF A4 offline"),
    TRADUCAO("Tradução", "2 MOTORES", "MyMemory API gratuita + Pollinations multilíngue"),
    MUSICA("Música", "3 OPÇÕES", "Letras/acordes internos + Boppy e Riffusion sem login"),
    VIDEO("Vídeo", "3 OPÇÕES", "Roteiro + storyboard Flux/AI Horde + portais web sem login"),
    VOZ("Voz", "3 MOTORES", "StreamElements Neural + Google Translate TTS + Android offline")
}

data class KeylessEngineEntry(
    val id: String,
    val area: KeylessArea,
    val name: String,
    val roleLabel: String, // e.g. "PRINCIPAL • INTEGRADA" or "RESERVA • INTEGRADA" or "WEB SEM LOGIN"
    val description: String,
    val isBuiltIn: Boolean,
    val externalUrl: String? = null,
    val selectableModelId: String? = null
)

object FreeAiCatalog {

    val engines: List<KeylessEngineEntry> = listOf(
        // CONVERSA (4 real keyless models)
        KeylessEngineEntry(
            id = "chat_openai",
            area = KeylessArea.CONVERSA,
            name = "Pollinations AI • OpenAI",
            roleLabel = "1º PRINCIPAL • SEM CHAVE",
            description = "Motor principal de conversa em português ligado ao cérebro do Raphael.",
            isBuiltIn = true,
            selectableModelId = "openai"
        ),
        KeylessEngineEntry(
            id = "chat_mistral",
            area = KeylessArea.CONVERSA,
            name = "Pollinations AI • Mistral",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Assume automaticamente se o motor principal demorar ou atingir limite.",
            isBuiltIn = true,
            selectableModelId = "mistral"
        ),
        KeylessEngineEntry(
            id = "chat_llama",
            area = KeylessArea.CONVERSA,
            name = "Pollinations AI • Llama",
            roleLabel = "3º RESERVA • SEM CHAVE",
            description = "Modelo rápido open-source ideal para respostas diretas em telemóveis 32-bit.",
            isBuiltIn = true,
            selectableModelId = "llama"
        ),
        KeylessEngineEntry(
            id = "chat_deepseek",
            area = KeylessArea.CONVERSA,
            name = "Pollinations AI • DeepSeek",
            roleLabel = "4º RESERVA • SEM CHAVE",
            description = "Focado em raciocínio lógico e explicações detalhadas sem API key.",
            isBuiltIn = true,
            selectableModelId = "deepseek"
        ),

        // IMAGENS (3 real keyless engines)
        KeylessEngineEntry(
            id = "img_flux",
            area = KeylessArea.IMAGEM,
            name = "Pollinations AI • Flux",
            roleLabel = "1º PRINCIPAL • SEM CHAVE",
            description = "Gera imagens realistas e arte digital em alta nitidez sem precisar de chave.",
            isBuiltIn = true,
            selectableModelId = "flux"
        ),
        KeylessEngineEntry(
            id = "img_turbo",
            area = KeylessArea.IMAGEM,
            name = "Pollinations AI • Turbo",
            roleLabel = "2º RÁPIDA • SEM CHAVE",
            description = "Geração mais leve e rápida quando o Flux está congestionado.",
            isBuiltIn = true,
            selectableModelId = "turbo"
        ),
        KeylessEngineEntry(
            id = "img_aihorde",
            area = KeylessArea.IMAGEM,
            name = "AI Horde • SDXL (Anónimo)",
            roleLabel = "3º RESERVA • SEM CHAVE",
            description = "Cluster aberto de GPUs voluntárias (acesso anónimo 0000000000). Ótimo fallback gratuito.",
            isBuiltIn = true,
            externalUrl = "https://aihorde.net"
        ),

        // PESQUISA (3 real keyless sources + reference images)
        KeylessEngineEntry(
            id = "search_wiki",
            area = KeylessArea.PESQUISA,
            name = "Wikipédia PT/EN API",
            roleLabel = "1º PRINCIPAL • COM IMAGENS",
            description = "Busca factos verificados, links oficiais e fotos reais de referência automaticamente.",
            isBuiltIn = true,
            externalUrl = "https://pt.wikipedia.org"
        ),
        KeylessEngineEntry(
            id = "search_ddg",
            area = KeylessArea.PESQUISA,
            name = "DuckDuckGo Instant API",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Complementa a pesquisa com resumos diretos, links e imagens sem rastreamento.",
            isBuiltIn = true,
            externalUrl = "https://duckduckgo.com"
        ),
        KeylessEngineEntry(
            id = "search_poll",
            area = KeylessArea.PESQUISA,
            name = "Pollinations AI • Síntese Web",
            roleLabel = "3º SÍNTESE • SEM CHAVE",
            description = "Compara e resume as fontes encontradas online em português claro.",
            isBuiltIn = true
        ),

        // CÓDIGO (2 real keyless engines)
        KeylessEngineEntry(
            id = "code_qwen",
            area = KeylessArea.CODIGO,
            name = "Pollinations AI • Qwen-Coder",
            roleLabel = "1º PRINCIPAL • SEM CHAVE",
            description = "Especializado em Kotlin, Android, Python, HTML, JavaScript e correção de bugs.",
            isBuiltIn = true,
            selectableModelId = "qwen-coder"
        ),
        KeylessEngineEntry(
            id = "code_openai",
            area = KeylessArea.CODIGO,
            name = "Pollinations AI • OpenAI",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Arquitetura de software, explicações passo a passo e revisão de código.",
            isBuiltIn = true,
            selectableModelId = "openai"
        ),

        // ESCRITA & PDF (3 built-in keyless engines)
        KeylessEngineEntry(
            id = "write_openai",
            area = KeylessArea.ESCRITA,
            name = "Pollinations AI • OpenAI",
            roleLabel = "1º PRINCIPAL • SEM CHAVE",
            description = "Histórias, relatórios, e-mails, redações e resumos bem estruturados.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "write_mistral",
            area = KeylessArea.ESCRITA,
            name = "Pollinations AI • Mistral",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Excelente estilo de escrita em português caso o principal falhe.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "write_pdf",
            area = KeylessArea.ESCRITA,
            name = "Motor PDF A4 Interno",
            roleLabel = "3º OFFLINE • SEM CHAVE",
            description = "Gera e partilha documentos PDF reais diretamente no telemóvel, mesmo sem internet.",
            isBuiltIn = true
        ),

        // TRADUÇÃO (2 real keyless engines)
        KeylessEngineEntry(
            id = "trans_mymemory",
            area = KeylessArea.TRADUCAO,
            name = "MyMemory Translation API",
            roleLabel = "1º DIRETA • SEM CHAVE",
            description = "API pública gratuita de tradução rápida entre português, inglês, espanhol, francês e mais.",
            isBuiltIn = true,
            externalUrl = "https://mymemory.translated.net"
        ),
        KeylessEngineEntry(
            id = "trans_poll",
            area = KeylessArea.TRADUCAO,
            name = "Pollinations AI • Tradutor Contextual",
            roleLabel = "2º CONTEXTUAL • SEM CHAVE",
            description = "Traduz expressões longas e textos completos mantendo o sentido natural.",
            isBuiltIn = true
        ),

        // MÚSICA (3 keyless options)
        KeylessEngineEntry(
            id = "music_poll",
            area = KeylessArea.MUSICA,
            name = "Pollinations AI • Letras & Acordes",
            roleLabel = "1º INTEGRADA • SEM CHAVE",
            description = "Cria letras originais, estrutura, estilo, BPM e progressão de acordes dentro do app.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "music_boppy",
            area = KeylessArea.MUSICA,
            name = "Boppy Music (Sem login)",
            roleLabel = "2º WEB SEM LOGIN",
            description = "Gera músicas com vocal ou instrumental diretamente no navegador sem conta.",
            isBuiltIn = false,
            externalUrl = "https://boppy.me"
        ),
        KeylessEngineEntry(
            id = "music_riff",
            area = KeylessArea.MUSICA,
            name = "Riffusion AI (Web Grátis)",
            roleLabel = "3º WEB SEM LOGIN",
            description = "Cria batidas e trechos musicais por texto diretamente na web.",
            isBuiltIn = false,
            externalUrl = "https://www.riffusionai.com"
        ),

        // VÍDEO (3 keyless options)
        KeylessEngineEntry(
            id = "vid_storyboard",
            area = KeylessArea.VIDEO,
            name = "Pollinations • Roteiro + Capa Flux",
            roleLabel = "1º INTEGRADA • SEM CHAVE",
            description = "Cria roteiro cena a cena (câmara, áudio, narração) e gera a arte de storyboard real.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "vid_aihorde",
            area = KeylessArea.VIDEO,
            name = "AI Horde • Cenas SDXL",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Gera frames visuais alternativos gratuitamente se o Flux estiver ocupado.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "vid_fluxweb",
            area = KeylessArea.VIDEO,
            name = "Flux AI Video (Web Demo)",
            roleLabel = "3º WEB • TESTE RÁPIDO",
            description = "Portal web externo para animar prompts/clipes curtos (sem chave no app).",
            isBuiltIn = false,
            externalUrl = "https://flux-ai.io"
        ),
        KeylessEngineEntry(
            id = "vid_hiapi",
            area = KeylessArea.VIDEO,
            name = "HiAPI Video Portal (Web Demo)",
            roleLabel = "4º WEB • TESTE RÁPIDO",
            description = "Teste rápido de geração de vídeo curto no navegador sem API key no app.",
            isBuiltIn = false,
            externalUrl = "https://hiapi.ai"
        ),

        // VOZ (3 real keyless engines)
        KeylessEngineEntry(
            id = "voice_se",
            area = KeylessArea.VOZ,
            name = "StreamElements Neural (PT)",
            roleLabel = "1º PRINCIPAL • SEM CHAVE",
            description = "Vozes reais cristalinas em português (Ricardo PT-BR, Cristiano PT-PT, Vitória PT-BR).",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "voice_gtts",
            area = KeylessArea.VOZ,
            name = "Google Translate TTS (PT)",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Pronúncia natural em português sem chave e sem travar.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "voice_android",
            area = KeylessArea.VOZ,
            name = "Voz Local Android (Offline)",
            roleLabel = "3º OFFLINE • INSTANTÂNEA",
            description = "Escolhe automaticamente a melhor voz portuguesa instalada no telemóvel.",
            isBuiltIn = true
        )
    )

    fun byArea(area: KeylessArea): List<KeylessEngineEntry> =
        if (area == KeylessArea.TODAS) engines else engines.filter { it.area == area }
}
