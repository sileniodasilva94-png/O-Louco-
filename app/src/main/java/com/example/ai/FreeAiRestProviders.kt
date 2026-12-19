package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.example.config.AiProviderType
import com.example.config.RaphaelSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

/**
 * Pure KEYLESS helper engines so every area has 2+ real working fallbacks
 * without requiring ANY API keys from the user:
 *  - Pollinations multi-model text (openai, mistral, llama, deepseek, qwen-coder)
 *  - Pollinations multi-model image (flux, turbo)
 *  - AI Horde anonymous crowd-GPU image generation (key = "0000000000")
 *  - MyMemory free keyless translation API
 */
object KeylessAiEngines {

    suspend fun generatePollinationsText(
        client: OkHttpClient,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>
    ): AiTextResult = withContext(Dispatchers.IO) {
        val label = "Pollinations ($model)"
        try {
            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(6).forEach { (role, content) ->
                    if (content.isNotBlank()) {
                        put(JSONObject().apply {
                            put("role", if (role == "USER") "user" else "assistant")
                            put("content", content)
                        })
                    }
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                })
            }

            val bodyJson = JSONObject().apply {
                put("model", model)
                put("messages", messages)
                put("temperature", 0.7)
            }.toString()

            for (endpoint in listOf(
                "https://gen.pollinations.ai/v1/chat/completions",
                "https://text.pollinations.ai/openai"
            )) {
                val postReq = Request.Builder()
                    .url(endpoint)
                    .addHeader("Accept", "application/json")
                    .addHeader("User-Agent", "RaphaelAI/2.0")
                    .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(postReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && raw.isNotBlank()) {
                        val extracted = parseOpenAiMessage(raw)
                        if (extracted.isNotBlank()) {
                            return@withContext AiTextResult(true, extracted, label)
                        }
                    }
                }
            }

            // GET fallback with explicit model
            val encPrompt = URLEncoder.encode(userPrompt.take(1200), "UTF-8")
            val encSystem = URLEncoder.encode(systemPrompt.take(400), "UTF-8")
            val encModel = URLEncoder.encode(model, "UTF-8")
            val getReq = Request.Builder()
                .url("https://text.pollinations.ai/$encPrompt?model=$encModel&system=$encSystem")
                .addHeader("User-Agent", "RaphaelAI/1.0")
                .get()
                .build()

            client.newCall(getReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty().trim()
                if (resp.isSuccessful && raw.isNotBlank()) {
                    AiTextResult(true, raw, label)
                } else {
                    AiTextResult(false, "", label, errorMessage = "HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            AiTextResult(false, "", label, errorMessage = e.localizedMessage ?: "Sem ligação")
        }
    }

    suspend fun generatePollinationsImage(
        client: OkHttpClient,
        prompt: String,
        model: String
    ): AiImageResult = withContext(Dispatchers.IO) {
        val label = "Pollinations ($model)"
        try {
            val encoded = URLEncoder.encode(prompt.trim().take(400), "UTF-8")
            val encModel = URLEncoder.encode(model, "UTF-8")
            val seed = (System.currentTimeMillis() % 999_999L)
            val urls = listOf(
                "https://gen.pollinations.ai/image/$encoded?model=$encModel&width=768&height=768&nologo=true&seed=$seed",
                "https://image.pollinations.ai/prompt/$encoded?model=$encModel&width=768&height=768&nologo=true&seed=$seed"
            )
            var lastCode = 0
            for (url in urls) {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "RaphaelAI/2.0")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    lastCode = resp.code
                    val ct = resp.header("Content-Type").orEmpty()
                    if (resp.isSuccessful && ct.startsWith("image/")) {
                        return@withContext AiImageResult(
                            success = true,
                            imageUrl = url,
                            statusLabel = "Imagem real gerada sem chave via $label",
                            providerName = label
                        )
                    }
                }
            }
            AiImageResult(false, null, "HTTP $lastCode", label, errorMessage = "HTTP $lastCode")
        } catch (e: Exception) {
            AiImageResult(false, null, "Erro de rede", label, errorMessage = e.localizedMessage)
        }
    }

    /**
     * AI Horde anonymous distributed image generation (public guest key 0000000000, zero signup!).
     */
    suspend fun generateAiHordeImage(
        context: Context,
        client: OkHttpClient,
        prompt: String
    ): AiImageResult = withContext(Dispatchers.IO) {
        val label = "AI Horde (SDXL Anónimo)"
        try {
            val payload = JSONObject().apply {
                put("prompt", "${prompt.trim().take(300)} ### blurry, low quality")
                put("nsfw", false)
                put("params", JSONObject().apply {
                    put("steps", 20)
                    put("width", 512)
                    put("height", 512)
                    put("cfg_scale", 7.0)
                    put("sampler_name", "k_euler")
                })
            }.toString()

            val submitReq = Request.Builder()
                .url("https://aihorde.net/api/v2/generate/async")
                .addHeader("apikey", "0000000000")
                .addHeader("Client-Agent", "RaphaelAI:1.0:raphael")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val jobId = client.newCall(submitReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext AiImageResult(false, null, "HTTP ${resp.code}", label)
                JSONObject(resp.body?.string().orEmpty()).optString("id").trim()
            }
            if (jobId.isBlank()) {
                return@withContext AiImageResult(false, null, "Fila indisponível", label)
            }

            // Poll up to ~28 seconds cleanly
            for (attempt in 0..9) {
                delay(2800L)
                val statusReq = Request.Builder()
                    .url("https://aihorde.net/api/v2/generate/status/$jobId")
                    .addHeader("Client-Agent", "RaphaelAI:1.0:raphael")
                    .get()
                    .build()
                val doneImgUrl = client.newCall(statusReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val done = json.optBoolean("done", false)
                    if (!done) return@use null
                    val gens = json.optJSONArray("generations")
                    if (gens != null && gens.length() > 0) {
                        gens.getJSONObject(0).optString("img").trim()
                    } else null
                }
                if (!doneImgUrl.isNullOrBlank()) {
                    val savedUri = if (doneImgUrl.startsWith("http")) {
                        doneImgUrl
                    } else {
                        // AI Horde sometimes returns base64 webp
                        runCatching {
                            val bytes = Base64.decode(doneImgUrl, Base64.DEFAULT)
                            val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
                            val f = File(dir, "raphael_horde_${System.currentTimeMillis()}.webp")
                            FileOutputStream(f).use { it.write(bytes) }
                            Uri.fromFile(f).toString()
                        }.getOrNull()
                    }
                    if (!savedUri.isNullOrBlank()) {
                        return@withContext AiImageResult(
                            success = true,
                            imageUrl = savedUri,
                            statusLabel = "Imagem real gerada sem chave via $label",
                            providerName = label
                        )
                    }
                    break
                }
            }
            AiImageResult(false, null, "AI Horde demorou demasiado na fila", label)
        } catch (e: Exception) {
            AiImageResult(false, null, "Erro AI Horde", label, errorMessage = e.localizedMessage)
        }
    }

    /**
     * Free keyless translation via MyMemory public REST API.
     */
    suspend fun tryMyMemoryTranslation(
        client: OkHttpClient,
        userInput: String
    ): AiTextResult? = withContext(Dispatchers.IO) {
        val lower = userInput.lowercase()
        val targetLang = when {
            lower.contains("ingles") || lower.contains("inglês") || lower.contains("english") -> "en"
            lower.contains("espanhol") || lower.contains("spanish") -> "es"
            lower.contains("frances") || lower.contains("francês") || lower.contains("french") -> "fr"
            lower.contains("alemao") || lower.contains("alemão") -> "de"
            lower.contains("italiano") -> "it"
            lower.contains("japones") || lower.contains("japonês") -> "ja"
            lower.contains("portugues") || lower.contains("português") -> "pt"
            else -> return@withContext null
        }

        val cleaned = userInput
            .replace(Regex("(?i)(traduz|traduza|traduzir)(\\s+(isto|isso|para|em))?\\s*(ingles|inglês|espanhol|frances|francês|alemao|alemão|italiano|japones|japonês|portugues|português)?[:\\s]*"), "")
            .trim()
        if (cleaned.length < 2 || cleaned.length > 420) return@withContext null

        val sourceLang = if (targetLang == "pt") "en" else "pt"
        runCatching {
            val enc = URLEncoder.encode(cleaned, "UTF-8")
            val req = Request.Builder()
                .url("https://api.mymemory.translated.net/get?q=$enc&langpair=$sourceLang|$targetLang")
                .addHeader("User-Agent", "RaphaelAI/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val translated = json.optJSONObject("responseData")?.optString("translatedText")?.trim().orEmpty()
                if (translated.isNotBlank() && !translated.equals(cleaned, ignoreCase = true)) {
                    AiTextResult(true, "Tradução ($targetLang):\n$translated", "MyMemory (Sem chave)")
                } else null
            }
        }.getOrNull()
    }

    suspend fun generateHuggingFaceImage(
        context: Context,
        client: OkHttpClient,
        apiKey: String,
        prompt: String
    ): AiImageResult = withContext(Dispatchers.IO) {
        val label = "Hugging Face (FLUX.1-schnell)"
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isEmpty()) return@withContext AiImageResult(false, null, "Sem token HF", label)
        try {
            val payload = JSONObject().put("inputs", prompt.trim().take(350)).toString()
            val req = Request.Builder()
                .url("https://router.huggingface.co/hf-inference/models/black-forest-labs/FLUX.1-schnell")
                .addHeader("Authorization", "Bearer $cleanKey")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty()
                val bytes = resp.body?.bytes()
                if (resp.isSuccessful && bytes != null && bytes.isNotEmpty() && ct.startsWith("image/")) {
                    val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
                    val ext = if (ct.contains("png")) "png" else "jpg"
                    val out = File(dir, "raphael_hf_${System.currentTimeMillis()}.$ext")
                    FileOutputStream(out).use { it.write(bytes) }
                    AiImageResult(true, Uri.fromFile(out).toString(), "Imagem real gerada via $label", label)
                } else {
                    AiImageResult(false, null, "HTTP ${resp.code}", label)
                }
            }
        } catch (e: Exception) {
            AiImageResult(false, null, "Erro HF", label, errorMessage = e.localizedMessage)
        }
    }

    suspend fun generateOllamaText(
        client: OkHttpClient,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>
    ): AiTextResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val label = "Ollama ($model)"
        if (!cleanBase.startsWith("https://")) {
            return@withContext AiTextResult(false, "", label, errorMessage = "Use túnel HTTPS (ex: Tailscale/Cloudflare) para ligar ao Ollama.")
        }
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/v1/chat/completions"
        try {
            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                history.takeLast(6).forEach { (role, c) ->
                    if (c.isNotBlank()) put(JSONObject().put("role", if (role == "USER") "user" else "assistant").put("content", c))
                }
                put(JSONObject().put("role", "user").put("content", userPrompt))
            }
            val body = JSONObject().put("model", model.ifBlank { "llama3.2" }).put("messages", messages).toString()
            val req = Request.Builder().url(endpoint).post(body.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            client.newCall(req).execute().use { resp ->
                val text = if (resp.isSuccessful) parseOpenAiMessage(resp.body?.string().orEmpty()) else ""
                if (text.isNotBlank()) AiTextResult(true, text, label)
                else AiTextResult(false, "", label, errorMessage = "HTTP ${resp.code}")
            }
        } catch (e: Exception) {
            AiTextResult(false, "", label, errorMessage = e.localizedMessage)
        }
    }

    /**
     * Whole-web search using optional user-provided key (supports Tavily "tvly-..." or Brave Search API).
     */
    suspend fun searchWebWithKey(
        client: OkHttpClient,
        query: String,
        apiKey: String
    ): List<ResearchSource> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isEmpty()) return@withContext emptyList()
        val results = mutableListOf<ResearchSource>()
        if (cleanKey.startsWith("tvly-", ignoreCase = true)) {
            runCatching {
                val payload = JSONObject().apply {
                    put("api_key", cleanKey)
                    put("query", query)
                    put("search_depth", "basic")
                    put("include_images", true)
                    put("max_results", 5)
                }.toString()
                val req = Request.Builder()
                    .url("https://api.tavily.com/search")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val imgs = json.optJSONArray("images")
                        val arr = json.optJSONArray("results") ?: return@use
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val title = obj.optString("title").trim()
                            val url = obj.optString("url").trim()
                            val snippet = obj.optString("content").trim().take(280)
                            val imgUrl = if (imgs != null && i < imgs.length()) imgs.optString(i).takeIf { it.startsWith("http") } else null
                            if (title.isNotBlank() && url.startsWith("http")) {
                                results.add(ResearchSource(title, snippet, url, imgUrl))
                            }
                        }
                    }
                }
            }
        } else {
            // Brave Search API fallback
            runCatching {
                val enc = URLEncoder.encode(query, "UTF-8")
                val req = Request.Builder()
                    .url("https://api.search.brave.com/res/v1/web/search?q=$enc&count=5")
                    .addHeader("Accept", "application/json")
                    .addHeader("X-Subscription-Token", cleanKey)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val arr = json.optJSONObject("web")?.optJSONArray("results") ?: return@use
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val title = obj.optString("title").trim()
                            val url = obj.optString("url").trim()
                            val snippet = obj.optString("description").trim().take(280)
                            val thumb = obj.optJSONObject("thumbnail")?.optString("src")?.takeIf { it.startsWith("http") }
                            if (title.isNotBlank() && url.startsWith("http")) {
                                results.add(ResearchSource(title, snippet, url, thumb))
                            }
                        }
                    }
                }
            }
        }
        results
    }
}

