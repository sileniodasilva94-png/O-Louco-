package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.example.config.AiProviderType
import com.example.config.RaphaelSettings
import kotlinx.coroutines.Dispatchers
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

/**
 * Direct Google Gemini REST API provider (Google AI Studio API key).
 * Works cleanly on ANY side-loaded APK with ZERO Firebase initialization required.
 */
class GeminiRestProvider(
    private val context: Context,
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    override val type: AiProviderType = AiProviderType.GEMINI_REST
    override val displayName: String = "Google Gemini (AI Studio)"

    fun isConfigured(settings: RaphaelSettings): Boolean = settings.geminiApiKey.trim().isNotEmpty()

    override suspend fun generateText(
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult = withContext(Dispatchers.IO) {
        val apiKey = settings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext AiTextResult(
                success = false,
                text = "",
                providerName = displayName,
                errorMessage = "Chave API do Google Gemini não configurada. Adicione em IAs."
            )
        }
        val model = settings.geminiModel.trim().ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        try {
            val contents = JSONArray().apply {
                history.takeLast(8).forEach { (role, msg) ->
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

            val payload = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                })
                put("contents", contents)
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 1400)
                })
            }.toString()

            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val apiMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty()
                    return@withContext AiTextResult(
                        success = false,
                        text = "",
                        providerName = displayName,
                        errorMessage = "Gemini HTTP ${resp.code}${if (apiMsg.isNotBlank()) ": $apiMsg" else "."}"
                    )
                }
                val text = parseGeminiRestText(raw)
                if (text.isNotBlank()) {
                    AiTextResult(success = true, text = text, providerName = "$displayName ($model)")
                } else {
                    AiTextResult(
                        success = false,
                        text = "",
                        providerName = displayName,
                        errorMessage = "Gemini devolveu resposta vazia."
                    )
                }
            }
        } catch (e: Exception) {
            AiTextResult(
                success = false,
                text = "",
                providerName = displayName,
                errorMessage = "Falha de rede no Gemini: ${e.localizedMessage ?: "Erro desconhecido"}"
            )
        }
    }

    override suspend fun generateImage(
        prompt: String,
        settings: RaphaelSettings
    ): AiImageResult {
        return AiImageResult(
            success = false,
            imageUrl = null,
            statusLabel = "A chave REST Gemini é usada para texto, código e visão; a imagem é gerada via Hugging Face ou Pollinations.",
            providerName = displayName,
            errorMessage = "Use Hugging Face ou Pollinations para imagem."
        )
    }

    override suspend fun analyzeImage(
        bitmap: Bitmap,
        question: String,
        settings: RaphaelSettings
    ): AiTextResult = withContext(Dispatchers.IO) {
        val apiKey = settings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext AiTextResult(
                success = false,
                text = "",
                providerName = displayName,
                errorMessage = "Chave API do Google Gemini não configurada."
            )
        }
        val model = settings.geminiModel.trim().ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        try {
            val scaled = scaleBitmapCompact(bitmap, 1024)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

            val parts = JSONArray().apply {
                put(JSONObject().put("text", question.ifBlank { "Analisa esta imagem em português com precisão." }))
                put(JSONObject().put("inlineData", JSONObject().apply {
                    put("mimeType", "image/jpeg")
                    put("data", b64)
                }))
            }
            val payload = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("role", "user")
                    put("parts", parts)
                }))
            }.toString()

            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val text = if (resp.isSuccessful) parseGeminiRestText(raw) else ""
                if (text.isNotBlank()) {
                    AiTextResult(success = true, text = text, providerName = displayName)
                } else {
                    AiTextResult(
                        success = false,
                        text = "",
                        providerName = displayName,
                        errorMessage = "Análise visual Gemini falhou (HTTP ${resp.code})."
                    )
                }
            }
        } catch (e: Exception) {
            AiTextResult(
                success = false,
                text = "",
                providerName = displayName,
                errorMessage = "Erro visual Gemini: ${e.localizedMessage ?: "Erro desconhecido"}"
            )
        }
    }
}

/**
 * Unified OpenAI-compatible REST provider supporting Groq, OpenRouter, Mistral, and Hugging Face.
 * For Hugging Face, also supports real FLUX.1-schnell image generation using the same free token!
 */
