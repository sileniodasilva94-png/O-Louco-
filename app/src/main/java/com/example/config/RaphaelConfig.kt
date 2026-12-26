package com.example.config

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.CurrentModelDefaults
import com.example.ai.sanitizeApiKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.raphaelDataStore: DataStore<Preferences> by preferencesDataStore(name = "raphael_config")

enum class AiProviderType(val displayName: String) {
    GEMINI_REST("Gemini"),
    OPENAI("OpenAI"),
    XAI_GROK("xAI Grok"),
    OPENROUTER("OpenRouter"),
    GROQ("Groq"),
    MISTRAL("Mistral AI"),
    HUGGINGFACE("Hugging Face"),
    POLLINATIONS("Pollinations AI (Sem chave)"),
    GEMINI("Google Gemini (Firebase App)"),
    THIRD_PARTY("Terceiro Provedor (Opcional)")
}

enum class KeylessVoiceEngine(val label: String, val subtitle: String) {
    STREAMELEMENTS_PT_BR("StreamElements • Ricardo (PT-BR)", "Voz masculina natural sem chave"),
    STREAMELEMENTS_PT_PT("StreamElements • Cristiano (PT-PT)", "Voz masculina europeia sem chave"),
    STREAMELEMENTS_VITORIA("StreamElements • Vitória (PT-BR)", "Voz feminina clara sem chave"),
    GOOGLE_TRANSLATE_TTS("Google Translate TTS (PT)", "Pronúncia nítida sem chave"),
    VOICERSS("VoiceRSS (Chave grátis • 350/dia)", "Registre grátis em voicerss.org"),
    EDGE_TTS_SERVER("Edge-TTS (Servidor Próprio)", "Voz neural grátis ilimitada via URL"),
    ELEVENLABS("ElevenLabs (Opcional • Chave)", "Qualidade premium (cota grátis mensal)"),
    ANDROID_LOCAL("Voz Local Android (Offline)", "Instantânea sem internet")
}

enum class HologramThemePalette(val label: String, val hex: String) {
    CYAN_CORE("Ciano Holográfico", "#00D9FF"),
    ABYSSAL_SAPPHIRE("Safira Abissal", "#38BDF8"),
    MYSTERY_VIOLET("Violeta dos Mistérios", "#8B5CF6"),
    EMERALD_MATRIX("Esmeralda Tática", "#10B981"),
    SAVANNA_GOLD("Ouro da Savana", "#F59E0B"),
    ATLAS_OCEAN("Atlântico & Ilhas", "#0EA5E9"),
    TERRA_RUBY("Terra & Vulcões", "#EF4444"),
    BIJAGOS_TEAL("Bijagós Tropical", "#14B8A6"),
    CHATGPT_DARK("Grafite Minimal (ChatGPT)", "#10A37F"),
    AMBER_JARVIS("Âmbar HUD (JARVIS)", "#F59E0B")
}

enum class VoiceCaptureMode(val label: String) {
    VOSK_OFFLINE("Voz Offline Própria (Vosk)"),
    INDEPENDENT_AUDIO("Núcleo Independente (Audio + Gemini)"),
    SYSTEM_OFFLINE_FALLBACK("Motor do Sistema se Offline")
}