/**
 * Single source of truth for active current default models (no retired legacy IDs).
 * Old model slugs persisted in DataStore are automatically replaced by live discovery.
 */
object CurrentModelDefaults {
    const val GEMINI = "gemini-3.8-flash"
    val GEMINI_FALLBACKS = listOf("gemini-3.5-flash-lite", "gemini-flash-latest", "gemini-3.6-flash", "gemini-3.1-flash-lite")

    const val OPENAI = "gpt-6-luna"
    val OPENAI_FALLBACKS = listOf("gpt-6.1-terra", "gpt-6.2-sol", "gpt-6.3-astra", "gpt-5.6-luna", "gpt-4.1", "gpt-4o-mini")

    const val XAI_GROK = "grok-4.7"
    val XAI_GROK_FALLBACKS = listOf("grok-4.6", "grok-4.5", "grok-4.3", "grok-3")

    const val GROQ = "openai/gpt-oss-120b"
    val GROQ_FALLBACKS = listOf("openai/gpt-oss-20b", "llama-3.3-70b-versatile")

    const val OPENROUTER = "openrouter/free"
    val OPENROUTER_FALLBACKS = listOf(
        "google/gemma-4-31b-it:free",
        "google/gemma-4-26b-a4b-it:free",
        "nvidia/nemotron-3.5-lightning:free",
        "nvidia/nemotron-3-ultra-550b-a55b:free",
        "z-ai/glm-5.3:free"
    )