class OpenAiCompatibleProvider(
    override val type: AiProviderType,
    override val displayName: String,
    private val endpointUrl: String,
    private val keySelector: (RaphaelSettings) -> String,
    private val modelSelector: (RaphaelSettings) -> String,
    private val defaultModel: String,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val appContext: Context? = null,
    private val client: OkHttpClient = defaultHttpClient()
) : AiProvider {

    fun isConfigured(settings: RaphaelSettings): Boolean = keySelector(settings).trim().isNotEmpty()

    override suspend fun generateText(
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>>,
        settings: RaphaelSettings
    ): AiTextResult = withContext(Dispatchers.IO) {
        val apiKey = keySelector(settings).trim()
        if (apiKey.isEmpty()) {
            return@withContext AiTextResult(
                success = false,
                text = "",
                providerName = displayName,
                errorMessage = "Chave API de $displayName não configurada."
            )
        }
        val model = modelSelector(settings).trim().ifBlank { defaultModel }

        try {
            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(8).forEach { (role, content) ->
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

            val body = JSONObject().apply {
                put("model", model)
                put("messages", messages)
                put("temperature", 0.7)
            }.toString()

            val reqBuilder = Request.Builder()
                .url(endpointUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            extraHeaders.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val apiMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                            ?: JSONObject(raw).optString("message")
                    }.getOrNull().orEmpty()
                    return@withContext AiTextResult(
                        success = false,
                        text = "",
                        providerName = displayName,
                        errorMessage = "$displayName HTTP ${resp.code}${if (apiMsg.isNotBlank()) ": $apiMsg" else "."}"
                    )
                }
                val text = parseOpenAiMessage(raw)
                if (text.isNotBlank()) {
                    AiTextResult(success = true, text = text, providerName = displayName)
                } else {
                    AiTextResult(
                        success = false,
                        text = "",
                        providerName = displayName,
                        errorMessage = "$displayName devolveu resposta vazia."
                    )
                }
            }
        } catch (e: Exception) {
            AiTextResult(
                success = false,
                text = "",
                providerName = displayName,
                errorMessage = "Falha em $displayName: ${e.localizedMessage ?: "Erro desconhecido"}"
            )
        }
    }

    override suspend fun generateImage(
        prompt: String,
        settings: RaphaelSettings
    ): AiImageResult = withContext(Dispatchers.IO) {
        if (type != AiProviderType.HUGGINGFACE || appContext == null) {
            return@withContext AiImageResult(
                success = false,
                imageUrl = null,
                statusLabel = "$displayName focado em texto/código.",
                providerName = displayName,
                errorMessage = "Geração de imagem não disponível neste provedor."
            )
        }
        val apiKey = keySelector(settings).trim()
        if (apiKey.isEmpty()) {
            return@withContext AiImageResult(
                success = false,
                imageUrl = null,
                statusLabel = "Token Hugging Face em falta.",
                providerName = displayName,
                errorMessage = "Adicione o token Hugging Face na aba IAs."
            )
        }
        try {
            val payload = JSONObject().put("inputs", prompt).toString()
            val req = Request.Builder()
                .url("https://router.huggingface.co/hf-inference/models/black-forest-labs/FLUX.1-schnell")
                .addHeader("Authorization", "Bearer $apiKey")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val contentType = resp.header("Content-Type").orEmpty()
                val bytes = resp.body?.bytes()
                if (resp.isSuccessful && bytes != null && bytes.isNotEmpty() && contentType.startsWith("image/")) {
                    val dir = File(appContext.filesDir, "generated_images").apply { mkdirs() }
                    val ext = if (contentType.contains("png")) "png" else "jpg"
                    val out = File(dir, "raphael_hf_${System.currentTimeMillis()}.$ext")
                    FileOutputStream(out).use { it.write(bytes) }
                    AiImageResult(
                        success = true,
                        imageUrl = Uri.fromFile(out).toString(),
                        statusLabel = "Imagem real gerada via Hugging Face (FLUX.1-schnell)",
                        providerName = displayName
                    )
                } else {
                    AiImageResult(
                        success = false,
                        imageUrl = null,
                        statusLabel = "Falha FLUX Hugging Face (HTTP ${resp.code})",
                        providerName = displayName,
                        errorMessage = "HTTP ${resp.code}"
                    )
                }
            }
        } catch (e: Exception) {
            AiImageResult(
                success = false,
                imageUrl = null,
                statusLabel = "Erro Hugging Face imagem",
                providerName = displayName,
                errorMessage = e.localizedMessage ?: "Erro desconhecido"
            )
        }
    }

    override suspend fun analyzeImage(
        bitmap: Bitmap,
        question: String,
        settings: RaphaelSettings
    ): AiTextResult {
        return AiTextResult(
            success = false,
            text = "",
            providerName = displayName,
            errorMessage = "Visão de fotos encaminhada automaticamente para Gemini ou Pollinations."
        )
    }
}

private fun parseGeminiRestText(raw: String): String {
    return try {
        val json = JSONObject(raw)
        val candidates = json.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val t = parts.getJSONObject(i).optString("text")
            if (t.isNotBlank()) sb.append(t)
        }
        sb.toString().trim()
    } catch (_: Exception) {
        ""
    }
}

private fun parseOpenAiMessage(raw: String): String {
    return try {
        val json = JSONObject(raw)
        val choices = json.optJSONArray("choices") ?: return ""
        if (choices.length() == 0) return ""
        choices.getJSONObject(0)
            .optJSONObject("message")
            ?.optString("content")
            ?.trim()
            .orEmpty()
    } catch (_: Exception) {
        ""
    }
}

private fun scaleBitmapCompact(bitmap: Bitmap, maxDim: Int): Bitmap {
    val maxSide = maxOf(bitmap.width, bitmap.height)
    if (maxSide <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / maxSide.toFloat()
    val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
}

fun countConfiguredAiKeys(settings: RaphaelSettings): Int {
    var count = 0
    if (settings.geminiApiKey.isNotBlank()) count++
    if (settings.groqApiKey.isNotBlank()) count++
    if (settings.openRouterApiKey.isNotBlank()) count++
    if (settings.mistralApiKey.isNotBlank()) count++
    if (settings.huggingFaceApiKey.isNotBlank()) count++
    if (settings.thirdPartyApiKey.isNotBlank() && settings.thirdPartyEndpoint.isNotBlank()) count++
    return count
}
