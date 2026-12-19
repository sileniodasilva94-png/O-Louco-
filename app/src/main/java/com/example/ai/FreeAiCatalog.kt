package com.example.ai

/**
 * Unified AI Catalog combining:
 *  - Pure ZERO-KEY engines active out of the box (Pollinations, AI Horde, Wikipedia, DuckDuckGo, MyMemory, StreamElements, Google Translate TTS, Android Local)
 *  - Optional power integrations requested by the user (Google AI Studio Gemini, Groq, OpenRouter, Ollama Local, Hugging Face, Kling, Luma, Runway, Suno, Udio, Edge-TTS, ElevenLabs)
 */
enum class KeylessArea(val label: String, val badge: String, val summary: String) {
    TODAS("Todas", "COMPLETO", "Todos os motores prontos (sem chave) e integrações opcionais"),
    CONVERSA("Conversa", "8 OPÇÕES", "Pollinations sem chave + Gemini, Groq, OpenRouter e Ollama"),
    IMAGEM("Imagens", "3 MOTORES", "Pollinations Flux/Turbo (sem chave) + AI Horde + Hugging Face"),
    PESQUISA("Pesquisa", "3 FONTES", "Wikipédia (com imagens) + DuckDuckGo + Pollinations"),
    CODIGO("Código", "2+ MOTORES", "Qwen-Coder, OpenAI (sem chave) e chaves opcionais"),
    ESCRITA("Escrita & PDF", "3 MOTORES", "Pollinations OpenAI + Mistral + PDF A4 offline"),
    TRADUCAO("Tradução", "2 MOTORES", "MyMemory API gratuita + Pollinations contextual"),
    MUSICA("Música", "4 OPÇÕES", "Letras/acordes internos + Suno, Udio, Boppy e Riffusion"),
    VIDEO("Vídeo", "5 OPÇÕES", "Roteiro + storyboard Flux + Kling, Luma, Runway e Hugging Face"),
    VOZ("Voz", "5 MOTORES", "StreamElements + Google TTS + Android + Edge-TTS + ElevenLabs")
}

data class KeylessEngineEntry(
    val id: String,
    val area: KeylessArea,
    val name: String,
    val roleLabel: String,
    val description: String,
    val isBuiltIn: Boolean,
    val externalUrl: String? = null,
    val selectableModelId: String? = null
)

object FreeAiCatalog {