    const val MISTRAL = "mistral-small-latest"
    val MISTRAL_FALLBACKS = listOf("mistral-medium-latest", "mistral-large-latest", "open-mistral-nemo")

    const val HUGGINGFACE = "deepseek-ai/DeepSeek-R1:fastest"
    val HUGGINGFACE_FALLBACKS = listOf("meta-llama/Llama-3.1-8B-Instruct:fastest", "Qwen/Qwen2.5-72B-Instruct:fastest")

    private val DEPRECATED_EXACT = setOf(
        "gemini-1.0-pro",
        "gemini-1.5-flash",
        "gemini-1.5-flash-8b",
        "gemini-1.5-pro",
        "gemini-2.0-flash-exp",
        "gpt-3.5-turbo",
        "gpt-4",
        "gpt-4-turbo",
        "grok-beta",
        "grok-2",
        "grok-2-latest",
        "grok-2-1212",
        "gemma2-9b-it",
        "mixtral-8x7b-32768",
        "llama3-8b-8192",
        "llama3-70b-8192",
        "google/gemini-2.0-flash-exp:free"
    )

    fun isDeprecatedModel(modelId: String): Boolean {
        val m = modelId.trim().lowercase()
        if (m.isEmpty()) return false
        return m in DEPRECATED_EXACT ||
            m.startsWith("gemini-1.0") ||
            m.startsWith("gemini-1.5") ||
            m.startsWith("grok-2") ||
            m.startsWith("grok-beta") ||
            m.startsWith("gpt-3.5")
    }

    fun defaultFor(type: AiProviderType): String = when (type) {
        AiProviderType.GEMINI_REST -> GEMINI
        AiProviderType.OPENAI -> OPENAI
        AiProviderType.XAI_GROK -> XAI_GROK
        AiProviderType.GROQ -> GROQ
        AiProviderType.OPENROUTER -> OPENROUTER
        AiProviderType.MISTRAL -> MISTRAL
        AiProviderType.HUGGINGFACE -> HUGGINGFACE
        AiProviderType.POLLINATIONS -> "openai"
        else -> ""
    }

    fun upgradeIfDeprecated(type: AiProviderType, modelId: String): String {
        val clean = modelId.trim()
        return if (clean.isBlank() || isDeprecatedModel(clean)) defaultFor(type) else clean
    }
}

