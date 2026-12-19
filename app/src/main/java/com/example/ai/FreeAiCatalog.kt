package com.example.ai

import com.example.config.AiProviderType

enum class AiAreaCategory(val label: String) {
    TODAS("Todas"),
    CONVERSA("Conversa"),
    CODIGO("Código"),
    IMAGEM("Imagens"),
    VOZ_JARVIS("Voz JARVIS"),
    VIDEO("Vídeo")
}

data class FreeAiCatalogEntry(
    val id: String,
    val name: String,
    val categories: Set<AiAreaCategory>,
    val specialtyBadge: String,
    val freeTierNote: String,
    val signupUrl: String,
    val description: String,
    val recommendedModel: String = "",
    val providerType: AiProviderType? = null,
    val requiresApiKey: Boolean = true,
    val keyHint: String = "Cole a chave API aqui"
)

data class FreeVoiceToolEntry(
    val id: String,
    val name: String,
    val subtitle: String,
    val freeTierNote: String,
    val url: String,
    val jarvisTip: String,
    val sampleEndpoint: String? = null
)

data class FreeVideoToolEntry(
    val id: String,
    val name: String,
    val freeTierNote: String,
    val url: String,
    val description: String
)

object FreeAiCatalog {

    val providers: List<FreeAiCatalogEntry> = listOf(
        FreeAiCatalogEntry(
            id = "gemini_rest",
            name = "Google Gemini (AI Studio)",
            categories = setOf(AiAreaCategory.CONVERSA, AiAreaCategory.CODIGO, AiAreaCategory.IMAGEM),
            specialtyBadge = "CONVERSA • VISÃO • CÓDIGO • ESCRITA",
            freeTierNote = "Plano grátis com limite diário generoso (sem cartão)",
            signupUrl = "https://aistudio.google.com/apikey",
            description = "Funciona direto no APK sem precisar do Firebase. Excelente em português, visão de fotos, código, tradução e documentos.",
            recommendedModel = "gemini-2.5-flash",
            providerType = AiProviderType.GEMINI_REST,
            requiresApiKey = true,
            keyHint = "AIzaSy..."
        ),
        FreeAiCatalogEntry(
            id = "groq",
            name = "Groq (Llama 3.3 / Qwen)",
            categories = setOf(AiAreaCategory.CONVERSA, AiAreaCategory.CODIGO),
            specialtyBadge = "ULTRA-RÁPIDO • CHAT • CÓDIGO",
            freeTierNote = "Plano grátis por limite/minuto (sem cartão)",
            signupUrl = "https://console.groq.com/keys",
            description = "O motor de resposta mais rápido para conversas em tempo real e programação em telemóveis 32-bit.",
            recommendedModel = "llama-3.3-70b-versatile",
            providerType = AiProviderType.GROQ,
            requiresApiKey = true,
            keyHint = "gsk_..."
        ),
        FreeAiCatalogEntry(
            id = "openrouter",
            name = "OpenRouter (Modelos :free)",
            categories = setOf(AiAreaCategory.CONVERSA, AiAreaCategory.CODIGO),
            specialtyBadge = "VÁRIOS MODELOS GRÁTIS NUMA SÓ CHAVE",
            freeTierNote = "Modelos :free com quota diária grátis",
            signupUrl = "https://openrouter.ai/keys",
            description = "Permite usar Llama 3.3, DeepSeek e Qwen Coder gratuitos (basta usar nomes terminados em :free).",
            recommendedModel = "meta-llama/llama-3.3-70b-instruct:free",
            providerType = AiProviderType.OPENROUTER,
            requiresApiKey = true,
            keyHint = "sk-or-v1-..."
        ),
        FreeAiCatalogEntry(
            id = "mistral",
            name = "Mistral AI",
            categories = setOf(AiAreaCategory.CONVERSA, AiAreaCategory.CODIGO),
            specialtyBadge = "RACIOCÍNIO • MULTILÍNGUE • CÓDIGO",
            freeTierNote = "Experiment tier grátis (conta gratuita)",
            signupUrl = "https://console.mistral.ai/api-keys/",
            description = "Ótima alternativa europeia para português, resumos, escrita executiva e programação.",
            recommendedModel = "mistral-small-latest",
            providerType = AiProviderType.MISTRAL,
            requiresApiKey = true,
            keyHint = "Chave Mistral..."
        ),
        FreeAiCatalogEntry(
            id = "huggingface",
            name = "Hugging Face Inference",
            categories = setOf(AiAreaCategory.CONVERSA, AiAreaCategory.CODIGO, AiAreaCategory.IMAGEM),
            specialtyBadge = "CHAT • IMAGEM FLUX • OPEN SOURCE",
            freeTierNote = "Créditos mensais grátis (token de leitura)",
            signupUrl = "https://huggingface.co/settings/tokens",
            description = "Liga o Raphael a modelos abertos (Qwen 2.5 para texto e FLUX.1-schnell para imagens reais).",
            recommendedModel = "Qwen/Qwen2.5-72B-Instruct",
            providerType = AiProviderType.HUGGINGFACE,
            requiresApiKey = true,
            keyHint = "hf_..."
        ),
        FreeAiCatalogEntry(
            id = "pollinations",
            name = "Pollinations AI",
            categories = setOf(AiAreaCategory.CONVERSA, AiAreaCategory.IMAGEM),
            specialtyBadge = "SEM CHAVE • TEXTO • IMAGEM FLUX",
            freeTierNote = "Grátis sem chave (pode limitar em picos)",
            signupUrl = "https://pollinations.ai",
            description = "Funciona como reserva automática para texto, imagens de pesquisa e geração artística quando nenhuma outra chave está configurada.",
            recommendedModel = "openai",
            providerType = AiProviderType.POLLINATIONS,
            requiresApiKey = false,
            keyHint = "Opcional (deixe vazio)"
        )
    )