    val engines: List<KeylessEngineEntry> = listOf(
        // 1. CONVERSA E TEXTO (Keyless first + requested optional engines)
        KeylessEngineEntry(
            id = "chat_openai",
            area = KeylessArea.CONVERSA,
            name = "Pollinations.ai • OpenAI",
            roleLabel = "1º ATIVO • SEM CHAVE",
            description = "Funciona imediatamente sem API key e sem login no chat principal.",
            isBuiltIn = true,
            selectableModelId = "openai"
        ),
        KeylessEngineEntry(
            id = "chat_mistral",
            area = KeylessArea.CONVERSA,
            name = "Pollinations.ai • Mistral",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Assume automaticamente se o principal ficar ocupado.",
            isBuiltIn = true,
            selectableModelId = "mistral"
        ),
        KeylessEngineEntry(
            id = "chat_llama",
            area = KeylessArea.CONVERSA,
            name = "Pollinations.ai • Llama",
            roleLabel = "3º RESERVA • SEM CHAVE",
            description = "Modelo rápido open-source ideal para telemóveis 32-bit.",
            isBuiltIn = true,
            selectableModelId = "llama"
        ),
        KeylessEngineEntry(
            id = "chat_deepseek",
            area = KeylessArea.CONVERSA,
            name = "Pollinations.ai • DeepSeek",
            roleLabel = "4º RESERVA • SEM CHAVE",
            description = "Focado em raciocínio lógico e respostas estruturadas.",
            isBuiltIn = true,
            selectableModelId = "deepseek"
        ),
        KeylessEngineEntry(
            id = "chat_gemini_opt",
            area = KeylessArea.CONVERSA,
            name = "Google AI Studio (Gemini)",
            roleLabel = "OPCIONAL • CHAVE GRÁTIS",
            description = "Camada gratuita excelente para texto, imagem e visão. Configure abaixo se quiser usar.",
            isBuiltIn = true,
            externalUrl = "https://aistudio.google.com/apikey"
        ),
        KeylessEngineEntry(
            id = "chat_groq_opt",
            area = KeylessArea.CONVERSA,
            name = "Groq (Llama 3.3 Ultra-Rápido)",
            roleLabel = "OPCIONAL • CHAVE GRÁTIS",
            description = "Velocidade absurda nas respostas com Llama 3 e modelos abertos.",
            isBuiltIn = true,
            externalUrl = "https://console.groq.com/keys"
        ),
        KeylessEngineEntry(
            id = "chat_openrouter_opt",
            area = KeylessArea.CONVERSA,
            name = "OpenRouter (Modelos :free)",
            roleLabel = "OPCIONAL • CHAVE GRÁTIS",
            description = "Vários modelos gratuitos numa só chave sem mudar o código.",
            isBuiltIn = true,
            externalUrl = "https://openrouter.ai/keys"
        ),
        KeylessEngineEntry(
            id = "chat_ollama_opt",
            area = KeylessArea.CONVERSA,
            name = "Ollama (Local no PC)",
            roleLabel = "OPCIONAL • 100% GRÁTIS",
            description = "Roda Llama e Gemma no seu computador via túnel HTTPS sem gastar internet nem créditos.",
            isBuiltIn = true,
            externalUrl = "https://ollama.com"
        ),

        // 2. CRIAÇÃO DE IMAGENS
        KeylessEngineEntry(
            id = "img_flux",
            area = KeylessArea.IMAGEM,
            name = "Pollinations.ai • Flux",
            roleLabel = "1º ATIVO • SEM CHAVE",
            description = "Totalmente gratuito e sem chave para gerar imagens realistas e arte digital.",
            isBuiltIn = true,
            selectableModelId = "flux"
        ),
        KeylessEngineEntry(
            id = "img_turbo",
            area = KeylessArea.IMAGEM,
            name = "Pollinations.ai • Turbo",
            roleLabel = "2º RÁPIDA • SEM CHAVE",
            description = "Fallback ultrarrápido sem chave quando o Flux está cheio.",
            isBuiltIn = true,
            selectableModelId = "turbo"
        ),
        KeylessEngineEntry(
            id = "img_aihorde",
            area = KeylessArea.IMAGEM,
            name = "AI Horde • SDXL (Anónimo)",
            roleLabel = "3º RESERVA • SEM CHAVE",
            description = "Cluster comunitário aberto de GPUs sem registo nem chave.",
            isBuiltIn = true,
            externalUrl = "https://aihorde.net"
        ),
        KeylessEngineEntry(
            id = "img_hf",
            area = KeylessArea.IMAGEM,
            name = "Hugging Face (FLUX / SD)",
            roleLabel = "OPCIONAL • TOKEN GRÁTIS",
            description = "Acesso gratuito com limite a Flux e Stable Diffusion pela Inference API.",
            isBuiltIn = true,
            externalUrl = "https://huggingface.co/settings/tokens"
        ),

        // 3. PESQUISA E SITES
        KeylessEngineEntry(
            id = "search_wiki",
            area = KeylessArea.PESQUISA,
            name = "Wikipédia PT/EN API",
            roleLabel = "1º ATIVO • COM IMAGENS",
            description = "Factos verificados, links oficiais e imagem real de referência.",
            isBuiltIn = true,
            externalUrl = "https://pt.wikipedia.org"
        ),
        KeylessEngineEntry(
            id = "search_ddg",
            area = KeylessArea.PESQUISA,
            name = "DuckDuckGo Instant API",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Resumos rápidos, links e imagens sem rastreamento.",
            isBuiltIn = true,
            externalUrl = "https://duckduckgo.com"
        ),
        KeylessEngineEntry(
            id = "search_poll",
            area = KeylessArea.PESQUISA,
            name = "Pollinations.ai • Síntese",
            roleLabel = "3º SÍNTESE • SEM CHAVE",
            description = "Compara e resume as fontes encontradas online em português.",
            isBuiltIn = true
        ),

        // 4. PROGRAMAÇÃO
        KeylessEngineEntry(
            id = "code_qwen",
            area = KeylessArea.CODIGO,
            name = "Pollinations.ai • Qwen-Coder",
            roleLabel = "1º ATIVO • SEM CHAVE",
            description = "Especializado em Kotlin, Android, Python, HTML, JS e correção de erros.",
            isBuiltIn = true,
            selectableModelId = "qwen-coder"
        ),
        KeylessEngineEntry(
            id = "code_openai",
            area = KeylessArea.CODIGO,
            name = "Pollinations.ai • OpenAI",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Revisão de código e explicações passo a passo sem chave.",
            isBuiltIn = true,
            selectableModelId = "openai"
        ),

        // 5. ESCRITA & PDF
        KeylessEngineEntry(
            id = "write_openai",
            area = KeylessArea.ESCRITA,
            name = "Pollinations.ai • OpenAI",
            roleLabel = "1º ATIVO • SEM CHAVE",
            description = "Histórias, relatórios, e-mails e documentos estruturados.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "write_mistral",
            area = KeylessArea.ESCRITA,
            name = "Pollinations.ai • Mistral",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Excelente escrita em português caso o principal falhe.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "write_pdf",
            area = KeylessArea.ESCRITA,
            name = "Motor PDF A4 Interno",
            roleLabel = "3º OFFLINE • SEM CHAVE",
            description = "Exporta e partilha documentos PDF reais mesmo sem internet.",
            isBuiltIn = true
        ),

        // 6. TRADUÇÃO
        KeylessEngineEntry(
            id = "trans_mymemory",
            area = KeylessArea.TRADUCAO,
            name = "MyMemory Translation API",
            roleLabel = "1º ATIVO • SEM CHAVE",
            description = "Tradução direta gratuita entre português, inglês, espanhol, francês e outros.",
            isBuiltIn = true,
            externalUrl = "https://mymemory.translated.net"
        ),
        KeylessEngineEntry(
            id = "trans_poll",
            area = KeylessArea.TRADUCAO,
            name = "Pollinations.ai • Contextual",
            roleLabel = "2º RESERVA • SEM CHAVE",
            description = "Traduz textos longos mantendo naturalidade e contexto.",
            isBuiltIn = true
        ),

        // 7. MÚSICA (Suno, Udio, Boppy, Riffusion + internal lyrics)
        KeylessEngineEntry(
            id = "music_poll",
            area = KeylessArea.MUSICA,
            name = "Pollinations.ai • Letras & Acordes",
            roleLabel = "1º INTEGRADA • SEM CHAVE",
            description = "Compõe letras, BPM, acordes e estilo dentro do Raphael.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "music_suno",
            area = KeylessArea.MUSICA,
            name = "Suno AI",
            roleLabel = "CRÉDITOS DIÁRIOS GRÁTIS",
            description = "Melhor gerador de músicas completas com voz no site/app (sem API gratuita oficial).",
            isBuiltIn = false,
            externalUrl = "https://suno.com"
        ),
        KeylessEngineEntry(
            id = "music_udio",
            area = KeylessArea.MUSICA,
            name = "Udio",
            roleLabel = "CRÉDITOS DIÁRIOS GRÁTIS",
            description = "Excelente qualidade musical e arranjos criativos direto no site.",
            isBuiltIn = false,
            externalUrl = "https://www.udio.com"
        ),
        KeylessEngineEntry(
            id = "music_boppy",
            area = KeylessArea.MUSICA,
            name = "Boppy Music",
            roleLabel = "WEB SEM LOGIN",
            description = "Criação rápida de música no navegador sem conta.",
            isBuiltIn = false,
            externalUrl = "https://boppy.me"
        ),

        // 8. CRIAÇÃO DE VÍDEO (Kling, Luma, Runway, HF + internal storyboard)
        KeylessEngineEntry(
            id = "vid_storyboard",
            area = KeylessArea.VIDEO,
            name = "Pollinations • Roteiro + Capa Flux",
            roleLabel = "1º INTEGRADA • SEM CHAVE",
            description = "Cria o roteiro cena a cena e a imagem de referência internamente.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "vid_kling",
            area = KeylessArea.VIDEO,
            name = "Kling AI",
            roleLabel = "CRÉDITOS GRÁTIS NO SITE",
            description = "Anima prompts e imagens de storyboard em vídeo realista.",
            isBuiltIn = false,
            externalUrl = "https://klingai.com"
        ),
        KeylessEngineEntry(
            id = "vid_luma",
            area = KeylessArea.VIDEO,
            name = "Luma Dream Machine",
            roleLabel = "CRÉDITOS GRÁTIS NO SITE",
            description = "Gera clipes fluidos de alta qualidade a partir de texto ou imagem.",
            isBuiltIn = false,
            externalUrl = "https://lumalabs.ai/dream-machine"
        ),
        KeylessEngineEntry(
            id = "vid_runway",
            area = KeylessArea.VIDEO,
            name = "Runway",
            roleLabel = "CRÉDITOS GRÁTIS NO SITE",
            description = "Suite profissional de vídeo com IA para testes gratuitos no navegador.",
            isBuiltIn = false,
            externalUrl = "https://runwayml.com"
        ),
        KeylessEngineEntry(
            id = "vid_hf",
            area = KeylessArea.VIDEO,
            name = "Hugging Face Video Spaces",
            roleLabel = "OPEN SOURCE GRÁTIS",
            description = "Modelos de vídeo abertos da comunidade (execução na cloud pública ou local).",
            isBuiltIn = false,
            externalUrl = "https://huggingface.co/spaces"
        ),

        // 9. VOZ (Keyless + Edge-TTS + ElevenLabs)
        KeylessEngineEntry(
            id = "voice_se",
            area = KeylessArea.VOZ,
            name = "StreamElements Neural (PT)",
            roleLabel = "ATIVO • SEM CHAVE",
            description = "Ricardo (PT-BR), Cristiano (PT-PT) e Vitória (PT-BR) com zero API key.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "voice_gtts",
            area = KeylessArea.VOZ,
            name = "Google Translate TTS (PT)",
            roleLabel = "RESERVA • SEM CHAVE",
            description = "Pronúncia natural em português e fallback instantâneo.",
            isBuiltIn = true
        ),
        KeylessEngineEntry(
            id = "voice_edge",
            area = KeylessArea.VOZ,
            name = "Edge-TTS (Servidor / URL)",
            roleLabel = "GRÁTIS SEM LIMITES",
            description = "Ótima qualidade neural. Ligue o URL do seu servidor compatível (/v1/audio/speech) abaixo.",
            isBuiltIn = true,
            externalUrl = "https://github.com/travisvn/openai-edge-tts"
        ),
        KeylessEngineEntry(
            id = "voice_eleven",
            area = KeylessArea.VOZ,
            name = "ElevenLabs (Opcional)",
            roleLabel = "COTA GRÁTIS MENSAL",
            description = "Qualidade premium. Cole sua chave abaixo para usar vozes tipo Jarvis.",
            isBuiltIn = true,
            externalUrl = "https://elevenlabs.io/app/settings/api-keys"
        ),
        KeylessEngineEntry(
            id = "voice_android",
            area = KeylessArea.VOZ,
            name = "Voz Local Android (Offline)",
            roleLabel = "OFFLINE • INSTANTÂNEA",
            description = "Seleciona automaticamente a melhor voz portuguesa instalada no telemóvel.",
            isBuiltIn = true
        )
    )

    fun byArea(area: KeylessArea): List<KeylessEngineEntry> =
        if (area == KeylessArea.TODAS) engines else engines.filter { it.area == area }
}
