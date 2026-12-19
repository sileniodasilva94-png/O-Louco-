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

            val postReq = Request.Builder()
                .url("https://text.pollinations.ai/openai")
                .addHeader("User-Agent", "RaphaelAI/1.0")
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
            val url = "https://image.pollinations.ai/prompt/$encoded?model=$encModel&width=768&height=768&nologo=true&seed=$seed"

            val req = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "RaphaelAI/1.0")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty()
                if (resp.isSuccessful && ct.startsWith("image/")) {
                    AiImageResult(
                        success = true,
                        imageUrl = url,
                        statusLabel = "Imagem real gerada sem chave via $label",
                        providerName = label
                    )
                } else {
                    AiImageResult(false, null, "HTTP ${resp.code}", label, errorMessage = "HTTP ${resp.code}")
                }
            }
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
        if (apiKey.isBlank()) return@withContext AiImageResult(false, null, "Sem token HF", label)
        try {
            val payload = JSONObject().put("inputs", prompt.trim().take(350)).toString()
            val req = Request.Builder()
                .url("https://router.huggingface.co/hf-inference/models/black-forest-labs/FLUX.1-schnell")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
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
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext emptyList()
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
 * Direct Google Gemini REST provider with automatic multi-model fallback,
 * x-goog-api-key header, real error extraction, Google Search grounding, and WAV audio transcription.
 */
class GeminiRestProvider(
    private val context: Context,
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    override val type: AiProviderType = AiProviderType.GEMINI_REST
    override val displayName: String = "Gemini"

    fun isConfigured(settings: RaphaelSettings): Boolean = sanitizeApiKey(settings.geminiApiKey).isNotEmpty()

    private fun candidateModels(preferred: String): List<String> = buildList {
        val clean = preferred.trim()
        if (clean.isNotBlank()) add(clean)
        addAll(listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash", "gemini-2.0-flash-lite", "gemini-1.5-flash"))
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

        var lastError = "Sem resposta do Gemini."
        for (model in candidateModels(settings.geminiModel)) {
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
            val attempt = try {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("x-goog-api-key", apiKey)
                    .addHeader("Accept", "application/json")
                    .addHeader("User-Agent", "RaphaelAI/1.0")
                    .post(payloadObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val text = parseGeminiRestText(raw)
                        if (text.isNotBlank()) {
                            return@withContext AiTextResult(
                                true,
                                text,
                                if (useGoogleSearchGrounding) "Gemini + Search ($model)" else "Gemini ($model)"
                            )
                        }
                        "Resposta vazia do modelo $model."
                    } else {
                        // Retry same model without grounding if free tier blocks google_search tool
                        if (useGoogleSearchGrounding && (resp.code == 400 || resp.code == 403 || resp.code == 429)) {
                            val noGround = generateTextInternal(systemPrompt, userPrompt, history, settings, false)
                            if (noGround.success) return@withContext noGround
                        }
                        formatHttpApiError(resp.code, raw, "Gemini/$model")
                    }
                }
            } catch (e: Exception) {
                "Erro de rede (Gemini): ${e.localizedMessage ?: "verifique internet"}"
            }
            lastError = attempt
            // Stop retrying other models if key itself is definitively invalid
            if (lastError.contains("401") || lastError.contains("API key not valid", ignoreCase = true) || lastError.contains("API_KEY_INVALID", ignoreCase = true)) {
                break
            }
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
        for (model in candidateModels(settings.geminiModel)) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
            val req = Request.Builder().url(url).addHeader("x-goog-api-key", apiKey)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            try {
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val txt = parseGeminiRestText(raw).trim().trim('"', '\'', '.', ' ')
                        if (txt.isBlank() || txt.equals("SILENCIO", true) || txt.equals("SILÊNCIO", true)) {
                            return@withContext AiTextResult(true, "", "Gemini Áudio")
                        }
                        return@withContext AiTextResult(true, txt, "Gemini Áudio")
                    } else {
                        lastError = formatHttpApiError(resp.code, raw, "Gemini/$model")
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
            for (model in candidateModels(settings.geminiModel)) {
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
    private val keySelector: (RaphaelSettings) -> String,
    private val modelSelector: (RaphaelSettings) -> String,
    private val defaultModel: String,
    private val fallbackModels: List<String> = emptyList(),
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val appContext: Context? = null,
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    fun isConfigured(settings: RaphaelSettings): Boolean = sanitizeApiKey(keySelector(settings)).isNotEmpty()

    private fun candidateModels(settings: RaphaelSettings): List<String> = buildList {
        val selected = modelSelector(settings).trim()
        if (selected.isNotBlank()) add(selected)
        if (defaultModel.isNotBlank()) add(defaultModel)
        addAll(fallbackModels)
    }.distinct()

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

        var lastError = "Sem resposta de $displayName."
        for (model in candidateModels(settings)) {
            val body = JSONObject().put("model", model).put("messages", messages).toString()
            val reqBuilder = Request.Builder()
                .url(endpointUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "RaphaelAI/1.0")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            extraHeaders.forEach { (k, v) -> reqBuilder.addHeader(k, v) }
            try {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val text = parseOpenAiMessage(raw)
                        if (text.isNotBlank()) return@withContext AiTextResult(true, text, "$displayName ($model)")
                        lastError = "Resposta vazia de $displayName/$model."
                    } else {
                        lastError = formatHttpApiError(resp.code, raw, "$displayName/$model")
                    }
                }
            } catch (e: Exception) {
                lastError = "Erro de rede ($displayName): ${e.localizedMessage ?: "verifique internet"}"
            }
            // Stop retrying other models if key itself is definitively unauthorized
            if (lastError.contains("401") || lastError.contains("invalid_api_key", ignoreCase = true) || lastError.contains("Incorrect API key", ignoreCase = true)) {
                break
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

private fun parseOpenAiMessage(raw: String): String = try {
    val json = JSONObject(raw)
    val choices = json.optJSONArray("choices")
    choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.trim().orEmpty()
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