/**
 * Live `/models` discovery cache so Raphael always finds and uses ONLY models
 * currently active on the user's own API key — even when providers retire old models.
 */
object LiveModelDiscovery {
    private const val CACHE_TTL_MS = 10 * 60 * 1000L
    private data class CacheEntry(val fetchedAt: Long, val models: List<String>)
    private val cache = java.util.concurrent.ConcurrentHashMap<String, CacheEntry>()

    private fun cacheKey(tag: String, apiKey: String): String =
        "$tag:${apiKey.takeLast(6)}:${apiKey.length}"

    fun clearFor(tag: String) {
        cache.keys.removeAll { it.startsWith("$tag:") }
    }

    private fun isExcludedNonChatModel(id: String): Boolean {
        val lower = id.lowercase()
        val banned = listOf(
            "embed", "whisper", "tts", "dall-e", "imagen", "veo", "sora", "lyria",
            "moderation", "realtime", "transcribe", "rerank", "babbage", "davinci",
            "curie", "ada", "prompt-guard", "guard-", "aqa", "robotics",
            "computer-use", "native-audio", "live-preview", "image-gen", "imagine"
        )
        return banned.any { lower.contains(it) } || CurrentModelDefaults.isDeprecatedModel(lower)
    }

    suspend fun fetchGeminiModels(
        client: OkHttpClient,
        apiKey: String,
        forceRefresh: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isEmpty()) return@withContext emptyList()
        val ck = cacheKey("gemini", cleanKey)
        if (!forceRefresh) {
            cache[ck]?.takeIf { System.currentTimeMillis() - it.fetchedAt < CACHE_TTL_MS }?.let {
                return@withContext it.models
            }
        }
        val discovered = mutableListOf<String>()
        runCatching {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100&key=${URLEncoder.encode(cleanKey, "UTF-8")}")
                .addHeader("x-goog-api-key", cleanKey)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "RaphaelAI/2.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("models") ?: return@use
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                    var supportsGenerate = false
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                    if (!supportsGenerate) continue
                    val rawName = obj.optString("name").removePrefix("models/").trim()
                    if (rawName.isNotBlank() && !isExcludedNonChatModel(rawName)) {
                        discovered.add(rawName)
                    }
                }
            }
        }
        val sorted = discovered.distinct().sortedByDescending { name ->
            val l = name.lowercase()
            when {
                l == "gemini-flash-latest" -> 1000
                l.startsWith("gemini-3") && l.contains("flash") -> 960
                l.contains("2.5-flash") && !l.contains("lite") -> 920
                l.contains("flash") && !l.contains("lite") && !l.contains("exp") && !l.contains("preview") -> 900
                l.contains("flash-lite") && !l.contains("exp") -> 840
                l.contains("flash") -> 800
                l == "gemini-pro-latest" -> 760
                l.startsWith("gemini-4") -> 740
                l.startsWith("gemini-3") -> 720
                l.contains("2.5-pro") -> 700
                l.contains("pro") -> 650
                else -> 500
            }
        }
        if (sorted.isNotEmpty()) {
            cache[ck] = CacheEntry(System.currentTimeMillis(), sorted)
        }
        sorted
    }

    suspend fun fetchOpenAiCompatibleModels(
        client: OkHttpClient,
        tag: String,
        modelsEndpointUrl: String,
        apiKey: String,
        extraHeaders: Map<String, String> = emptyMap(),
        preferFreeModels: Boolean = false,
        forceRefresh: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isEmpty() || modelsEndpointUrl.isBlank()) return@withContext emptyList()
        val ck = cacheKey(tag, cleanKey)
        if (!forceRefresh) {
            cache[ck]?.takeIf { System.currentTimeMillis() - it.fetchedAt < CACHE_TTL_MS }?.let {
                return@withContext it.models
            }
        }
        val discovered = mutableListOf<String>()
        runCatching {
            val rb = Request.Builder()
                .url(modelsEndpointUrl)
                .addHeader("Authorization", "Bearer $cleanKey")
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "RaphaelAI/2.0")
                .get()
            extraHeaders.forEach { (k, v) -> rb.addHeader(k, v) }
            client.newCall(rb.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val raw = resp.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("data") ?: return@use
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isNotBlank() && !isExcludedNonChatModel(id)) {
                        discovered.add(id)
                    }
                }
            }
        }
        val filtered = if (preferFreeModels) {
            val freeOnly = discovered.filter { it == "openrouter/free" || it.endsWith(":free") }
            if (freeOnly.isNotEmpty()) freeOnly else discovered
        } else {
            discovered
        }
        val sorted = filtered.distinct().sortedByDescending { id ->
            val l = id.lowercase()
            when {
                preferFreeModels && l == "openrouter/free" -> 1000
                preferFreeModels && l.endsWith(":free") && l.contains("gemma-4") -> 920
                preferFreeModels && l.endsWith(":free") && l.contains("nemotron") -> 900
                preferFreeModels && l.endsWith(":free") && l.contains("glm") -> 880
                preferFreeModels && l.endsWith(":free") -> 850
                l.contains("gpt-6-luna") -> 960
                l.contains("gpt-6.1") -> 940
                l.contains("gpt-6.2") -> 920
                l.contains("gpt-6.3") -> 900
                l.startsWith("gpt-6") -> 880
                l.startsWith("gpt-5") -> 860
                l.startsWith("gpt-4.1") -> 830
                l.startsWith("gpt-4o") -> 810
                l == "grok-4.3" -> 960
                l.startsWith("grok-4.7") -> 940
                l.startsWith("grok-4.6") -> 930
                l.startsWith("grok-4.5") -> 920
                l.startsWith("grok-4") -> 900
                l.startsWith("grok-3") -> 840
                l.contains("gpt-oss-120b") -> 950
                l.contains("gpt-oss-20b") -> 930
                l.contains("mistral-small-latest") -> 950
                l.contains("mistral-medium-latest") -> 900
                l.contains("mistral-large-latest") -> 880
                l.contains("deepseek-r1") -> 940
                l.contains("llama-3.3") -> 860
                l.contains("llama-4") -> 890
                l.contains("latest") -> 840
                else -> 500
            }
        }
        if (sorted.isNotEmpty()) {
            cache[ck] = CacheEntry(System.currentTimeMillis(), sorted.take(40))
        }
        sorted.take(40)
    }
}

