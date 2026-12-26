package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ElevenLabsVoiceItem(
    val voiceId: String,
    val name: String,
    val category: String,
    val previewUrl: String,
    val accentHint: String = ""
)

data class ElevenLabsVoicesResult(
    val success: Boolean,
    val voices: List<ElevenLabsVoiceItem> = emptyList(),
    val message: String = ""
)

/**
 * Free-tier ElevenLabs integration:
 * - Saves & validates API key
 * - Automatically lists ALL voices available in the user's ElevenLabs account
 * - Lets user preview any voice & pick it as Raphael's official speaking voice
 * - On invalid key / quota exhaustion (401/402/429), returns a simple PT notice without crashing
 */
object ElevenLabsClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    private var previewPlayer: MediaPlayer? = null

    suspend fun fetchAvailableVoices(apiKeyRaw: String): ElevenLabsVoicesResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyRaw.trim()
        if (apiKey.isBlank()) {
            return@withContext ElevenLabsVoicesResult(false, message = "Cole a sua chave API da ElevenLabs primeiro.")
        }
        runCatching {
            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/voices")
                .addHeader("xi-api-key", apiKey)
                .addHeader("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    401 -> return@withContext ElevenLabsVoicesResult(
                        false,
                        message = "Chave ElevenLabs inválida ou recusada. A usar voz normal do celular."
                    )
                    402, 429 -> return@withContext ElevenLabsVoicesResult(
                        false,
                        message = "Sem créditos grátis disponíveis na ElevenLabs agora. A usar voz normal do celular."
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext ElevenLabsVoicesResult(
                        false,
                        message = "Erro ElevenLabs (HTTP ${resp.code}). A usar voz normal do celular."
                    )
                }
                val root = JSONObject(body)
                val arr = root.optJSONArray("voices")
                val list = mutableListOf<ElevenLabsVoiceItem>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("voice_id").trim()
                        val name = obj.optString("name").trim()
                        if (id.isBlank() || name.isBlank()) continue
                        val category = obj.optString("category", "premade")
                        val preview = obj.optString("preview_url", "")
                        val labels = obj.optJSONObject("labels")
                        val hint = buildString {
                            val accent = labels?.optString("accent").orEmpty()
                            val gender = labels?.optString("gender").orEmpty()
                            if (gender.isNotBlank()) append(gender)
                            if (accent.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(accent)
                            }
                        }
                        list.add(ElevenLabsVoiceItem(id, name, category, preview, hint))
                    }
                }
                if (list.isEmpty()) {
                    ElevenLabsVoicesResult(false, message = "Chave aceita, mas nenhuma voz foi devolvida pela conta.")
                } else {
                    ElevenLabsVoicesResult(true, list, "Chave aceita! ${list.size} vozes disponíveis.")
                }
            }
        }.getOrElse { e ->
            ElevenLabsVoicesResult(
                false,
                message = "Falha de ligação à ElevenLabs (${e.javaClass.simpleName}). A usar voz normal do celular."
            )
        }
    }

    suspend fun playVoicePreviewOrSample(
        context: Context,
        apiKey: String,
        voice: ElevenLabsVoiceItem,
        onStatus: (String) -> Unit
    ) {
        stopPreview()
        val sampleFile = withContext(Dispatchers.IO) {
            // Prefer zero-credit preview_url first to conserve the user's free ElevenLabs credits!
            if (voice.previewUrl.startsWith("https://")) {
                val previewBytes = runCatching {
                    val req = Request.Builder().url(voice.previewUrl).get().build()
                    httpClient.newCall(req).execute().use { r ->
                        if (r.isSuccessful) r.body?.bytes() else null
                    }
                }.getOrNull()
                if (previewBytes != null && previewBytes.size > 512) {
                    val f = File(context.cacheDir, "el_preview_${System.currentTimeMillis()}.mp3")
                    FileOutputStream(f).use { it.write(previewBytes) }
                    return@withContext f
                }
            }
            // Fallback: short TTS sample
            runCatching {
                val payload = JSONObject().apply {
                    put("text", "Olá! Eu sou o Raphael Simões 4, pronto para construir projetos.")
                    put("model_id", "eleven_multilingual_v2")
                }.toString()
                val req = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/text-to-speech/${voice.voiceId}")
                    .addHeader("xi-api-key", apiKey.trim())
                    .addHeader("Accept", "audio/mpeg")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@runCatching null
                    val bytes = r.body?.bytes() ?: return@runCatching null
                    if (bytes.size < 512) return@runCatching null
                    val f = File(context.cacheDir, "el_sample_${System.currentTimeMillis()}.mp3")
                    FileOutputStream(f).use { it.write(bytes) }
                    f
                }
            }.getOrNull()
        }

        if (sampleFile == null) {
            onStatus("Não foi possível ouvir '${voice.name}' agora (verifique a chave ou créditos).")
            return
        }

        runCatching {
            previewPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(sampleFile.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (previewPlayer === mp) previewPlayer = null
                    runCatching { sampleFile.delete() }
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (previewPlayer === mp) previewPlayer = null
                    runCatching { sampleFile.delete() }
                    true
                }
                prepare()
                start()
            }
            onStatus("A reproduzir amostra de '${voice.name}'...")
        }.onFailure {
            runCatching { sampleFile.delete() }
            onStatus("Erro ao reproduzir amostra da voz.")
        }
    }

    fun stopPreview() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
    }
}
