package com.example.openjarvis

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import com.example.security.RaphaelSecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Real ElevenLabs REST API client (free-tier compatible) with:
 * - API key validation & automatic listing of account voices
 * - Real audio preview & TTS playback via MediaPlayer
 * - Graceful automatic fallback to Android TTS when key is missing, invalid, or out of credits
 */
class ElevenLabsVoiceManager(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackTts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var pendingFallbackText: String? = null

    private fun ensureFallbackTts() {
        if (fallbackTts != null) return
        fallbackTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                fallbackTts?.language = Locale.forLanguageTag("pt-BR")
                ttsReady = true
                val pending = pendingFallbackText
                pendingFallbackText = null
                if (!pending.isNullOrBlank()) {
                    fallbackTts?.speak(pending, TextToSpeech.QUEUE_FLUSH, null, "raphael_oj_fallback")
                }
            }
        }
    }

    suspend fun fetchVoices(apiKeyOverride: String? = null): Result<List<ElevenLabsVoice>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val key = (apiKeyOverride ?: RaphaelSecretVault.getSecret(context, RaphaelSecretVault.ELEVENLABS_API_KEY)).trim()
                require(key.isNotEmpty()) { "Cole sua chave API da ElevenLabs primeiro." }

                val request = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/voices")
                    .addHeader("xi-api-key", key)
                    .get()
                    .build()

                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val friendly = when (resp.code) {
                            401 -> "Chave ElevenLabs inválida ou revogada."
                            402, 429 -> "Sem créditos grátis disponíveis na ElevenLabs no momento."
                            403 -> "A chave não tem permissão para listar vozes."
                            else -> "Erro ElevenLabs (${resp.code}). Verifique a conexão."
                        }
                        throw IllegalStateException(friendly)
                    }
                    val root = JSONObject(body)
                    val voicesArr = root.optJSONArray("voices") ?: JSONArray()
                    val list = (0 until voicesArr.length()).mapNotNull { i ->
                        val v = voicesArr.optJSONObject(i) ?: return@mapNotNull null
                        val id = v.optString("voice_id")
                        if (id.isBlank()) return@mapNotNull null
                        val labels = v.optJSONObject("labels")
                        ElevenLabsVoice(
                            voiceId = id,
                            name = v.optString("name", "Voz"),
                            category = v.optString("category", "premade"),
                            previewUrl = v.optString("preview_url", ""),
                            accent = labels?.optString("accent", "") ?: ""
                        )
                    }
                    list
                }
            }
        }

    suspend fun speak(
        text: String,
        voiceId: String,
        onStatus: (String) -> Unit = {}
    ): Boolean {
        val clean = text.trim().take(750)
        if (clean.isEmpty()) return false
        val key = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.ELEVENLABS_API_KEY).trim()
        if (key.isBlank() || voiceId.isBlank()) {
            speakFallback(clean)
            onStatus("Voz Android (reserva) ativa")
            return false
        }

        val audioFile = withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("text", clean)
                    put("model_id", "eleven_multilingual_v2")
                    put("voice_settings", JSONObject().apply {
                        put("stability", 0.5)
                        put("similarity_boost", 0.75)
                    })
                }
                val req = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                    .addHeader("xi-api-key", key)
                    .addHeader("Accept", "audio/mpeg")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val msg = when (resp.code) {
                            401 -> "Chave ElevenLabs inválida — usando voz do celular."
                            402, 429 -> "Créditos grátis ElevenLabs esgotados — usando voz do celular."
                            else -> "ElevenLabs indisponível (${resp.code}) — usando voz do celular."
                        }
                        throw IllegalStateException(msg)
                    }
                    val out = File(context.cacheDir, "elevenlabs_speech.mp3")
                    resp.body?.byteStream()?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Áudio vazio retornado pela ElevenLabs.")
                    out
                }
            }
        }

        return if (audioFile.isSuccess) {
            withContext(Dispatchers.Main) {
                playLocalMp3(audioFile.getOrThrow())
                onStatus("Falando com ElevenLabs")
            }
            true
        } else {
            val err = audioFile.exceptionOrNull()?.message ?: "Usando voz normal do celular."
            onStatus(err)
            speakFallback(clean)
            false
        }
    }

    fun previewVoice(voice: ElevenLabsVoice, onStatus: (String) -> Unit) {
        if (voice.previewUrl.startsWith("https://")) {
            runCatching {
                stop()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(voice.previewUrl)
                    setOnPreparedListener { it.start(); onStatus("Ouvindo amostra: ${voice.name}") }
                    setOnCompletionListener { mp ->
                        mp.release()
                        if (mediaPlayer === mp) mediaPlayer = null
                    }
                    setOnErrorListener { mp, _, _ ->
                        mp.release()
                        if (mediaPlayer === mp) mediaPlayer = null
                        onStatus("Não foi possível reproduzir a prévia.")
                        true
                    }
                    prepareAsync()
                }
            }.onFailure {
                onStatus("Erro ao abrir prévia da voz.")
            }
        } else {
            onStatus("Testando ${voice.name} com voz do app...")
            speakFallback("Olá, eu sou o Raphael usando a voz ${voice.name}.")
        }
    }

    private fun playLocalMp3(file: File) {
        runCatching {
            stop()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    it.release()
                    if (mediaPlayer === it) mediaPlayer = null
                }
                prepare()
                start()
            }
        }
    }

    fun speakFallback(text: String) {
        if (ttsReady) {
            fallbackTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "raphael_oj_fallback")
        } else {
            pendingFallbackText = text
            ensureFallbackTts()
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { fallbackTts?.stop() }
    }

    fun release() {
        stop()
        runCatching { fallbackTts?.shutdown() }
        fallbackTts = null
    }

    companion object {
        const val API_KEYS_URL = "https://elevenlabs.io/app/settings/api-keys"
        const val VOICE_LIBRARY_URL = "https://elevenlabs.io/app/voice-library"

        /** Real ElevenLabs premade voices available on the free plan (multilingual v2 compatible). */
        val freeTierVoices: List<ElevenLabsVoice> = listOf(
            ElevenLabsVoice("21m00Tcm4TlvDq8ikWAM", "Rachel", "Grátis • Premade", "", "Suave e natural"),
            ElevenLabsVoice("pNInz6obpgDQGcFmaJgB", "Adam", "Grátis • Premade", "", "Grave e confiante"),
            ElevenLabsVoice("ErXwobaYiN019PkySvjV", "Antoni", "Grátis • Premade", "", "Jovem e claro"),
            ElevenLabsVoice("EXAVITQu4vr4xnSDxMaL", "Bella", "Grátis • Premade", "", "Expressiva"),
            ElevenLabsVoice("TxGEqnHWrfWFTfGW9XjX", "Josh", "Grátis • Premade", "", "Forte e direto"),
            ElevenLabsVoice("AZnzlk1XvdvUeBnXmlld", "Domi", "Grátis • Premade", "", "Enérgica"),
            ElevenLabsVoice("MF3mGyEYCl7XYWbV9V6O", "Elli", "Grátis • Premade", "", "Amigável"),
            ElevenLabsVoice("VR6AewLTigWG4xSOukaG", "Arnold", "Grátis • Premade", "", "Épica e firme"),
            ElevenLabsVoice("yoZ06aMxZJJ28mfd3POQ", "Sam", "Grátis • Premade", "", "Equilibrada")
        )
    }
}