private fun isModelUnavailableError(code: Int, message: String): Boolean {
    if (code == 404 || code == 410) return true
    val l = message.lowercase()
    return l.contains("not found") ||
        l.contains("does not exist") ||
        l.contains("does not have access") ||
        l.contains("access to model") ||
        l.contains("only supported in") ||
        l.contains("v1/responses") ||
        l.contains("not supported") ||
        l.contains("deprecated") ||
        l.contains("decommissioned") ||
        l.contains("retired") ||
        l.contains("no longer available") ||
        l.contains("unknown model") ||
        l.contains("invalid model") ||
        l.contains("model_not_found") ||
        l.contains("unsupported model")
}

private fun requiresResponsesApiError(message: String): Boolean {
    val l = message.lowercase()
    return l.contains("v1/responses") ||
        l.contains("responses api") ||
        l.contains("not a chat model")
}

private fun isInvalidAuthError(code: Int, message: String): Boolean {
    if (code == 401) return true
    val l = message.lowercase()
    return l.contains("api key not valid") ||
        l.contains("api_key_invalid") ||
        l.contains("invalid_api_key") ||
        l.contains("incorrect api key") ||
        l.contains("invalid x-api-key") ||
        l.contains("unauthorized")
}

/**
 * Direct Google Gemini REST provider with automatic current-model resolution,
 * live `/v1beta/models` discovery, real error extraction, Google Search grounding,
 * and WAV audio transcription.
 */