    val voiceAlternatives: List<FreeVoiceToolEntry> = listOf(
        FreeVoiceToolEntry(
            id = "fish_audio",
            name = "Fish Audio (Alternativa #1 ao ElevenLabs)",
            subtitle = "Vozes estilo Jarvis PT-BR da comunidade",
            freeTierNote = "Grátis para testar / créditos iniciais",
            url = "https://fish.audio",
            jarvisTip = "Pesquise por \"Jarvis (UCM) - Português Brasileiro\" no Fish Audio para ouvir a voz estilo Homem de Ferro."
        ),
        FreeVoiceToolEntry(
            id = "kokoro",
            name = "Kokoro TTS (82M Open Source)",
            subtitle = "100% gratuito e código aberto (Apache 2.0)",
            freeTierNote = "Grátis e ilimitado (código aberto)",
            url = "https://huggingface.co/hexgrad/Kokoro-82M",
            jarvisTip = "Pode correr na web ou servidor próprio compatível com OpenAI /v1/audio/speech e ligar ao Raphael abaixo."
        ),
        FreeVoiceToolEntry(
            id = "cartesia",
            name = "Cartesia Sonic",
            subtitle = "Voz neural de resposta ultra-rápida",
            freeTierNote = "Plano inicial grátis (requer chave)",
            url = "https://play.cartesia.ai/keys",
            jarvisTip = "Focada em assistentes de voz em tempo real com atraso muito baixo."
        ),
        FreeVoiceToolEntry(
            id = "ttsmaker",
            name = "TTSMaker (Voz Neural Web)",
            subtitle = "Português neural tipo Antonio / locutor",
            freeTierNote = "Grátis no navegador (limites semanais)",
            url = "https://ttsmaker.com",
            jarvisTip = "Ótima alternativa web gratuita ao ElevenLabs para gerar áudios longos em português sem pagar."
        )
    )

    val videoTools: List<FreeVideoToolEntry> = listOf(
        FreeVideoToolEntry(
            id = "hailuo",
            name = "Hailuo AI (MiniMax)",
            freeTierNote = "Créditos grátis de uso no site",
            url = "https://hailuoai.video",
            description = "Use o roteiro e a imagem gerados pelo Raphael e transforme em vídeo realista."
        ),
        FreeVideoToolEntry(
            id = "kling",
            name = "Kling AI",
            freeTierNote = "Créditos diários/mensais grátis",
            url = "https://klingai.com",
            description = "Excelente para animar storyboards e cenas cinematográficas a partir de texto ou foto."
        ),
        FreeVideoToolEntry(
            id = "pika",
            name = "Pika Art",
            freeTierNote = "Plano grátis limitado no site",
            url = "https://pika.art",
            description = "Cria clipes curtos e efeitos criativos com o prompt de cena preparado pelo Raphael."
        ),
        FreeVideoToolEntry(
            id = "luma",
            name = "Luma Dream Machine",
            freeTierNote = "Gerações grátis mensais no site",
            url = "https://lumalabs.ai/dream-machine",
            description = "Animação de alta fluidez para vídeos curtos usando a arte de capa do Raphael."
        )
    )
}
