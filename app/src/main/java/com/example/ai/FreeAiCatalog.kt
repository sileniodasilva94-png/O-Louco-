package com.example.ai

import com.example.config.AiProviderType

/**
 * Full visual catalog of 36+ real AI engines & platforms organized by area.
 * Includes keyless defaults active out of the box plus major cloud/local AIs
 * so the user can switch providers at any time with a single tap.
 */
enum class KeylessArea(val label: String, val badge: String, val summary: String) {
    TODAS("Todas", "36+ IAs", "Catálogo visual completo com todas as IAs prontas e opcionais"),
    CONVERSA("Conversa", "13 IAs", "Gemini, OpenAI, xAI Grok, OpenRouter, Groq, Claude, DeepSeek e mais"),
    IMAGEM("Imagens", "7 IAs", "Pollinations, Hugging Face FLUX, AI Horde, Midjourney, Ideogram, Leonardo"),
    PESQUISA("Pesquisa", "4 IAs", "Tavily/Brave Search, Perplexity, Wikipédia e DuckDuckGo"),
    CODIGO("Código", "4 IAs", "Qwen-Coder, GitHub Copilot, Cursor, OpenAI"),
    ESCRITA("Escrita & PDF", "3 IAs", "Pollinations OpenAI, Mistral e motor PDF A4 offline"),
    TRADUCAO("Tradução", "2 IAs", "MyMemory API gratuita e DeepL / Pollinations contextual"),
    MUSICA("Música", "4 IAs", "Suno, Udio, Boppy e letras/acordes internos"),
    VIDEO("Vídeo", "6 IAs", "Kling, Luma, Runway, Pika, Hailuo e Storyboard Flux"),
    VOZ("Voz", "5 IAs", "StreamElements, Google TTS, Edge-TTS, ElevenLabs e Android Local")
}

data class KeylessEngineEntry(
    val id: String,
    val area: KeylessArea,
    val name: String,
    val roleLabel: String,
    val description: String,
    val isBuiltIn: Boolean,
    val monogram: String,
    val brandColorHex: Long,
    val domain: String? = null,
    val externalUrl: String? = null,
    val selectableModelId: String? = null,
    val providerType: AiProviderType? = null
) {
    val logoUrl: String?
        get() = domain?.takeIf { it.isNotBlank() }?.let {
            "https://www.google.com/s2/favicons?domain=$it&sz=128"
        }
}

object FreeAiCatalog {