class GeminiRestProvider(
    private val context: Context,
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    override val type: AiProviderType = AiProviderType.GEMINI_REST
    override val displayName: String = "Gemini"

    fun isConfigured(settings: RaphaelSettings): Boolean = sanitizeApiKey(settings.geminiApiKey).isNotEmpty()

    suspend fun discoverModels(settings: RaphaelSettings, forceRefresh: Boolean = false): List<String> {
        val live = LiveModelDiscovery.fetchGeminiModels(client, settings.geminiApiKey, forceRefresh)
        return live.ifEmpty {
            listOf(CurrentModelDefaults.GEMINI) + CurrentModelDefaults.GEMINI_FALLBACKS
        }.distinct()
    }

    private fun initialCandidates(preferred: String): List<String> = buildList {
        val upgraded = CurrentModelDefaults.upgradeIfDeprecated(AiProviderType.GEMINI_REST, preferred)
        if (upgraded.isNotBlank()) add(upgraded)
        add(CurrentModelDefaults.GEMINI)
        addAll(CurrentModelDefaults.GEMINI_FALLBACKS)
    }.distinct()

    override suspend fun generateText(
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult = generateTextInternal(systemPrompt, userPrompt, history, settings, useGoogleSearchGrounding = false)

    suspend fun generateTextWithGrounding(
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult = generateTextInternal(systemPrompt, userPrompt, history, settings, useGoogleSearchGrounding = true)

    private suspend fun executeGenerateCall(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        useGoogleSearchGrounding: Boolean
    ): Triple<Boolean, String, Pair<Int, String>> = withContext(Dispatchers.IO) {
        val contents = JSONArray().apply {
            history.takeLast(6).forEach { (role, msg) ->
                if (msg.isNotBlank()) {
                    put(JSONObject().apply {
                        put("role", if (role == "USER") "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", msg)))
                    })
                }
            }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            })
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val payloadObj = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            })
            put("contents", contents)
            if (useGoogleSearchGrounding) {
                put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            }
        }
        try {
            val req = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "RaphaelAI/2.0")
                .post(payloadObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val text = parseGeminiRestText(raw)
                    if (text.isNotBlank()) {
                        Triple(true, text, resp.code to "")
                    } else {
                        Triple(false, "", resp.code to "Resposta vazia do modelo $model.")
                    }
                } else {
                    Triple(false, "", resp.code to formatHttpApiError(resp.code, raw, "Gemini/$model"))
                }
            }
        } catch (e: Exception) {
            Triple(false, "", 0 to "Erro de rede (Gemini): ${e.localizedMessage ?: "verifique internet"}")
        }
    }

    private suspend fun generateTextInternal(
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings,
        useGoogleSearchGrounding: Boolean
    ): AiTextResult = withContext(Dispatchers.IO) {
        val apiKey = sanitizeApiKey(settings.geminiApiKey)
        if (apiKey.isEmpty()) return@withContext AiTextResult(false, "", displayName, errorMessage = "Chave Gemini não configurada.")
        if (!apiKey.startsWith("AIza")) {
            val hint = detectWrongKeyProviderHint(apiKey)
            if (hint != null) {
                return@withContext AiTextResult(false, "", displayName, errorMessage = "Esta chave parece ser de $hint, não do Google AI Studio (AIza...).")
            }
        }

        val tried = linkedSetOf<String>()
        var lastError = "Sem resposta do Gemini."
        var needLiveDiscovery = false

        // Phase 1: Try current active defaults first (fast path; jump immediately to live /models on 404/unavailable)
        for (model in initialCandidates(settings.geminiModel)) {
            tried.add(model)
            val (ok, text, errPair) = executeGenerateCall(apiKey, model, systemPrompt, userPrompt, history, useGoogleSearchGrounding)
            if (ok) {
                return@withContext AiTextResult(
                    true,
                    text,
                    if (useGoogleSearchGrounding) "Gemini + Search ($model)" else "Gemini ($model)"
                )
            }
            val (code, errMsg) = errPair
            if (useGoogleSearchGrounding && (code == 400 || code == 403 || code == 404 || code == 429)) {
                val (ok2, text2, _) = executeGenerateCall(apiKey, model, systemPrompt, userPrompt, history, false)
                if (ok2) return@withContext AiTextResult(true, text2, "Gemini ($model)")
            }
            lastError = errMsg
            if (isInvalidAuthError(code, errMsg)) {
                return@withContext AiTextResult(false, "", displayName, errorMessage = errMsg)
            }
            if (isModelUnavailableError(code, errMsg)) {
                needLiveDiscovery = true
                break
            }
        }

        // Phase 2: Query live `/v1beta/models` from the user's OWN key and retry with real active models!
        val liveModels = LiveModelDiscovery.fetchGeminiModels(client, apiKey, forceRefresh = needLiveDiscovery)
            .filterNot { it in tried }
            .take(5)
        for (model in liveModels) {
            tried.add(model)
            val (ok, text, errPair) = executeGenerateCall(apiKey, model, systemPrompt, userPrompt, history, false)
            if (ok) {
                return@withContext AiTextResult(true, text, "Gemini ($model)")
            }
            val (code, errMsg) = errPair
            lastError = errMsg
            if (isInvalidAuthError(code, errMsg)) break
        }
        AiTextResult(false, "", displayName, errorMessage = lastError)
    }

    suspend fun transcribeAudioWav(wavBytes: ByteArray, settings: RaphaelSettings): AiTextResult = withContext(Dispatchers.IO) {
        val apiKey = sanitizeApiKey(settings.geminiApiKey)
        if (apiKey.isEmpty() || wavBytes.size <= 44) {
            return@withContext AiTextResult(false, "", displayName, errorMessage = "Sem chave Gemini ou áudio vazio.")
        }
        val b64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        val parts = JSONArray().apply {
            put(JSONObject().put("text", "Transcreve exatamente o que foi dito em ${settings.languageTag}. Devolve apenas o texto falado. Se for silêncio ou ruído, responde apenas: SILENCIO"))
            put(JSONObject().put("inlineData", JSONObject().apply {
                put("mimeType", "audio/wav")
                put("data", b64)
            }))
        }
        val payload = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts))).toString()
        var lastError = "Falha na transcrição áudio Gemini."
        val candidates = (initialCandidates(settings.geminiModel) + LiveModelDiscovery.fetchGeminiModels(client, apiKey)).distinct().take(6)
        for (model in candidates) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
            val req = Request.Builder().url(url).addHeader("x-goog-api-key", apiKey)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            try {
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val txt = parseGeminiRestText(raw).trim().trim('"', '\'', '.', ' ')
                        if (txt.isBlank() || txt.equals("SILENCIO", true) || txt.equals("SILÊNCIO", true)) {
                            return@withContext AiTextResult(true, "", "Gemini Áudio ($model)")
                        }
                        return@withContext AiTextResult(true, txt, "Gemini Áudio ($model)")
                    } else {
                        lastError = formatHttpApiError(resp.code, raw, "Gemini/$model")
                        if (isInvalidAuthError(resp.code, lastError)) {
                            return@withContext AiTextResult(false, "", displayName, errorMessage = lastError)
                        }
                    }
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Erro de rede."
            }
        }
        AiTextResult(false, "", displayName, errorMessage = lastError)
    }

    override suspend fun generateImage(prompt: String, settings: RaphaelSettings): AiImageResult =
        AiImageResult(false, null, "Use Pollinations, Hugging Face ou AI Horde", displayName)

    override suspend fun analyzeImage(bitmap: Bitmap, question: String, settings: RaphaelSettings): AiTextResult =
        withContext(Dispatchers.IO) {
            val apiKey = sanitizeApiKey(settings.geminiApiKey)
            if (apiKey.isEmpty()) return@withContext AiTextResult(false, "", displayName, errorMessage = "Sem chave Gemini.")
            val scaled = scaleBitmapCompact(bitmap, 1024)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            val parts = JSONArray().apply {
                put(JSONObject().put("text", question.ifBlank { "Analisa esta imagem em português." }))
                put(JSONObject().put("inlineData", JSONObject().apply {
                    put("mimeType", "image/jpeg")
                    put("data", b64)
                }))
            }
            val payload = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts))).toString()
            var lastError = "Falha na visão Gemini."
            val candidates = (initialCandidates(settings.geminiModel) + LiveModelDiscovery.fetchGeminiModels(client, apiKey)).distinct().take(6)
            for (model in candidates) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
                try {
                    val req = Request.Builder().url(url).addHeader("x-goog-api-key", apiKey)
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
                    client.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val text = parseGeminiRestText(raw)
                            if (text.isNotBlank()) return@withContext AiTextResult(true, text, "Gemini ($model)")
                        } else {
                            lastError = formatHttpApiError(resp.code, raw, "Gemini/$model")
                            if (isInvalidAuthError(resp.code, lastError)) {
                                return@withContext AiTextResult(false, "", displayName, errorMessage = lastError)
                            }
                        }
                    }
                } catch (e: Exception) {
                    lastError = e.localizedMessage ?: "Erro de rede."
                }
            }
            AiTextResult(false, "", displayName, errorMessage = lastError)
        }
}