data class RaphaelSettings(
    val userTitle: String = "Monarca das Sombras",
    val languageTag: String = "pt-PT",
    val activeProvider: AiProviderType = AiProviderType.POLLINATIONS,
    val chatModelPrimary: String = "openai",
    val codeModelPrimary: String = "qwen-coder",
    val researchModelPrimary: String = "openai",
    val imageModelPrimary: String = "flux",
    val keylessVoiceEngine: KeylessVoiceEngine = KeylessVoiceEngine.ANDROID_LOCAL,
    val geminiApiKey: String = "",
    val geminiModel: String = CurrentModelDefaults.GEMINI,
    val openAiApiKey: String = "",
    val openAiModel: String = CurrentModelDefaults.OPENAI,
    val xaiApiKey: String = "",
    val xaiModel: String = CurrentModelDefaults.XAI_GROK,
    val groqApiKey: String = "",
    val groqModel: String = CurrentModelDefaults.GROQ,
    val openRouterApiKey: String = "",
    val openRouterModel: String = CurrentModelDefaults.OPENROUTER,
    val mistralApiKey: String = "",
    val mistralModel: String = CurrentModelDefaults.MISTRAL,
    val huggingFaceApiKey: String = "",
    val huggingFaceModel: String = CurrentModelDefaults.HUGGINGFACE,
    val webSearchApiKey: String = "",
    val braveSearchApiKey: String = "",
    val tavilySearchApiKey: String = "",
    val sunoApiKey: String = "",
    val udioApiKey: String = "",
    val klingApiKey: String = "",
    val runwayApiKey: String = "",
    val pollinationsApiKey: String = "",
    val pollinationsTextModel: String = "openai",
    val pollinationsImageModel: String = "flux",
    val thirdPartyName: String = "Provedor Externo",
    val thirdPartyEndpoint: String = "",
    val thirdPartyApiKey: String = "",
    val thirdPartyModel: String = "",
    val ollamaBaseUrl: String = "",
    val ollamaModel: String = "llama3.2",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "pNInz6obpgDQGcFmaJgB",
    val voiceRssApiKey: String = "",
    val savedMediaTreeUri: String = "",
    val neuralTtsEnabled: Boolean = false,
    val ttsApiEndpoint: String = "",
    val ttsApiKey: String = "",
    val ttsVoiceId: String = "",
    val ttsModel: String = "tts-1",
    val continuousListening: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val voiceOutputEnabled: Boolean = true,
    // Natural crisp Portuguese tone + faster Jarvis-like cadence
    val voicePitch: Float = 0.95f,
    val voiceRate: Float = 1.28f,
    val hologramPalette: HologramThemePalette = HologramThemePalette.CYAN_CORE,
    val confirmSensitiveActions: Boolean = false,
    val autoSpeakResponses: Boolean = true,
    val roboticVoiceEnabled: Boolean = false,
    val voiceCaptureMode: VoiceCaptureMode = VoiceCaptureMode.VOSK_OFFLINE,
    val offlineAiMode: Boolean = false,
    val voskModelId: String = "pt",
    val hideInstallSetupBanner: Boolean = false,
    // Creator security & transferred copy control (SHA-256 hash stored, never plain code)
    val creatorCodeHash: String = "e024f99d9833acdc1c813685e1853b5792425800089b2ed267e8d56941bc999e",
    val instanceId: String = "",
    val remoteBlocklistUrl: String = "",
    val isCopyBlocked: Boolean = false,
    val creatorLockEnabled: Boolean = true,
    // v4.1: double-clap wake, important-message learning, Creator live rules & per-agent AI routing
    val doubleClapWakeEnabled: Boolean = false,
    val autoLearnImportantMessages: Boolean = true,
    val customSystemRules: String = "",
    val chatProvider: String = "AUTO",
    val researchProvider: String = "AUTO",
    val automationProvider: String = "AUTO",
    val mediaProvider: String = "AUTO",
    val analysisProvider: String = "AUTO",
    // Raphael Simões 4: visual accessibility, touchless hand gestures & ElevenLabs chosen voice name
    val darkModeEnabled: Boolean = true,
    val largeTextEnabled: Boolean = false,
    val liveCaptionsEnabled: Boolean = true,
    val handGestureEnabled: Boolean = false,
    val elevenLabsVoiceName: String = ""
)

class RaphaelConfig(private val context: Context) {