    val engines: List<KeylessEngineEntry> = listOf(
        // 1. CONVERSA E TEXTO (13 IAs)
        KeylessEngineEntry(
            id = "chat_gemini",
            area = KeylessArea.CONVERSA,
            name = "Google Gemini (AI Studio)",
            roleLabel = "CHAVE / PADRÃO",
            description = "Mesma chave das chamadas de voz, suporte a texto, visão e Google Search grounding.",
            isBuiltIn = true,
            monogram = "Ge",
            brandColorHex = 0xFF4285F4,
            domain = "aistudio.google.com",
            externalUrl = "https://aistudio.google.com/apikey",
            providerType = AiProviderType.GEMINI_REST
        ),
        KeylessEngineEntry(
            id = "chat_openai_api",
            area = KeylessArea.CONVERSA,
            name = "OpenAI (GPT-6)",
            roleLabel = "CHAVE API",
            description = "Modelos GPT-6 atuais (gpt-6-luna, gpt-6.1-terra, gpt-6.2-sol) com busca ao vivo na sua chave.",
            isBuiltIn = true,
            monogram = "OA",
            brandColorHex = 0xFF10A37F,
            domain = "openai.com",
            externalUrl = "https://platform.openai.com/api-keys",
            providerType = AiProviderType.OPENAI
        ),
        KeylessEngineEntry(
            id = "chat_xai_grok",
            area = KeylessArea.CONVERSA,
            name = "xAI Grok",
            roleLabel = "CHAVE API",
            description = "Modelos Grok 4 atuais (grok-4.3 / 4.5 / 4.6 / 4.7) com busca ao vivo na sua chave.",
            isBuiltIn = true,
            monogram = "Gk",
            brandColorHex = 0xFFE5E7EB,
            domain = "x.ai",
            externalUrl = "https://console.x.ai",
            providerType = AiProviderType.XAI_GROK
        ),
        KeylessEngineEntry(
            id = "chat_openrouter",
            area = KeylessArea.CONVERSA,
            name = "OpenRouter (:free)",
            roleLabel = "VÁRIOS GRÁTIS",
            description = "Usa openrouter/free e modelos :free atuais (Gemma 4, Nemotron 3.5, GLM 5.3) ao vivo.",
            isBuiltIn = true,
            monogram = "OR",
            brandColorHex = 0xFF6366F1,
            domain = "openrouter.ai",
            externalUrl = "https://openrouter.ai/keys",
            providerType = AiProviderType.OPENROUTER
        ),
        KeylessEngineEntry(
            id = "chat_groq",
            area = KeylessArea.CONVERSA,
            name = "Groq (GPT-OSS • Atuais)",
            roleLabel = "ULTRA-RÁPIDO",
            description = "Velocidade absurda com plano gratuito em openai/gpt-oss-120b e modelos ativos ao vivo.",
            isBuiltIn = true,
            monogram = "Gq",
            brandColorHex = 0xFFF97316,
            domain = "groq.com",
            externalUrl = "https://console.groq.com/keys",
            providerType = AiProviderType.GROQ
        ),
        KeylessEngineEntry(
            id = "chat_poll_openai",
            area = KeylessArea.CONVERSA,
            name = "Pollinations • OpenAI",
            roleLabel = "SEM CHAVE • GRÁTIS",
            description = "Pronto a usar imediatamente no chat principal sem API key nem login.",
            isBuiltIn = true,
            monogram = "Po",
            brandColorHex = 0xFF00D9FF,
            domain = "pollinations.ai",
            externalUrl = "https://pollinations.ai",
            selectableModelId = "openai",
            providerType = AiProviderType.POLLINATIONS
        ),
        KeylessEngineEntry(
            id = "chat_poll_mistral",
            area = KeylessArea.CONVERSA,
            name = "Mistral AI",
            roleLabel = "CHAVE / SEM CHAVE",
            description = "Modelos atuais (mistral-small-latest, medium, large) com chave ou via Pollinations.",
            isBuiltIn = true,
            monogram = "Mi",
            brandColorHex = 0xFFFF7000,
            domain = "mistral.ai",
            externalUrl = "https://console.mistral.ai",
            selectableModelId = "mistral",
            providerType = AiProviderType.MISTRAL
        ),
        KeylessEngineEntry(
            id = "chat_poll_llama",
            area = KeylessArea.CONVERSA,
            name = "Meta Llama",
            roleLabel = "SEM CHAVE • LEVE",
            description = "Modelo open-source ágil ideal para telemóveis 32-bit via Pollinations.",
            isBuiltIn = true,
            monogram = "Lm",
            brandColorHex = 0xFF0668E1,
            domain = "llama.meta.com",
            externalUrl = "https://www.llama.com",
            selectableModelId = "llama"
        ),
        KeylessEngineEntry(
            id = "chat_deepseek",
            area = KeylessArea.CONVERSA,
            name = "DeepSeek",
            roleLabel = "RACIOCÍNIO",
            description = "Forte em matemática, lógica e respostas estruturadas via Pollinations/web.",
            isBuiltIn = true,
            monogram = "Ds",
            brandColorHex = 0xFF4D6BFE,
            domain = "deepseek.com",
            externalUrl = "https://chat.deepseek.com",
            selectableModelId = "deepseek"
        ),
        KeylessEngineEntry(
            id = "chat_claude",
            area = KeylessArea.CONVERSA,
            name = "Anthropic Claude",
            roleLabel = "WEB / OPENROUTER",
            description = "Reconhecido pela escrita natural e análise profunda (use no site ou via OpenRouter).",
            isBuiltIn = false,
            monogram = "Cl",
            brandColorHex = 0xFFD97757,
            domain = "claude.ai",
            externalUrl = "https://claude.ai"
        ),
        KeylessEngineEntry(
            id = "chat_ollama",
            area = KeylessArea.CONVERSA,
            name = "Ollama (Local no PC)",
            roleLabel = "100% GRÁTIS LOCAL",
            description = "Corre Gemma 4, Llama ou Qwen no seu computador via túnel HTTPS sem gastar créditos.",
            isBuiltIn = true,
            monogram = "Ol",
            brandColorHex = 0xFFE2E8F0,
            domain = "ollama.com",
            externalUrl = "https://ollama.com"
        ),
        KeylessEngineEntry(
            id = "chat_huggingface",
            area = KeylessArea.CONVERSA,
            name = "Hugging Face Router",
            roleLabel = "TOKEN GRÁTIS",
            description = "DeepSeek-R1, Qwen e Llama atuais via router.huggingface.co/v1.",
            isBuiltIn = true,
            monogram = "HF",
            brandColorHex = 0xFFFFD21E,
            domain = "huggingface.co",
            externalUrl = "https://huggingface.co/settings/tokens",
            providerType = AiProviderType.HUGGINGFACE
        ),
        KeylessEngineEntry(
            id = "chat_qwen",
            area = KeylessArea.CONVERSA,
            name = "Qwen Chat",
            roleLabel = "WEB GRÁTIS",
            description = "Família Qwen da Alibaba para texto, código e raciocínio multilíngue.",
            isBuiltIn = false,
            monogram = "Qw",
            brandColorHex = 0xFF7C3AED,
            domain = "chat.qwen.ai",
            externalUrl = "https://chat.qwen.ai"
        ),

        // 2. IMAGENS (7 IAs)
        KeylessEngineEntry(
            id = "img_flux",
            area = KeylessArea.IMAGEM,
            name = "Pollinations • Flux",
            roleLabel = "1º ATIVO • SEM CHAVE",
            description = "Totalmente gratuito e sem chave para arte realista e ilustrações.",
            isBuiltIn = true,
            monogram = "Fl",
            brandColorHex = 0xFF00D9FF,
            domain = "pollinations.ai",
            externalUrl = "https://pollinations.ai",
            selectableModelId = "flux"
        ),
        KeylessEngineEntry(
            id = "img_turbo",
            area = KeylessArea.IMAGEM,
            name = "Pollinations • Turbo",
            roleLabel = "RÁPIDA • SEM CHAVE",
            description = "Geração instantânea de reserva quando o Flux está ocupado.",
            isBuiltIn = true,
            monogram = "Tb",
            brandColorHex = 0xFF38BDF8,
            domain = "pollinations.ai",
            selectableModelId = "turbo"
        ),
        KeylessEngineEntry(
            id = "img_aihorde",
            area = KeylessArea.IMAGEM,
            name = "AI Horde • SDXL",
            roleLabel = "ANÓNIMO • SEM CHAVE",
            description = "Rede comunitária gratuita de GPUs integrada diretamente no app.",
            isBuiltIn = true,
            monogram = "AH",
            brandColorHex = 0xFF8B5CF6,
            domain = "aihorde.net",
            externalUrl = "https://aihorde.net"
        ),
        KeylessEngineEntry(
            id = "img_hf_flux",
            area = KeylessArea.IMAGEM,
            name = "Hugging Face FLUX.1",
            roleLabel = "TOKEN GRÁTIS",
            description = "Inference API com FLUX.1-schnell e Stable Diffusion.",
            isBuiltIn = true,
            monogram = "HF",
            brandColorHex = 0xFFFFD21E,
            domain = "huggingface.co",
            externalUrl = "https://huggingface.co/settings/tokens"
        ),
        KeylessEngineEntry(
            id = "img_ideogram",
            area = KeylessArea.IMAGEM,
            name = "Ideogram AI",
            roleLabel = "CRÉDITOS GRÁTIS",
            description = "Excelente para logotipos, cartazes e texto perfeito dentro da imagem.",
            isBuiltIn = false,
            monogram = "Id",
            brandColorHex = 0xFFF43F5E,
            domain = "ideogram.ai",
            externalUrl = "https://ideogram.ai"
        ),
        KeylessEngineEntry(
            id = "img_leonardo",
            area = KeylessArea.IMAGEM,
            name = "Leonardo AI",
            roleLabel = "CRÉDITOS DIÁRIOS",
            description = "Estúdio criativo com créditos diários grátis para arte conceitual.",
            isBuiltIn = false,
            monogram = "Le",
            brandColorHex = 0xFFA855F7,
            domain = "leonardo.ai",
            externalUrl = "https://leonardo.ai"
        ),
        KeylessEngineEntry(
            id = "img_midjourney",
            area = KeylessArea.IMAGEM,
            name = "Midjourney",
            roleLabel = "WEB OFICIAL",
            description = "Referência mundial em fotografia artística e direção visual.",
            isBuiltIn = false,
            monogram = "MJ",
            brandColorHex = 0xFF64748B,
            domain = "midjourney.com",
            externalUrl = "https://www.midjourney.com"
        ),

        // 3. PESQUISA E SITES (4 IAs)
        KeylessEngineEntry(
            id = "search_tavily",
            area = KeylessArea.PESQUISA,
            name = "Tavily / Brave Search",
            roleLabel = "WEB INTEIRA • CHAVE",
            description = "Adicione na tela Chave para o Raphael pesquisar em toda a web.",
            isBuiltIn = true,
            monogram = "Tv",
            brandColorHex = 0xFF0EA5E9,
            domain = "tavily.com",
            externalUrl = "https://app.tavily.com/home"
        ),
        KeylessEngineEntry(
            id = "search_perplexity",
            area = KeylessArea.PESQUISA,
            name = "Perplexity AI",
            roleLabel = "WEB GRÁTIS",
            description = "Respostas pesquisadas com fontes verificadas em tempo real.",
            isBuiltIn = false,
            monogram = "Px",
            brandColorHex = 0xFF20B2AA,
            domain = "perplexity.ai",
            externalUrl = "https://www.perplexity.ai"
        ),
        KeylessEngineEntry(
            id = "search_wiki",
            area = KeylessArea.PESQUISA,
            name = "Wikipédia PT/EN API",
            roleLabel = "ATIVO • COM IMAGENS",
            description = "Factos, resumos e imagens reais de referência sem chave.",
            isBuiltIn = true,
            monogram = "Wk",
            brandColorHex = 0xFFCBD5E1,
            domain = "wikipedia.org",
            externalUrl = "https://pt.wikipedia.org"
        ),
        KeylessEngineEntry(
            id = "search_ddg",
            area = KeylessArea.PESQUISA,
            name = "DuckDuckGo Instant",
            roleLabel = "RESERVA • SEM CHAVE",
            description = "Pesquisa rápida privada integrada diretamente ao Raphael.",
            isBuiltIn = true,
            monogram = "DD",
            brandColorHex = 0xFFDE5833,
            domain = "duckduckgo.com",
            externalUrl = "https://duckduckgo.com"
        ),

        // 4. CÓDIGO (4 IAs)
        KeylessEngineEntry(
            id = "code_qwen",
            area = KeylessArea.CODIGO,
            name = "Qwen-Coder",
            roleLabel = "ATIVO • SEM CHAVE",
            description = "Especializado em Kotlin, Android, Python, JS e depuração.",
            isBuiltIn = true,
            monogram = "QC",
            brandColorHex = 0xFF7C3AED,
            domain = "qwenlm.github.io",
            selectableModelId = "qwen-coder"
        ),
        KeylessEngineEntry(
            id = "code_openai",
            area = KeylessArea.CODIGO,
            name = "Pollinations • OpenAI",
            roleLabel = "RESERVA • SEM CHAVE",
            description = "Explicação de código e revisão de erros sem chave.",
            isBuiltIn = true,
            monogram = "OA",
            brandColorHex = 0xFF00D9FF,
            domain = "pollinations.ai",
            selectableModelId = "openai"
        ),
        KeylessEngineEntry(
            id = "code_copilot",
            area = KeylessArea.CODIGO,
            name = "GitHub Copilot",
            roleLabel = "WEB / IDE",
            description = "Assistente de programação oficial da Microsoft e GitHub.",
            isBuiltIn = false,
            monogram = "GH",
            brandColorHex = 0xFF38BDF8,
            domain = "github.com",
            externalUrl = "https://github.com/features/copilot"
        ),
        KeylessEngineEntry(
            id = "code_cursor",
            area = KeylessArea.CODIGO,
            name = "Cursor AI",
            roleLabel = "EDITOR PC",
            description = "Editor de código inteligente para projetos completos.",
            isBuiltIn = false,
            monogram = "Cu",
            brandColorHex = 0xFF94A3B8,
            domain = "cursor.com",
            externalUrl = "https://www.cursor.com"
        ),

        // 5. ESCRITA & PDF
        KeylessEngineEntry(
            id = "write_openai",
            area = KeylessArea.ESCRITA,
            name = "Pollinations • Escrita",
            roleLabel = "ATIVO • SEM CHAVE",
            description = "Documentos, e-mails, relatórios e histórias em português.",
            isBuiltIn = true,
            monogram = "Es",
            brandColorHex = 0xFF00D9FF,
            domain = "pollinations.ai"
        ),
        KeylessEngineEntry(
            id = "write_mistral",
            area = KeylessArea.ESCRITA,
            name = "Mistral • Redação",
            roleLabel = "RESERVA • SEM CHAVE",
            description = "Redação natural em português europeu e brasileiro.",
            isBuiltIn = true,
            monogram = "Mi",
            brandColorHex = 0xFFFF7000,
            domain = "mistral.ai"
        ),
        KeylessEngineEntry(
            id = "write_pdf",
            area = KeylessArea.ESCRITA,
            name = "Motor PDF A4 Offline",
            roleLabel = "LOCAL • SEM INTERNET",
            description = "Exporta e partilha PDFs reais diretamente do telemóvel.",
            isBuiltIn = true,
            monogram = "PDF",
            brandColorHex = 0xFFEF4444
        ),

        // 6. TRADUÇÃO
        KeylessEngineEntry(
            id = "trans_mymemory",
            area = KeylessArea.TRADUCAO,
            name = "MyMemory API",
            roleLabel = "ATIVO • SEM CHAVE",
            description = "Tradução direta gratuita em dezenas de idiomas.",
            isBuiltIn = true,
            monogram = "MM",
            brandColorHex = 0xFF10B981,
            domain = "mymemory.translated.net",
            externalUrl = "https://mymemory.translated.net"
        ),
        KeylessEngineEntry(
            id = "trans_deepl",
            area = KeylessArea.TRADUCAO,
            name = "DeepL Translator",
            roleLabel = "WEB GRÁTIS",
            description = "Qualidade premium para traduções profissionais e naturais.",
            isBuiltIn = false,
            monogram = "DL",
            brandColorHex = 0xFF0F2B46,
            domain = "deepl.com",
            externalUrl = "https://www.deepl.com/translator"
        ),

        // 7. MÚSICA
        KeylessEngineEntry(
            id = "music_poll",
            area = KeylessArea.MUSICA,
            name = "Letras & Acordes Internos",
            roleLabel = "INTEGRADA • SEM CHAVE",
            description = "Compõe letras, BPM, tom e direção musical dentro do Raphael.",
            isBuiltIn = true,
            monogram = "♪",
            brandColorHex = 0xFF8B5CF6
        ),
        KeylessEngineEntry(
            id = "music_suno",
            area = KeylessArea.MUSICA,
            name = "Suno AI",
            roleLabel = "CRÉDITOS DIÁRIOS",
            description = "Gera músicas completas com voz realista no site/app.",
            isBuiltIn = false,
            monogram = "Su",
            brandColorHex = 0xFFF59E0B,
            domain = "suno.com",
            externalUrl = "https://suno.com"
        ),
        KeylessEngineEntry(
            id = "music_udio",
            area = KeylessArea.MUSICA,
            name = "Udio",
            roleLabel = "CRÉDITOS DIÁRIOS",
            description = "Arranjos musicais ricos e vozes expressivas grátis todo dia.",
            isBuiltIn = false,
            monogram = "Ud",
            brandColorHex = 0xFFEC4899,
            domain = "udio.com",
            externalUrl = "https://www.udio.com"
        ),
        KeylessEngineEntry(
            id = "music_boppy",
            area = KeylessArea.MUSICA,
            name = "Boppy Music",
            roleLabel = "WEB SEM LOGIN",
            description = "Criação musical rápida direto no navegador.",
            isBuiltIn = false,
            monogram = "Bo",
            brandColorHex = 0xFF14B8A6,
            domain = "boppy.me",
            externalUrl = "https://boppy.me"
        ),

        // 8. VÍDEO
        KeylessEngineEntry(
            id = "vid_storyboard",
            area = KeylessArea.VIDEO,
            name = "Storyboard + Frame Flux",
            roleLabel = "INTEGRADA • SEM CHAVE",
            description = "Cria roteiro cena a cena e imagem de referência no Raphael.",
            isBuiltIn = true,
            monogram = "Sb",
            brandColorHex = 0xFF8B5CF6
        ),
        KeylessEngineEntry(
            id = "vid_kling",
            area = KeylessArea.VIDEO,
            name = "Kling AI",
            roleLabel = "CRÉDITOS GRÁTIS",
            description = "Anima prompts e imagens em vídeo cinematográfico.",
            isBuiltIn = false,
            monogram = "Kl",
            brandColorHex = 0xFF10B981,
            domain = "klingai.com",
            externalUrl = "https://klingai.com"
        ),
        KeylessEngineEntry(
            id = "vid_luma",
            area = KeylessArea.VIDEO,
            name = "Luma Dream Machine",
            roleLabel = "CRÉDITOS GRÁTIS",
            description = "Clipes fluidos de alta qualidade a partir de texto ou foto.",
            isBuiltIn = false,
            monogram = "Lu",
            brandColorHex = 0xFF06B6D4,
            domain = "lumalabs.ai",
            externalUrl = "https://lumalabs.ai/dream-machine"
        ),
        KeylessEngineEntry(
            id = "vid_runway",
            area = KeylessArea.VIDEO,
            name = "Runway Gen-4.5",
            roleLabel = "CRÉDITOS GRÁTIS",
            description = "Suite profissional de vídeo com IA (Gen-4 / Gen-4.5) com créditos gratuitos.",
            isBuiltIn = false,
            monogram = "Rw",
            brandColorHex = 0xFFE2E8F0,
            domain = "runwayml.com",
            externalUrl = "https://runwayml.com"
        ),
        KeylessEngineEntry(
            id = "vid_pika",
            area = KeylessArea.VIDEO,
            name = "Pika Art",
            roleLabel = "CRÉDITOS GRÁTIS",
            description = "Vídeos criativos curtos com efeitos e animação fácil.",
            isBuiltIn = false,
            monogram = "Pi",
            brandColorHex = 0xFFF472B6,
            domain = "pika.art",
            externalUrl = "https://pika.art"
        ),
        KeylessEngineEntry(
            id = "vid_hailuo",
            area = KeylessArea.VIDEO,
            name = "Hailuo AI (MiniMax)",
            roleLabel = "CRÉDITOS GRÁTIS",
            description = "Geração de vídeo realista rápida no navegador.",
            isBuiltIn = false,
            monogram = "Ha",
            brandColorHex = 0xFF3B82F6,
            domain = "hailuoai.video",
            externalUrl = "https://hailuoai.video"
        ),

        // 9. VOZ
        KeylessEngineEntry(
            id = "voice_se",
            area = KeylessArea.VOZ,
            name = "StreamElements Neural",
            roleLabel = "ATIVO • SEM CHAVE",
            description = "Ricardo (PT-BR), Cristiano (PT-PT) e Vitória sem API key.",
            isBuiltIn = true,
            monogram = "SE",
            brandColorHex = 0xFF22D3EE,
            domain = "streamelements.com"
        ),
        KeylessEngineEntry(
            id = "voice_gtts",
            area = KeylessArea.VOZ,
            name = "Google Translate TTS",
            roleLabel = "RESERVA • SEM CHAVE",
            description = "Pronúncia clara em português e failover automático.",
            isBuiltIn = true,
            monogram = "GT",
            brandColorHex = 0xFF4285F4,
            domain = "translate.google.com"
        ),
        KeylessEngineEntry(
            id = "voice_edge",
            area = KeylessArea.VOZ,
            name = "Edge-TTS",
            roleLabel = "GRÁTIS ILIMITADO",
            description = "Voz neural natural ilimitada via servidor HTTPS compatível.",
            isBuiltIn = true,
            monogram = "Ed",
            brandColorHex = 0xFF0078D4,
            domain = "github.com",
            externalUrl = "https://github.com/travisvn/openai-edge-tts"
        ),
        KeylessEngineEntry(
            id = "voice_eleven",
            area = KeylessArea.VOZ,
            name = "ElevenLabs",
            roleLabel = "COTA GRÁTIS",
            description = "Qualidade premium para vozes cinematográficas tipo Jarvis.",
            isBuiltIn = true,
            monogram = "EL",
            brandColorHex = 0xFFE5E7EB,
            domain = "elevenlabs.io",
            externalUrl = "https://elevenlabs.io/app/settings/api-keys"
        ),
        KeylessEngineEntry(
            id = "voice_android",
            area = KeylessArea.VOZ,
            name = "Voz Local Android",
            roleLabel = "OFFLINE INSTANTÂNEA",
            description = "Funciona sem internet escolhendo a melhor voz portuguesa instalada.",
            isBuiltIn = true,
            monogram = "An",
            brandColorHex = 0xFF3DDC84
        )
    )

    fun byArea(area: KeylessArea): List<KeylessEngineEntry> =
        if (area == KeylessArea.TODAS) engines else engines.filter { it.area == area }

    fun search(area: KeylessArea, query: String): List<KeylessEngineEntry> {
        val list = byArea(area)
        val q = query.trim().lowercase()
        if (q.isEmpty()) return list
        return list.filter {
            it.name.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.roleLabel.lowercase().contains(q) ||
                it.area.label.lowercase().contains(q)
        }
    }
}