class OpenAiCompatibleProvider(
    override val type: AiProviderType,
    override val displayName: String,
    private val endpointUrl: String,
    private val modelsEndpointUrl: String = "",
    private val keySelector: (RaphaelSettings) -> String,
    private val modelSelector: (RaphaelSettings) -> String,
    private val defaultModel: String,
    private val fallbackModels: List<String> = emptyList(),
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val preferFreeModels: Boolean = false,
    private val appContext: Context? = null,
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    fun isConfigured(settings: RaphaelSettings): Boolean = sanitizeApiKey(keySelector(settings)).isNotEmpty()

    suspend fun discoverModels(settings: RaphaelSettings, forceRefresh: Boolean = false): List<String> {
        val live = LiveModelDiscovery.fetchOpenAiCompatibleModels(
            client = client,
            tag = type.name.lowercase(),
            modelsEndpointUrl = modelsEndpointUrl,
            apiKey = keySelector(settings),
            extraHeaders = extraHeaders,
            preferFreeModels = preferFreeModels,
            forceRefresh = forceRefresh
        )
        return live.ifEmpty {
            (listOf(defaultModel) + fallbackModels).filter { it.isNotBlank() && !CurrentModelDefaults.isDeprecatedModel(it) }
        }.distinct()
    }

    private fun initialCandidates(settings: RaphaelSettings): List<String> = buildList {
        val upgraded = CurrentModelDefaults.upgradeIfDeprecated(type, modelSelector(settings))
        if (upgraded.isNotBlank()) add(upgraded)
        if (defaultModel.isNotBlank() && !CurrentModelDefaults.isDeprecatedModel(defaultModel)) add(defaultModel)
        fallbackModels.filterNot { CurrentModelDefaults.isDeprecatedModel(it) }.forEach { add(it) }
    }.distinct()

    private suspend fun executeOpenAiResponsesCall(
        apiKey: String,
        model: String,
        messages: JSONArray
    ): Triple<Boolean, String, Pair<Int, String>> = withContext(Dispatchers.IO) {
        val responsesUrl = endpointUrl.replace("/v1/chat/completions", "/v1/responses")
        if (responsesUrl == endpointUrl) {
            return@withContext Triple(false, "", 0 to "Endpoint não suporta Responses API.")
        }
        val inputItems = JSONArray()
        for (i in 0 until messages.length()) {
            val m = messages.optJSONObject(i) ?: continue
            val role = m.optString("role", "user")
            val content = m.optString("content", "")
            if (content.isNotBlank()) {
                inputItems.put(JSONObject().put("role", role).put("content", content))
            }
        }
        val body = JSONObject().put("model", model).put("input", inputItems).toString()
        val reqBuilder = Request.Builder()
            .url(responsesUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .addHeader("User-Agent", "RaphaelAI/3.2")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        extraHeaders.forEach { (k, v) -> reqBuilder.addHeader(k, v) }
        try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val text = parseOpenAiResponsesText(raw)
                    if (text.isNotBlank()) {
                        Triple(true, text, resp.code to "")
                    } else {
                        Triple(false, "", resp.code to "Resposta vazia de $displayName/$model (Responses).")
                    }
                } else {
                    Triple(false, "", resp.code to formatHttpApiError(resp.code, raw, "$displayName/$model"))
                }
            }
        } catch (e: Exception) {
            Triple(false, "", 0 to "Erro de rede ($displayName): ${e.localizedMessage ?: "verifique internet"}")
        }
    }

    private suspend fun executeChatCall(
        apiKey: String,
        model: String,
        messages: JSONArray
    ): Triple<Boolean, String, Pair<Int, String>> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("model", model).put("messages", messages).toString()
        val reqBuilder = Request.Builder()
            .url(endpointUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .addHeader("User-Agent", "RaphaelAI/3.2")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        extraHeaders.forEach { (k, v) -> reqBuilder.addHeader(k, v) }
        try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val text = parseOpenAiMessage(raw)
                    if (text.isNotBlank()) {
                        Triple(true, text, resp.code to "")
                    } else {
                        Triple(false, "", resp.code to "Resposta vazia de $displayName/$model.")
                    }
                } else {
                    val formatted = formatHttpApiError(resp.code, raw, "$displayName/$model")
                    if (type == AiProviderType.OPENAI && requiresResponsesApiError(formatted)) {
                        return@withContext executeOpenAiResponsesCall(apiKey, model, messages)
                    }
                    Triple(false, "", resp.code to formatted)
                }
            }
        } catch (e: Exception) {
            Triple(false, "", 0 to "Erro de rede ($displayName): ${e.localizedMessage ?: "verifique internet"}")
        }
    }

    override suspend fun generateText(
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult = withContext(Dispatchers.IO) {
        val apiKey = sanitizeApiKey(keySelector(settings))
        if (apiKey.isEmpty()) return@withContext AiTextResult(false, "", displayName, errorMessage = "Chave de $displayName não configurada.")
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(6).forEach { (role, c) ->
                if (c.isNotBlank()) put(JSONObject().put("role", if (role == "USER") "user" else "assistant").put("content", c))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val tried = linkedSetOf<String>()
        var lastError = "Sem resposta de $displayName."
        var needLiveDiscovery = false

        // Phase 1: Try current active model first; jump immediately to live /models on 404/unavailable
        for (model in initialCandidates(settings)) {
            tried.add(model)
            val (ok, text, errPair) = executeChatCall(apiKey, model, messages)
            if (ok) return@withContext AiTextResult(true, text, "$displayName ($model)")
            val (code, errMsg) = errPair
            lastError = errMsg
            if (isInvalidAuthError(code, errMsg)) {
                return@withContext AiTextResult(false, "", displayName, errorMessage = errMsg)
            }
            if (isModelUnavailableError(code, errMsg)) {
                needLiveDiscovery = true
                break
            }
        }

        // Phase 2: Query live `/models` from the user's OWN key and retry automatically!
        if (modelsEndpointUrl.isNotBlank()) {
            val liveModels = LiveModelDiscovery.fetchOpenAiCompatibleModels(
                client = client,
                tag = type.name.lowercase(),
                modelsEndpointUrl = modelsEndpointUrl,
                apiKey = apiKey,
                extraHeaders = extraHeaders,
                preferFreeModels = preferFreeModels,
                forceRefresh = needLiveDiscovery
            ).filterNot { it in tried }.take(5)

            for (model in liveModels) {
                tried.add(model)
                val (ok, text, errPair) = executeChatCall(apiKey, model, messages)
                if (ok) return@withContext AiTextResult(true, text, "$displayName ($model)")
                val (code, errMsg) = errPair
                lastError = errMsg
                if (isInvalidAuthError(code, errMsg)) break
            }
        }
        AiTextResult(false, "", displayName, errorMessage = lastError)
    }

    override suspend fun generateImage(prompt: String, settings: RaphaelSettings): AiImageResult =
        AiImageResult(false, null, "Use Pollinations, Hugging Face ou AI Horde", displayName)

    override suspend fun analyzeImage(bitmap: Bitmap, question: String, settings: RaphaelSettings): AiTextResult =
        AiTextResult(false, "", displayName, errorMessage = "Use Gemini ou Pollinations Vision.")
}

private fun parseGeminiRestText(raw: String): String = try {
    val parts = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
        ?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
    buildString {
        for (i in 0 until parts.length()) {
            val t = parts.getJSONObject(i).optString("text")
            if (t.isNotBlank()) append(t)
        }
    }.trim()
} catch (_: Exception) { "" }

private fun parseOpenAiResponsesText(raw: String): String = try {
    val json = JSONObject(raw)
    val direct = json.optString("output_text").trim()
    if (direct.isNotBlank()) return direct
    val outputArr = json.optJSONArray("output") ?: return ""
    buildString {
        for (i in 0 until outputArr.length()) {
            val item = outputArr.optJSONObject(i) ?: continue
            val contentArr = item.optJSONArray("content") ?: continue
            for (j in 0 until contentArr.length()) {
                val c = contentArr.optJSONObject(j) ?: continue
                val t = c.optString("text")
                if (t.isNotBlank()) append(t)
            }
        }
    }.trim()
} catch (_: Exception) { "" }

private fun parseOpenAiMessage(raw: String): String = try {
    val json = JSONObject(raw)
    val choices = json.optJSONArray("choices")
    val msg = choices?.optJSONObject(0)?.optJSONObject("message") ?: return ""
    val contentObj = msg.opt("content")
    when (contentObj) {
        is String -> contentObj.trim()
        is JSONArray -> buildString {
            for (i in 0 until contentObj.length()) {
                val part = contentObj.opt(i)
                when (part) {
                    is String -> append(part)
                    is JSONObject -> append(part.optString("text"))
                }
            }
        }.trim()
        else -> ""
    }.ifBlank { msg.optString("reasoning_content").trim() }
} catch (_: Exception) { "" }

private fun formatHttpApiError(code: Int, rawBody: String, label: String): String {
    val extracted = try {
        val obj = JSONObject(rawBody)
        when {
            obj.has("error") && obj.opt("error") is JSONObject ->
                obj.getJSONObject("error").optString("message").ifBlank { obj.getJSONObject("error").optString("status") }
            obj.has("error") -> obj.optString("error")
            obj.has("message") -> obj.optString("message")
            else -> ""
        }
    } catch (_: Exception) {
        rawBody.take(140)
    }.replace(Regex("\\s+"), " ").trim().take(180)

    val friendly = when (code) {
        401 -> "Chave inválida ou expirada"
        402 -> "Sem saldo/créditos na conta"
        403 -> "Acesso negado (verifique permissões/região da chave)"
        404 -> "Modelo não encontrado"
        429 -> "Limite de uso/quota atingido"
        500, 502, 503 -> "Servidor temporariamente indisponível"
        else -> "Erro HTTP $code"
    }
    return if (extracted.isNotBlank()) "$label • $friendly ($code): $extracted" else "$label • $friendly ($code)"
}

fun sanitizeApiKey(raw: String): String = raw
    .replace(Regex("[\\u200B-\\u200D\\uFEFF\\r\\n\\t]"), "")
    .trim()
    .removePrefix("Bearer ")
    .removePrefix("bearer ")
    .trim('"', '\'', ' ')

fun detectWrongKeyProviderHint(apiKey: String): String? = when {
    apiKey.startsWith("AIza") -> "Google Gemini"
    apiKey.startsWith("sk-or-v1-") -> "OpenRouter"
    apiKey.startsWith("gsk_") -> "Groq"
    apiKey.startsWith("xai-") -> "xAI Grok"
    apiKey.startsWith("hf_") -> "Hugging Face"
    apiKey.startsWith("tvly-") -> "Tavily Busca Web"
    apiKey.startsWith("sk-") -> "OpenAI"
    else -> null
}

private fun scaleBitmapCompact(bitmap: Bitmap, maxDim: Int): Bitmap {
    val maxSide = maxOf(bitmap.width, bitmap.height)
    if (maxSide <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / maxSide.toFloat()
    return Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * ratio).toInt().coerceAtLeast(1),
        (bitmap.height * ratio).toInt().coerceAtLeast(1),
        true
    )
}

fun maskApiKey(raw: String): String {
    val clean = sanitizeApiKey(raw)
    if (clean.isEmpty()) return "Sem chave"
    return if (clean.length <= 4) "····$clean" else "····${clean.takeLast(4)}"
}

fun countConfiguredAiKeys(settings: RaphaelSettings): Int = listOf(
    settings.geminiApiKey,
    settings.openAiApiKey,
    settings.xaiApiKey,
    settings.openRouterApiKey,
    settings.groqApiKey,
    settings.mistralApiKey,
    settings.huggingFaceApiKey,
    settings.webSearchApiKey,
    settings.elevenLabsApiKey
).count { sanitizeApiKey(it).isNotEmpty() }
