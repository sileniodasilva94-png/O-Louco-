package com.example.openjarvis

import android.content.Context
import com.example.ai.isFirebaseReady
import com.example.security.RaphaelSecretVault
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class OpenJarvisBrainReply(
    val success: Boolean,
    val text: String,
    val engineUsed: String,
    val modelUsed: String,
    val latencyMs: Long,
    val isLocal: Boolean,
    val errorNote: String = ""
)

/**
 * Unified RAPHAEL AI 4 cloud & local AI brain replacing the old scattered provider pipeline.
 * Supports:
 * - Google Gemini Cloud via Firebase AI Logic (gemini-4-hydrogen -> gemini-3.5-flash-lite)
 * - OpenAI, OpenRouter, MiniMax, vLLM, SGLang, llama.cpp (OpenAI-compatible /chat/completions)
 * - Anthropic Messages API (/v1/messages)
 * - Ollama (/api/chat, loopback HTTP allowed safely via network_security_config.xml)
 * Automatic failover to Firebase Gemini Cloud guarantees fast, reliable answers even when
 * an optional external API key or local server is offline.
 */
class OpenJarvisCloudBrain(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun ask(
        prompt: String,
        plan: ActionPlan,
        config: OpenJarvisConfigState,
        recentHistory: List<Pair<String, String>> = emptyList()
    ): OpenJarvisBrainReply {
        val started = System.currentTimeMillis()
        val preferred = plan.selectedEngine

        // 1. Try user's chosen OpenJarvis engine first
        var externalError = ""
        if (preferred != JarvisEngineType.GEMINI_CLOUD) {
            val externalRes = callExternalEngine(preferred, prompt, plan, config, recentHistory)
            if (externalRes.isSuccess) {
                val txt = externalRes.getOrThrow().trim()
                if (txt.isNotBlank()) {
                    return OpenJarvisBrainReply(
                        success = true,
                        text = txt,
                        engineUsed = preferred.label,
                        modelUsed = plan.selectedModel,
                        latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(10L),
                        isLocal = preferred.isLocal
                    )
                }
            } else {
                externalError = externalRes.exceptionOrNull()?.message?.take(100).orEmpty()
            }
        }

        // 2. Primary Cloud Brain: Firebase AI Logic Gemini (zero API key, App Check protected)
        if (isFirebaseReady(context)) {
            val cloudRes = callFirebaseGemini(prompt, plan, config, recentHistory)
            if (cloudRes.isSuccess) {
                val (txt, modelName) = cloudRes.getOrThrow()
                if (txt.isNotBlank()) {
                    val failoverNote = if (externalError.isNotBlank()) {
                        "${preferred.label} falhou ($externalError) — respondido via Gemini Cloud."
                    } else ""
                    return OpenJarvisBrainReply(
                        success = true,
                        text = txt,
                        engineUsed = if (preferred == JarvisEngineType.GEMINI_CLOUD) "Gemini Cloud" else "Gemini Cloud (reserva)",
                        modelUsed = modelName,
                        latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(10L),
                        isLocal = false,
                        errorNote = failoverNote
                    )
                }
            }
        }

        // 3. Honest fallback message when no cloud/local server is reachable
        return OpenJarvisBrainReply(
            success = false,
            text = "Sem ligação ao motor ${preferred.label} ou à nuvem Gemini neste momento. Verifique a internet, a chave/URL do servidor em Configurações > Engine, ou use comandos locais (cálculos, agenda, memória e Oficina 3D).",
            engineUsed = "Offline",
            modelUsed = "Local",
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(10L),
            isLocal = true,
            errorNote = "Motor indisponível"
        )
    }

    private suspend fun callFirebaseGemini(
        prompt: String,
        plan: ActionPlan,
        config: OpenJarvisConfigState,
        recentHistory: List<Pair<String, String>>
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val historyBlock = if (recentHistory.isNotEmpty()) {
            "\nHistórico recente:\n" + recentHistory.takeLast(6).joinToString("\n") { (role, msg) -> "$role: ${msg.take(260)}" }
        } else ""
        val fullPrompt = "$historyBlock\n\nPedido atual do utilizador: $prompt".trim()

        val sysContent = content { text(plan.systemPrompt) }
        val preferLite = config.fastMode || plan.selectedModel == "gemini-3.5-flash-lite"
        val primaryModel = if (preferLite) "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
        val primaryThinking = when {
            preferLite -> ThinkingLevel.MINIMAL
            plan.difficultyScore >= 0.72f && !config.fastMode -> ThinkingLevel.MEDIUM
            else -> ThinkingLevel.LOW
        }
        val secondaryModel = if (preferLite) "gemini-4-hydrogen" else "gemini-3.5-flash-lite"
        val secondaryThinking = if (preferLite) ThinkingLevel.LOW else ThinkingLevel.MINIMAL

        val firstTry = runCatching {
            val model = Firebase.ai.generativeModel(
                modelName = primaryModel,
                systemInstruction = sysContent,
                generationConfig = generationConfig {
                    temperature = config.temperature.coerceIn(0f, 1.5f)
                    thinkingConfig = thinkingConfig { thinkingLevel = primaryThinking }
                }
            )
            val resp = withTimeout(22_000L) { model.generateContent(fullPrompt) }
            resp.text.orEmpty() to primaryModel
        }
        if (firstTry.isSuccess && firstTry.getOrThrow().first.isNotBlank()) return@withContext firstTry

        runCatching {
            val fallback = Firebase.ai.generativeModel(
                modelName = secondaryModel,
                systemInstruction = sysContent,
                generationConfig = generationConfig {
                    temperature = config.temperature.coerceIn(0f, 1.5f)
                    thinkingConfig = thinkingConfig { thinkingLevel = secondaryThinking }
                }
            )
            val resp = withTimeout(18_000L) { fallback.generateContent(fullPrompt) }
            resp.text.orEmpty() to secondaryModel
        }
    }

    private suspend fun callExternalEngine(
        engine: JarvisEngineType,
        prompt: String,
        plan: ActionPlan,
        config: OpenJarvisConfigState,
        recentHistory: List<Pair<String, String>>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = (config.engineUrls[engine.id] ?: engine.defaultUrl).trim().trimEnd('/')
            require(OpenJarvisRouter.isValidServerUrl(baseUrl, allowLoopbackHttp = engine.isLocal)) {
                "URL inválida ou não-HTTPS."
            }
            val apiKey = if (engine.secretKeyName.isNotBlank()) {
                RaphaelSecretVault.getSecret(context, engine.secretKeyName).trim()
            } else ""
            if (!engine.isLocal) {
                require(apiKey.isNotBlank()) { "Chave API ausente para ${engine.label}." }
            }

            when (engine) {
                JarvisEngineType.OLLAMA -> {
                    val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", plan.systemPrompt))
                    recentHistory.takeLast(6).forEach { (r, m) ->
                        msgs.put(JSONObject().put("role", if (r == "USER") "user" else "assistant").put("content", m))
                    }
                    msgs.put(JSONObject().put("role", "user").put("content", prompt))
                    val payload = JSONObject().apply {
                        put("model", plan.selectedModel)
                        put("messages", msgs)
                        put("stream", false)
                        put("options", JSONObject().put("temperature", config.temperature.toDouble()))
                    }
                    val reqBuilder = Request.Builder()
                        .url("$baseUrl/api/chat")
                        .post(payload.toString().toRequestBody(JSON_MEDIA))
                    if (apiKey.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $apiKey")
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        require(resp.isSuccessful) { "Ollama HTTP ${resp.code}" }
                        JSONObject(body).optJSONObject("message")?.optString("content").orEmpty()
                    }
                }

                JarvisEngineType.ANTHROPIC -> {
                    val msgs = JSONArray()
                    recentHistory.takeLast(6).forEach { (r, m) ->
                        msgs.put(JSONObject().put("role", if (r == "USER") "user" else "assistant").put("content", m))
                    }
                    msgs.put(JSONObject().put("role", "user").put("content", prompt))
                    val payload = JSONObject().apply {
                        put("model", plan.selectedModel)
                        put("max_tokens", if (config.fastMode) 512 else 1024)
                        put("temperature", config.temperature.toDouble().coerceIn(0.0, 1.0))
                        put("system", plan.systemPrompt)
                        put("messages", msgs)
                    }
                    val anthEndpoint = when {
                        baseUrl.endsWith("/messages") -> baseUrl
                        baseUrl.endsWith("/v1") -> "$baseUrl/messages"
                        else -> "$baseUrl/v1/messages"
                    }
                    val req = Request.Builder()
                        .url(anthEndpoint)
                        .addHeader("x-api-key", apiKey)
                        .addHeader("anthropic-version", "2023-06-01")
                        .post(payload.toString().toRequestBody(JSON_MEDIA))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        require(resp.isSuccessful) { "Anthropic HTTP ${resp.code}" }
                        JSONObject(body).optJSONArray("content")?.optJSONObject(0)?.optString("text").orEmpty()
                    }
                }

                else -> {
                    // OpenAI-compatible: OpenAI, OpenRouter, MiniMax, vLLM, SGLang, llama.cpp
                    val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", plan.systemPrompt))
                    recentHistory.takeLast(6).forEach { (r, m) ->
                        msgs.put(JSONObject().put("role", if (r == "USER") "user" else "assistant").put("content", m))
                    }
                    msgs.put(JSONObject().put("role", "user").put("content", prompt))
                    val payload = JSONObject().apply {
                        put("model", plan.selectedModel)
                        put("messages", msgs)
                        put("temperature", config.temperature.toDouble())
                        put("max_tokens", if (config.fastMode) 512 else 1200)
                    }
                    val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
                    val reqBuilder = Request.Builder()
                        .url(endpoint)
                        .post(payload.toString().toRequestBody(JSON_MEDIA))
                    if (apiKey.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $apiKey")
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        require(resp.isSuccessful) { "${engine.label} HTTP ${resp.code}" }
                        JSONObject(body).optJSONArray("choices")?.optJSONObject(0)
                            ?.optJSONObject("message")?.optString("content").orEmpty()
                    }
                }
            }
        }
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