    private object Keys {
        val USER_TITLE = stringPreferencesKey("user_title")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider_v2")
        val CHAT_MODEL_PRIMARY = stringPreferencesKey("chat_model_primary")
        val CODE_MODEL_PRIMARY = stringPreferencesKey("code_model_primary")
        val RESEARCH_MODEL_PRIMARY = stringPreferencesKey("research_model_primary")
        val IMAGE_MODEL_PRIMARY = stringPreferencesKey("image_model_primary")
        val KEYLESS_VOICE_ENGINE = stringPreferencesKey("keyless_voice_engine_v2")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val OPENAI_MODEL = stringPreferencesKey("openai_model")
        val XAI_API_KEY = stringPreferencesKey("xai_api_key")
        val XAI_MODEL = stringPreferencesKey("xai_model")
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val OPENROUTER_MODEL = stringPreferencesKey("openrouter_model")
        val MISTRAL_API_KEY = stringPreferencesKey("mistral_api_key")
        val MISTRAL_MODEL = stringPreferencesKey("mistral_model")
        val HUGGINGFACE_API_KEY = stringPreferencesKey("huggingface_api_key")
        val HUGGINGFACE_MODEL = stringPreferencesKey("huggingface_model")
        val WEB_SEARCH_API_KEY = stringPreferencesKey("web_search_api_key")
        val BRAVE_SEARCH_API_KEY = stringPreferencesKey("brave_search_api_key")
        val TAVILY_SEARCH_API_KEY = stringPreferencesKey("tavily_search_api_key")
        val SUNO_API_KEY = stringPreferencesKey("suno_api_key")
        val UDIO_API_KEY = stringPreferencesKey("udio_api_key")
        val KLING_API_KEY = stringPreferencesKey("kling_api_key")
        val RUNWAY_API_KEY = stringPreferencesKey("runway_api_key")
        val POLLINATIONS_KEY = stringPreferencesKey("pollinations_api_key")
        val POLLINATIONS_TEXT_MODEL = stringPreferencesKey("pollinations_text_model")
        val POLLINATIONS_IMAGE_MODEL = stringPreferencesKey("pollinations_image_model")
        val THIRD_PARTY_NAME = stringPreferencesKey("third_party_name")
        val THIRD_PARTY_ENDPOINT = stringPreferencesKey("third_party_endpoint")
        val THIRD_PARTY_KEY = stringPreferencesKey("third_party_api_key")
        val THIRD_PARTY_MODEL = stringPreferencesKey("third_party_model")
        val OLLAMA_BASE_URL = stringPreferencesKey("ollama_base_url")
        val OLLAMA_MODEL = stringPreferencesKey("ollama_model")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val VOICERSS_API_KEY = stringPreferencesKey("voicerss_api_key")
        val SAVED_MEDIA_TREE_URI = stringPreferencesKey("saved_media_tree_uri")
        val NEURAL_TTS_ENABLED = booleanPreferencesKey("neural_tts_enabled")
        val TTS_API_ENDPOINT = stringPreferencesKey("tts_api_endpoint")
        val TTS_API_KEY = stringPreferencesKey("tts_api_key")
        val TTS_VOICE_ID = stringPreferencesKey("tts_voice_id")
        val TTS_MODEL = stringPreferencesKey("tts_model")
        val CONTINUOUS_LISTENING = booleanPreferencesKey("continuous_listening")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val VOICE_OUTPUT_ENABLED = booleanPreferencesKey("voice_output_enabled")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch_v2")
        val VOICE_RATE = floatPreferencesKey("voice_rate_v5")
        val HOLOGRAM_PALETTE = stringPreferencesKey("hologram_palette")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions_v2")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_responses")
        val ROBOTIC_VOICE = booleanPreferencesKey("robotic_voice_dsp_v2")
        val VOICE_CAPTURE_MODE = stringPreferencesKey("voice_capture_mode")
        val OFFLINE_AI_MODE = booleanPreferencesKey("offline_ai_mode")
        val VOSK_MODEL_ID = stringPreferencesKey("vosk_model_id")
        val HIDE_INSTALL_SETUP_BANNER = booleanPreferencesKey("hide_install_setup_banner")
        val CREATOR_CODE_HASH = stringPreferencesKey("creator_code_hash")
        val INSTANCE_ID = stringPreferencesKey("raphael_instance_id")
        val REMOTE_BLOCKLIST_URL = stringPreferencesKey("remote_blocklist_url")
        val IS_COPY_BLOCKED = booleanPreferencesKey("is_copy_blocked")
        val CREATOR_LOCK_ENABLED = booleanPreferencesKey("creator_lock_enabled")
        val DOUBLE_CLAP_WAKE = booleanPreferencesKey("double_clap_wake_enabled")
        val AUTO_LEARN_IMPORTANT_MSGS = booleanPreferencesKey("auto_learn_important_messages")
        val CUSTOM_SYSTEM_RULES = stringPreferencesKey("custom_system_rules")
        val CHAT_PROVIDER = stringPreferencesKey("role_chat_provider")
        val RESEARCH_PROVIDER = stringPreferencesKey("role_research_provider")
        val AUTOMATION_PROVIDER = stringPreferencesKey("role_automation_provider")
        val MEDIA_PROVIDER = stringPreferencesKey("role_media_provider")
        val ANALYSIS_PROVIDER = stringPreferencesKey("role_analysis_provider")
        val DARK_MODE_ENABLED = booleanPreferencesKey("dark_mode_enabled")
        val LARGE_TEXT_ENABLED = booleanPreferencesKey("large_text_enabled")
        val LIVE_CAPTIONS_ENABLED = booleanPreferencesKey("live_captions_enabled")
        val HAND_GESTURE_ENABLED = booleanPreferencesKey("hand_gesture_enabled")
        val ELEVENLABS_VOICE_NAME = stringPreferencesKey("elevenlabs_voice_name")
    }

    private fun parseSettings(prefs: Preferences): RaphaelSettings {
        val rawProvider = prefs[Keys.ACTIVE_PROVIDER] ?: AiProviderType.POLLINATIONS.name
        val resolvedProvider = runCatching { AiProviderType.valueOf(rawProvider) }
            .getOrDefault(AiProviderType.POLLINATIONS)
        val voiceEngineName = prefs[Keys.KEYLESS_VOICE_ENGINE] ?: KeylessVoiceEngine.ANDROID_LOCAL.name
        val paletteName = prefs[Keys.HOLOGRAM_PALETTE] ?: HologramThemePalette.CYAN_CORE.name
        val captureModeName = prefs[Keys.VOICE_CAPTURE_MODE] ?: VoiceCaptureMode.VOSK_OFFLINE.name
        return RaphaelSettings(
            userTitle = prefs[Keys.USER_TITLE] ?: "Monarca das Sombras",
            languageTag = prefs[Keys.LANGUAGE_TAG] ?: "pt-PT",
            activeProvider = resolvedProvider,
            chatModelPrimary = prefs[Keys.CHAT_MODEL_PRIMARY] ?: "openai",
            codeModelPrimary = prefs[Keys.CODE_MODEL_PRIMARY] ?: "qwen-coder",
            researchModelPrimary = prefs[Keys.RESEARCH_MODEL_PRIMARY] ?: "openai",
            imageModelPrimary = prefs[Keys.IMAGE_MODEL_PRIMARY] ?: "flux",
            keylessVoiceEngine = runCatching { KeylessVoiceEngine.valueOf(voiceEngineName) }
                .getOrDefault(KeylessVoiceEngine.ANDROID_LOCAL),
            geminiApiKey = sanitizeApiKey(prefs[Keys.GEMINI_API_KEY] ?: ""),
            geminiModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.GEMINI_REST, prefs[Keys.GEMINI_MODEL] ?: ""),
            openAiApiKey = sanitizeApiKey(prefs[Keys.OPENAI_API_KEY] ?: ""),
            openAiModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.OPENAI, prefs[Keys.OPENAI_MODEL] ?: ""),
            xaiApiKey = sanitizeApiKey(prefs[Keys.XAI_API_KEY] ?: ""),
            xaiModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.XAI_GROK, prefs[Keys.XAI_MODEL] ?: ""),
            groqApiKey = sanitizeApiKey(prefs[Keys.GROQ_API_KEY] ?: ""),
            groqModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.GROQ, prefs[Keys.GROQ_MODEL] ?: ""),
            openRouterApiKey = sanitizeApiKey(prefs[Keys.OPENROUTER_API_KEY] ?: ""),
            openRouterModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.OPENROUTER, prefs[Keys.OPENROUTER_MODEL] ?: ""),
            mistralApiKey = sanitizeApiKey(prefs[Keys.MISTRAL_API_KEY] ?: ""),
            mistralModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.MISTRAL, prefs[Keys.MISTRAL_MODEL] ?: ""),
            huggingFaceApiKey = sanitizeApiKey(prefs[Keys.HUGGINGFACE_API_KEY] ?: ""),
            huggingFaceModel = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.HUGGINGFACE, prefs[Keys.HUGGINGFACE_MODEL] ?: ""),
            webSearchApiKey = sanitizeApiKey(prefs[Keys.WEB_SEARCH_API_KEY] ?: ""),
            braveSearchApiKey = sanitizeApiKey(prefs[Keys.BRAVE_SEARCH_API_KEY] ?: ""),
            tavilySearchApiKey = sanitizeApiKey(prefs[Keys.TAVILY_SEARCH_API_KEY] ?: ""),
            sunoApiKey = sanitizeApiKey(prefs[Keys.SUNO_API_KEY] ?: ""),
            udioApiKey = sanitizeApiKey(prefs[Keys.UDIO_API_KEY] ?: ""),
            klingApiKey = sanitizeApiKey(prefs[Keys.KLING_API_KEY] ?: ""),
            runwayApiKey = sanitizeApiKey(prefs[Keys.RUNWAY_API_KEY] ?: ""),
            pollinationsApiKey = sanitizeApiKey(prefs[Keys.POLLINATIONS_KEY] ?: ""),
            pollinationsTextModel = prefs[Keys.POLLINATIONS_TEXT_MODEL] ?: "openai",
            pollinationsImageModel = prefs[Keys.POLLINATIONS_IMAGE_MODEL] ?: "flux",
            thirdPartyName = prefs[Keys.THIRD_PARTY_NAME] ?: "Provedor Externo",
            thirdPartyEndpoint = prefs[Keys.THIRD_PARTY_ENDPOINT] ?: "",
            thirdPartyApiKey = prefs[Keys.THIRD_PARTY_KEY] ?: "",
            thirdPartyModel = prefs[Keys.THIRD_PARTY_MODEL] ?: "",
            ollamaBaseUrl = prefs[Keys.OLLAMA_BASE_URL] ?: "",
            ollamaModel = prefs[Keys.OLLAMA_MODEL] ?: "llama3.2",
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_API_KEY] ?: "",
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID] ?: "pNInz6obpgDQGcFmaJgB",
            voiceRssApiKey = sanitizeApiKey(prefs[Keys.VOICERSS_API_KEY] ?: ""),
            savedMediaTreeUri = prefs[Keys.SAVED_MEDIA_TREE_URI] ?: "",
            neuralTtsEnabled = prefs[Keys.NEURAL_TTS_ENABLED] ?: false,
            ttsApiEndpoint = prefs[Keys.TTS_API_ENDPOINT] ?: "",
            ttsApiKey = prefs[Keys.TTS_API_KEY] ?: "",
            ttsVoiceId = prefs[Keys.TTS_VOICE_ID] ?: "",
            ttsModel = prefs[Keys.TTS_MODEL] ?: "tts-1",
            continuousListening = prefs[Keys.CONTINUOUS_LISTENING] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            voiceOutputEnabled = prefs[Keys.VOICE_OUTPUT_ENABLED] ?: true,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 0.95f,
            voiceRate = prefs[Keys.VOICE_RATE] ?: 1.28f,
            hologramPalette = runCatching { HologramThemePalette.valueOf(paletteName) }
                .getOrDefault(HologramThemePalette.CYAN_CORE),
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: false,
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: true,
            roboticVoiceEnabled = prefs[Keys.ROBOTIC_VOICE] ?: false,
            voiceCaptureMode = runCatching { VoiceCaptureMode.valueOf(captureModeName) }
                .getOrDefault(VoiceCaptureMode.VOSK_OFFLINE),
            offlineAiMode = prefs[Keys.OFFLINE_AI_MODE] ?: false,
            voskModelId = prefs[Keys.VOSK_MODEL_ID] ?: "pt",
            hideInstallSetupBanner = prefs[Keys.HIDE_INSTALL_SETUP_BANNER] ?: false,
            creatorCodeHash = prefs[Keys.CREATOR_CODE_HASH]
                ?: "e024f99d9833acdc1c813685e1853b5792425800089b2ed267e8d56941bc999e",
            instanceId = prefs[Keys.INSTANCE_ID] ?: "",
            remoteBlocklistUrl = prefs[Keys.REMOTE_BLOCKLIST_URL] ?: "",
            isCopyBlocked = prefs[Keys.IS_COPY_BLOCKED] ?: false,
            creatorLockEnabled = prefs[Keys.CREATOR_LOCK_ENABLED] ?: true,
            doubleClapWakeEnabled = prefs[Keys.DOUBLE_CLAP_WAKE] ?: false,
            autoLearnImportantMessages = prefs[Keys.AUTO_LEARN_IMPORTANT_MSGS] ?: true,
            customSystemRules = prefs[Keys.CUSTOM_SYSTEM_RULES] ?: "",
            chatProvider = prefs[Keys.CHAT_PROVIDER] ?: "AUTO",
            researchProvider = prefs[Keys.RESEARCH_PROVIDER] ?: "AUTO",
            automationProvider = prefs[Keys.AUTOMATION_PROVIDER] ?: "AUTO",
            mediaProvider = prefs[Keys.MEDIA_PROVIDER] ?: "AUTO",
            analysisProvider = prefs[Keys.ANALYSIS_PROVIDER] ?: "AUTO",
            darkModeEnabled = prefs[Keys.DARK_MODE_ENABLED] ?: true,
            largeTextEnabled = prefs[Keys.LARGE_TEXT_ENABLED] ?: false,
            liveCaptionsEnabled = prefs[Keys.LIVE_CAPTIONS_ENABLED] ?: true,
            handGestureEnabled = prefs[Keys.HAND_GESTURE_ENABLED] ?: false,
            elevenLabsVoiceName = prefs[Keys.ELEVENLABS_VOICE_NAME] ?: ""
        )
    }

    val settingsFlow: Flow<RaphaelSettings> = context.raphaelDataStore.data.map(::parseSettings)

    suspend fun currentSettings(): RaphaelSettings = settingsFlow.first()

    suspend fun updateSettings(transform: (RaphaelSettings) -> RaphaelSettings) {
        context.raphaelDataStore.edit { prefs ->
            val current = parseSettings(prefs)
            val updated = transform(current)
            prefs[Keys.USER_TITLE] = updated.userTitle
            prefs[Keys.LANGUAGE_TAG] = updated.languageTag
            prefs[Keys.ACTIVE_PROVIDER] = updated.activeProvider.name
            prefs[Keys.CHAT_MODEL_PRIMARY] = updated.chatModelPrimary.trim().ifBlank { "openai" }
            prefs[Keys.CODE_MODEL_PRIMARY] = updated.codeModelPrimary.trim().ifBlank { "qwen-coder" }
            prefs[Keys.RESEARCH_MODEL_PRIMARY] = updated.researchModelPrimary.trim().ifBlank { "openai" }
            prefs[Keys.IMAGE_MODEL_PRIMARY] = updated.imageModelPrimary.trim().ifBlank { "flux" }
            prefs[Keys.KEYLESS_VOICE_ENGINE] = updated.keylessVoiceEngine.name
            prefs[Keys.GEMINI_API_KEY] = sanitizeApiKey(updated.geminiApiKey)
            prefs[Keys.GEMINI_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.GEMINI_REST, updated.geminiModel)
            prefs[Keys.OPENAI_API_KEY] = sanitizeApiKey(updated.openAiApiKey)
            prefs[Keys.OPENAI_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.OPENAI, updated.openAiModel)
            prefs[Keys.XAI_API_KEY] = sanitizeApiKey(updated.xaiApiKey)
            prefs[Keys.XAI_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.XAI_GROK, updated.xaiModel)
            prefs[Keys.GROQ_API_KEY] = sanitizeApiKey(updated.groqApiKey)
            prefs[Keys.GROQ_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.GROQ, updated.groqModel)
            prefs[Keys.OPENROUTER_API_KEY] = sanitizeApiKey(updated.openRouterApiKey)
            prefs[Keys.OPENROUTER_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.OPENROUTER, updated.openRouterModel)
            prefs[Keys.MISTRAL_API_KEY] = sanitizeApiKey(updated.mistralApiKey)
            prefs[Keys.MISTRAL_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.MISTRAL, updated.mistralModel)
            prefs[Keys.HUGGINGFACE_API_KEY] = sanitizeApiKey(updated.huggingFaceApiKey)
            prefs[Keys.HUGGINGFACE_MODEL] = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.HUGGINGFACE, updated.huggingFaceModel)
            prefs[Keys.WEB_SEARCH_API_KEY] = sanitizeApiKey(updated.webSearchApiKey)
            prefs[Keys.BRAVE_SEARCH_API_KEY] = sanitizeApiKey(updated.braveSearchApiKey)
            prefs[Keys.TAVILY_SEARCH_API_KEY] = sanitizeApiKey(updated.tavilySearchApiKey)
            prefs[Keys.SUNO_API_KEY] = sanitizeApiKey(updated.sunoApiKey)
            prefs[Keys.UDIO_API_KEY] = sanitizeApiKey(updated.udioApiKey)
            prefs[Keys.KLING_API_KEY] = sanitizeApiKey(updated.klingApiKey)
            prefs[Keys.RUNWAY_API_KEY] = sanitizeApiKey(updated.runwayApiKey)
            prefs[Keys.POLLINATIONS_KEY] = sanitizeApiKey(updated.pollinationsApiKey)
            prefs[Keys.POLLINATIONS_TEXT_MODEL] = updated.pollinationsTextModel.trim().ifBlank { "openai" }
            prefs[Keys.POLLINATIONS_IMAGE_MODEL] = updated.pollinationsImageModel.trim().ifBlank { "flux" }
            prefs[Keys.THIRD_PARTY_NAME] = updated.thirdPartyName.trim()
            prefs[Keys.THIRD_PARTY_ENDPOINT] = updated.thirdPartyEndpoint.trim()
            prefs[Keys.THIRD_PARTY_KEY] = sanitizeApiKey(updated.thirdPartyApiKey)
            prefs[Keys.THIRD_PARTY_MODEL] = updated.thirdPartyModel.trim()
            prefs[Keys.OLLAMA_BASE_URL] = updated.ollamaBaseUrl.trim()
            prefs[Keys.OLLAMA_MODEL] = updated.ollamaModel.trim().ifBlank { "llama3.2" }
            prefs[Keys.ELEVENLABS_API_KEY] = sanitizeApiKey(updated.elevenLabsApiKey)
            prefs[Keys.ELEVENLABS_VOICE_ID] = updated.elevenLabsVoiceId.trim().ifBlank { "pNInz6obpgDQGcFmaJgB" }
            prefs[Keys.VOICERSS_API_KEY] = sanitizeApiKey(updated.voiceRssApiKey)
            prefs[Keys.SAVED_MEDIA_TREE_URI] = updated.savedMediaTreeUri.trim()
            prefs[Keys.NEURAL_TTS_ENABLED] = updated.neuralTtsEnabled
            prefs[Keys.TTS_API_ENDPOINT] = updated.ttsApiEndpoint.trim()
            prefs[Keys.TTS_API_KEY] = updated.ttsApiKey.trim()
            prefs[Keys.TTS_VOICE_ID] = updated.ttsVoiceId.trim()
            prefs[Keys.TTS_MODEL] = updated.ttsModel.trim().ifBlank { "tts-1" }
            prefs[Keys.CONTINUOUS_LISTENING] = updated.continuousListening
            prefs[Keys.WAKE_WORD_ENABLED] = updated.wakeWordEnabled
            prefs[Keys.VOICE_OUTPUT_ENABLED] = updated.voiceOutputEnabled
            prefs[Keys.VOICE_PITCH] = updated.voicePitch.coerceIn(0.6f, 1.3f)
            prefs[Keys.VOICE_RATE] = updated.voiceRate.coerceIn(0.7f, 1.85f)
            prefs[Keys.HOLOGRAM_PALETTE] = updated.hologramPalette.name
            prefs[Keys.CONFIRM_SENSITIVE] = updated.confirmSensitiveActions
            prefs[Keys.AUTO_SPEAK] = updated.autoSpeakResponses
            prefs[Keys.ROBOTIC_VOICE] = updated.roboticVoiceEnabled
            prefs[Keys.VOICE_CAPTURE_MODE] = updated.voiceCaptureMode.name
            prefs[Keys.OFFLINE_AI_MODE] = updated.offlineAiMode
            prefs[Keys.VOSK_MODEL_ID] = updated.voskModelId.ifBlank { "pt" }
            prefs[Keys.HIDE_INSTALL_SETUP_BANNER] = updated.hideInstallSetupBanner
            prefs[Keys.CREATOR_CODE_HASH] = updated.creatorCodeHash.ifBlank {
                "e024f99d9833acdc1c813685e1853b5792425800089b2ed267e8d56941bc999e"
            }
            prefs[Keys.INSTANCE_ID] = updated.instanceId.trim()
            prefs[Keys.REMOTE_BLOCKLIST_URL] = updated.remoteBlocklistUrl.trim()
            prefs[Keys.IS_COPY_BLOCKED] = updated.isCopyBlocked
            prefs[Keys.CREATOR_LOCK_ENABLED] = updated.creatorLockEnabled
            prefs[Keys.DOUBLE_CLAP_WAKE] = updated.doubleClapWakeEnabled
            prefs[Keys.AUTO_LEARN_IMPORTANT_MSGS] = updated.autoLearnImportantMessages
            prefs[Keys.CUSTOM_SYSTEM_RULES] = updated.customSystemRules.take(2500)
            prefs[Keys.CHAT_PROVIDER] = updated.chatProvider.ifBlank { "AUTO" }
            prefs[Keys.RESEARCH_PROVIDER] = updated.researchProvider.ifBlank { "AUTO" }
            prefs[Keys.AUTOMATION_PROVIDER] = updated.automationProvider.ifBlank { "AUTO" }
            prefs[Keys.MEDIA_PROVIDER] = updated.mediaProvider.ifBlank { "AUTO" }
            prefs[Keys.ANALYSIS_PROVIDER] = updated.analysisProvider.ifBlank { "AUTO" }
            prefs[Keys.DARK_MODE_ENABLED] = updated.darkModeEnabled
            prefs[Keys.LARGE_TEXT_ENABLED] = updated.largeTextEnabled
            prefs[Keys.LIVE_CAPTIONS_ENABLED] = updated.liveCaptionsEnabled
            prefs[Keys.HAND_GESTURE_ENABLED] = updated.handGestureEnabled
            prefs[Keys.ELEVENLABS_VOICE_NAME] = updated.elevenLabsVoiceName.trim()
        }
    }
}
