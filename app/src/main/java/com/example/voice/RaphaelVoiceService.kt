package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.isFirebaseReady
import com.example.config.KeylessVoiceEngine
import com.example.config.RaphaelConfig
import com.example.config.RaphaelSettings
import com.example.config.VoiceCaptureMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.sqrt

enum class HologramPhase {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    SUSPENDED
}

data class VoiceEngineState(
    val phase: HologramPhase = HologramPhase.IDLE,
    val isServiceRunning: Boolean = false,
    val isMicrophoneActive: Boolean = false,
    val isLockscreenWakeHeld: Boolean = false,
    val usingIndependentAudioCore: Boolean = true,
    val usingVoskOffline: Boolean = false,
    val wakeWordActive: Boolean = false,
    val audioLevel: Float = 0f,
    val partialTranscript: String = "",
    val statusExplanation: String = "Núcleo vocal independente pronto. Toque no holograma ou fale."
)

data class RecognizedCommandEvent(
    val text: String,
    val fromWakeWord: Boolean
)

data class RecognizedAudioEvent(
    val wavBytes: ByteArray,
    val directPushToTalk: Boolean,
    val durationMs: Long
)

object RaphaelVoiceBus {
    private val _state = MutableStateFlow(VoiceEngineState())
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private val _recognizedCommands = MutableSharedFlow<RecognizedCommandEvent>(extraBufferCapacity = 8)
    val recognizedCommands: SharedFlow<RecognizedCommandEvent> = _recognizedCommands.asSharedFlow()

    private val _recognizedAudio = MutableSharedFlow<RecognizedAudioEvent>(extraBufferCapacity = 8)
    val recognizedAudio: SharedFlow<RecognizedAudioEvent> = _recognizedAudio.asSharedFlow()

    fun update(transform: (VoiceEngineState) -> VoiceEngineState) {
        _state.value = transform(_state.value)
    }

    fun setProcessing(active: Boolean) {
        _state.value = if (active) {
            _state.value.copy(
                phase = HologramPhase.PROCESSING,
                statusExplanation = "Cérebro Central a processar instrução..."
            )
        } else {
            val currentPhase = _state.value.phase
            if (currentPhase == HologramPhase.SPEAKING) {
                _state.value
            } else {
                val nextPhase = if (_state.value.isMicrophoneActive) HologramPhase.LISTENING else HologramPhase.IDLE
                _state.value.copy(
                    phase = nextPhase,
                    statusExplanation = if (nextPhase == HologramPhase.LISTENING) {
                        "Escuta contínua independente ativa (ecrã ligado ou bloqueado)."
                    } else {
                        "Núcleo vocal pronto."
                    }
                )
            }
        }
    }

    @Volatile
    private var lastEmittedNormalized: String = ""
    @Volatile
    private var lastEmittedAtMs: Long = 0L
    private const val COMMAND_DEDUP_WINDOW_MS = 2800L

    fun emitCommand(event: RecognizedCommandEvent) {
        val norm = event.text.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        if (norm.isBlank()) return
        val now = System.currentTimeMillis()
        synchronized(this) {
            if (_state.value.phase == HologramPhase.SPEAKING) return
            if (norm == lastEmittedNormalized && (now - lastEmittedAtMs) < COMMAND_DEDUP_WINDOW_MS) {
                return
            }
            lastEmittedNormalized = norm
            lastEmittedAtMs = now
        }
        _recognizedCommands.tryEmit(event)
    }

    fun emitAudio(event: RecognizedAudioEvent) {
        if (_state.value.phase == HologramPhase.SPEAKING) return
        _recognizedAudio.tryEmit(event)
    }
}

class RaphaelVoiceService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val CHANNEL_VOICE_ID = "raphael_voice_channel"
        const val NOTIFICATION_ID = 1988
        const val ACTION_START_CONTINUOUS = "com.example.voice.START_CONTINUOUS"
        const val ACTION_LISTEN_ONCE = "com.example.voice.LISTEN_ONCE"
        const val ACTION_STOP_LISTENING = "com.example.voice.STOP_LISTENING"
        const val ACTION_SPEAK = "com.example.voice.SPEAK"
        const val ACTION_STOP_SPEAKING = "com.example.voice.STOP_SPEAKING"
        const val EXTRA_SPEAK_TEXT = "extra_speak_text"

        fun startContinuous(context: Context) {
            val intent = Intent(context, RaphaelVoiceService::class.java).apply {
                action = ACTION_START_CONTINUOUS
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun listenOnceDirect(context: Context) {
            val intent = Intent(context, RaphaelVoiceService::class.java).apply {
                action = ACTION_LISTEN_ONCE
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stopListening(context: Context) {
            val intent = Intent(context, RaphaelVoiceService::class.java).apply {
                action = ACTION_STOP_LISTENING
            }
            runCatching { context.startService(intent) }
        }

        fun speak(context: Context, text: String) {
            val intent = Intent(context, RaphaelVoiceService::class.java).apply {
                action = ACTION_SPEAK
                putExtra(EXTRA_SPEAK_TEXT, text)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun interruptSpeech(context: Context) {
            val intent = Intent(context, RaphaelVoiceService::class.java).apply {
                action = ACTION_STOP_SPEAKING
            }
            runCatching { context.startService(intent) }
        }

        fun openAndroidTtsSettings(context: Context) {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }

        fun openInstallTtsVoiceData(context: Context) {
            val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                openAndroidTtsSettings(context)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var config: RaphaelConfig

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsTriedGoogleFallback = false
    private var pendingSpeakText: String? = null
    private var robotPlayer: MediaPlayer? = null
    private var dspWatchdogJob: Job? = null
    private var speechWatchdogJob: Job? = null
    private var startEnginesJob: Job? = null
    private val pendingRobotFiles = ConcurrentHashMap<String, Pair<File, String>>()
    private val ttsHttpClient = OkHttpClient.Builder()
        .connectTimeout(2200, TimeUnit.MILLISECONDS)
        .readTimeout(3000, TimeUnit.MILLISECONDS)
        .writeTimeout(2500, TimeUnit.MILLISECONDS)
        .build()
    @Volatile
    private var cloudTtsBackoffUntilMs: Long = 0L
    @Volatile
    private var isSpeakingNow = false
    @Volatile
    private var lastUtteranceId: String? = null
    @Volatile
    private var lastVoskNormalized: String = ""
    @Volatile
    private var lastVoskAtMs: Long = 0L
    @Volatile
    private var lastRecognizerNormalized: String = ""
    @Volatile
    private var lastRecognizerAtMs: Long = 0L

    private var wakeLock: PowerManager.WakeLock? = null
    private var speechRecognizer: SpeechRecognizer? = null
    @Volatile
    private var continuousMode = true
    @Volatile
    private var userPausedListening = false
    private var directPushToTalk = false
    private var isRecognizerActive = false
    @Volatile
    private var cachedWakeWordEnabled = false
    private var audioMonitorJob: Job? = null
    private var voskJob: Job? = null

    private val pendingRestartRunnable = Runnable {
        if (continuousMode && !userPausedListening && !isSpeakingNow) {
            startVoiceEngines(forceRestart = false)
        }
    }

    private fun scheduleMicRestart(delayMs: Long = 450L) {
        mainHandler.removeCallbacks(pendingRestartRunnable)
        if (continuousMode && !userPausedListening && !isSpeakingNow) {
            mainHandler.postDelayed(pendingRestartRunnable, delayMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        config = RaphaelConfig(applicationContext)
        VoskOfflineSpeechManager.refreshInstalled(applicationContext)
        ensureChannel()
        tts = TextToSpeech(applicationContext, this)
        RaphaelVoiceBus.update { it.copy(isServiceRunning = true) }
        serviceScope.launch {
            val s = config.currentSettings()
            continuousMode = s.continuousListening
            cachedWakeWordEnabled = s.wakeWordEnabled
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground("Microfone sempre ativo")
        when (intent?.action) {
            ACTION_START_CONTINUOUS -> {
                userPausedListening = false
                continuousMode = true
                directPushToTalk = false
                acquireLockscreenWakeLock()
                if (!isSpeakingNow) {
                    startVoiceEngines(forceRestart = false)
                }
            }
            ACTION_LISTEN_ONCE -> {
                userPausedListening = false
                directPushToTalk = true
                stopSpeakingInternal()
                serviceScope.launch {
                    val keepAlwaysOn = config.currentSettings().continuousListening
                    continuousMode = keepAlwaysOn
                    if (keepAlwaysOn) acquireLockscreenWakeLock()
                    startVoiceEngines(forceRestart = true)
                }
            }
            ACTION_STOP_LISTENING -> {
                userPausedListening = true
                continuousMode = false
                directPushToTalk = false
                releaseLockscreenWakeLock()
                stopVoiceEngines("Escuta pausada pelo utilizador.")
            }
            ACTION_SPEAK -> {
                val text = intent.getStringExtra(EXTRA_SPEAK_TEXT).orEmpty()
                if (text.isNotBlank()) speakInternal(text)
            }
            ACTION_STOP_SPEAKING -> {
                stopSpeakingInternal()
                if (continuousMode && !userPausedListening) scheduleMicRestart(300L)
            }
            null -> {
                // Service restarted by Android (START_STICKY): restore continuous listening if enabled
                serviceScope.launch {
                    val s = config.currentSettings()
                    if (s.continuousListening && !userPausedListening) {
                        continuousMode = true
                        acquireLockscreenWakeLock()
                        if (!isSpeakingNow) startVoiceEngines(forceRestart = false)
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (continuousMode && !userPausedListening) {
            scheduleMicRestart(1000L)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        releaseLockscreenWakeLock()
        stopVoiceEngines("Serviço vocal encerrado.")
        releaseRobotPlayer()
        VoskOfflineSpeechManager.releaseModel()
        runCatching { File(cacheDir, "tts").deleteRecursively() }
        tts?.stop()
        tts?.shutdown()
        serviceScope.cancel()
        RaphaelVoiceBus.update {
            it.copy(
                isServiceRunning = false,
                isMicrophoneActive = false,
                isLockscreenWakeHeld = false,
                usingVoskOffline = false,
                phase = HologramPhase.IDLE
            )
        }
        super.onDestroy()
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireLockscreenWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RaphaelAI::ContinuousVoiceWakeLock").apply {
                setReferenceCounted(false)
                acquire()
            }
            RaphaelVoiceBus.update { it.copy(isLockscreenWakeHeld = true) }
        }
    }

    private fun releaseLockscreenWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        RaphaelVoiceBus.update { it.copy(isLockscreenWakeHeld = false) }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeakingNow = true
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.SPEAKING,
                            statusExplanation = "RAPHAEL a responder por voz..."
                        )
                    }
                }

                override fun onDone(utteranceId: String?) {
                    val robotEntry = if (utteranceId != null) pendingRobotFiles.remove(utteranceId) else null
                    if (robotEntry != null) {
                        val (rawFile, fallbackText) = robotEntry
                        playProcessedRoboticWav(utteranceId!!, rawFile, fallbackText)
                        return
                    }
                    if (utteranceId != null && utteranceId != lastUtteranceId) return
                    mainHandler.post { finishSpeakingAndResume() }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    handleTtsError(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    handleTtsError(utteranceId)
                }
            })

            // Inspect offline Portuguese TTS availability for the 3-pillar Offline screen
            runCatching {
                val offlinePtVoices = tts?.voices?.filter { v ->
                    v.locale.language.equals("pt", ignoreCase = true) && !v.isNetworkConnectionRequired
                }.orEmpty()
                if (offlinePtVoices.isNotEmpty()) {
                    VoskOfflineSpeechManager.updateOfflineTtsStatus(
                        true,
                        "Voz offline PT pronta (${offlinePtVoices.size} voz(es) instalada(s) neste telemóvel)."
                    )
                } else {
                    VoskOfflineSpeechManager.updateOfflineTtsStatus(
                        false,
                        "Nenhuma voz PT offline encontrada. Toque em 'Instalar Voz PT Offline' abaixo."
                    )
                }
            }

            val queued = pendingSpeakText
            if (!queued.isNullOrBlank()) {
                pendingSpeakText = null
                speakInternal(queued)
            }
        } else if (!ttsTriedGoogleFallback) {
            ttsTriedGoogleFallback = true
            runCatching {
                tts?.shutdown()
                tts = TextToSpeech(applicationContext, this, "com.google.android.tts")
            }.onFailure {
                ttsReady = false
                RaphaelVoiceBus.update {
                    it.copy(statusExplanation = "Instale ou ative o Motor de Voz do Google para ouvir respostas.")
                }
            }
        } else {
            ttsReady = false
            RaphaelVoiceBus.update {
                it.copy(statusExplanation = "Motor de voz indisponível neste dispositivo. Ative TTS nas Definições Android.")
            }
        }
    }

    private fun handleTtsError(utteranceId: String?) {
        val robotEntry = if (utteranceId != null) pendingRobotFiles.remove(utteranceId) else null
        if (robotEntry != null) {
            val (rawFile, fallbackText) = robotEntry
            runCatching { rawFile.delete() }
            mainHandler.post { speakPlainFallbackRobotic(fallbackText) }
            return
        }
        if (utteranceId != null && utteranceId != lastUtteranceId) return
        mainHandler.post {
            speechWatchdogJob?.cancel()
            isSpeakingNow = false
            if (continuousMode && !userPausedListening) {
                scheduleMicRestart(450L)
            } else {
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.IDLE,
                        statusExplanation = "Falha pontual na síntese vocal."
                    )
                }
            }
        }
    }

    private fun finishSpeakingAndResume() {
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        isSpeakingNow = false
        if (continuousMode && !userPausedListening) {
            scheduleMicRestart(450L)
        } else {
            RaphaelVoiceBus.update {
                it.copy(
                    phase = HologramPhase.IDLE,
                    statusExplanation = "Resposta concluída."
                )
            }
        }
    }

    private fun releaseRobotPlayer() {
        runCatching {
            robotPlayer?.stop()
            robotPlayer?.release()
        }
        robotPlayer = null
    }

    private fun playProcessedRoboticWav(uttId: String, rawFile: File, fallbackText: String) {
        if (uttId != lastUtteranceId) {
            runCatching { rawFile.delete() }
            return
        }
        serviceScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ttsDir = File(cacheDir, "tts").apply { mkdirs() }
            val robotFile = File(ttsDir, "robot_${System.currentTimeMillis()}.wav")
            val ok = RoboticAudioProcessor.applyRoboticEffect(rawFile, robotFile)
            runCatching { rawFile.delete() }

            if (!ok || uttId != lastUtteranceId) {
                runCatching { robotFile.delete() }
                mainHandler.post {
                    if (uttId == lastUtteranceId) {
                        speakPlainFallbackRobotic(fallbackText)
                    }
                }
                return@launch
            }

            mainHandler.post {
                if (uttId != lastUtteranceId) {
                    runCatching { robotFile.delete() }
                    return@post
                }
                runCatching {
                    releaseRobotPlayer()
                    robotPlayer = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(robotFile.absolutePath)
                        setOnCompletionListener { mp ->
                            runCatching { mp.release() }
                            if (robotPlayer === mp) robotPlayer = null
                            runCatching { robotFile.delete() }
                            if (uttId == lastUtteranceId) {
                                finishSpeakingAndResume()
                            }
                        }
                        setOnErrorListener { mp, _, _ ->
                            runCatching { mp.release() }
                            if (robotPlayer === mp) robotPlayer = null
                            runCatching { robotFile.delete() }
                            if (uttId == lastUtteranceId) {
                                speakPlainFallbackRobotic(fallbackText)
                            }
                            true
                        }
                        prepare()
                        start()
                    }
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.SPEAKING,
                            statusExplanation = "RAPHAEL (voz robótica) a responder..."
                        )
                    }
                }.onFailure {
                    runCatching { robotFile.delete() }
                    speakPlainFallbackRobotic(fallbackText)
                }
            }
        }
    }

    private fun speakPlainFallbackRobotic(text: String, pitch: Float = 0.72f, rate: Float = 1.02f) {
        val uttId = "raphael_fb_${System.currentTimeMillis()}"
        lastUtteranceId = uttId
        val chunks = prepareSpeechChunks(text)
        if (chunks.isEmpty()) {
            finishSpeakingAndResume()
            return
        }
        tts?.setPitch(pitch.coerceIn(0.5f, 1.4f))
        tts?.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f) }
        var anyQueued = false
        chunks.forEachIndexed { idx, chunk ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val id = if (idx == chunks.lastIndex) uttId else "${uttId}_$idx"
            val res = tts?.speak(chunk, mode, params, id) ?: TextToSpeech.ERROR
            if (res == TextToSpeech.SUCCESS) anyQueued = true
        }
        if (!anyQueued) {
            finishSpeakingAndResume()
        }
    }

    private suspend fun tryPlayNeuralTts(rawText: String, settings: RaphaelSettings, uttId: String): Boolean {
        val endpoint = settings.ttsApiEndpoint.trim()
        val apiKey = settings.ttsApiKey.trim()
        if (!settings.neuralTtsEnabled || !endpoint.startsWith("https://")) return false

        val audioFile = withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("model", settings.ttsModel.trim().ifBlank { "tts-1" })
                    put("input", rawText.take(600))
                    if (settings.ttsVoiceId.isNotBlank()) put("voice", settings.ttsVoiceId.trim())
                }.toString()
                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                if (apiKey.isNotBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $apiKey")
                }
                ttsHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val bytes = resp.body?.bytes()
                    val ct = resp.header("Content-Type").orEmpty()
                    if (!resp.isSuccessful || bytes == null || bytes.size < 256) return@runCatching null
                    val ext = when {
                        ct.contains("wav") -> "wav"
                        ct.contains("ogg") -> "ogg"
                        else -> "mp3"
                    }
                    val dir = File(cacheDir, "tts").apply { mkdirs() }
                    val file = File(dir, "neural_${System.currentTimeMillis()}.$ext")
                    FileOutputStream(file).use { it.write(bytes) }
                    file
                }
            }.getOrNull()
        } ?: return false

        if (uttId != lastUtteranceId) {
            runCatching { audioFile.delete() }
            return true
        }

        return runCatching {
            releaseRobotPlayer()
            robotPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioFile.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (robotPlayer === mp) robotPlayer = null
                    runCatching { audioFile.delete() }
                    if (uttId == lastUtteranceId) finishSpeakingAndResume()
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (robotPlayer === mp) robotPlayer = null
                    runCatching { audioFile.delete() }
                    if (uttId == lastUtteranceId) {
                        speakPlainFallbackRobotic(rawText, settings.voicePitch, settings.voiceRate)
                    }
                    true
                }
                prepare()
                start()
            }
            RaphaelVoiceBus.update {
                it.copy(
                    phase = HologramPhase.SPEAKING,
                    statusExplanation = "RAPHAEL (voz neural JARVIS) a falar..."
                )
            }
            true
        }.getOrElse {
            runCatching { audioFile.delete() }
            false
        }
    }

    private fun speakInternal(rawText: String) {
        isSpeakingNow = true
        mainHandler.removeCallbacks(pendingRestartRunnable)
        dspWatchdogJob?.cancel()
        speechWatchdogJob?.cancel()
        pauseAllAudioCaptureForSpeech()

        // Safety watchdog: never let a dropped TTS/MediaPlayer callback freeze the mic forever
        val estimatedMs = (rawText.length * 65L).coerceIn(8_000L, 45_000L)
        speechWatchdogJob = serviceScope.launch {
            delay(estimatedMs)
            if (isSpeakingNow) {
                isSpeakingNow = false
                if (continuousMode && !userPausedListening) {
                    scheduleMicRestart(350L)
                }
            }
        }

        serviceScope.launch {
            val settings = config.currentSettings()
            continuousMode = settings.continuousListening && !userPausedListening
            if (!settings.voiceOutputEnabled) {
                speechWatchdogJob?.cancel()
                isSpeakingNow = false
                if (continuousMode && !userPausedListening) scheduleMicRestart(300L)
                return@launch
            }

            val cleanSpeechText = prepareSpeechChunks(rawText).joinToString(" ")
            if (cleanSpeechText.isBlank()) {
                speechWatchdogJob?.cancel()
                isSpeakingNow = false
                if (continuousMode && !userPausedListening) scheduleMicRestart(300L)
                return@launch
            }

            // 1. Fast cloud TTS with 60s circuit breaker: tries selected engine ONCE (max ~3s);
            //    if slow/unreachable, falls back INSTANTLY to local Android TTS with zero multi-host stalling!
            val selectedEngine = settings.keylessVoiceEngine
            val now = System.currentTimeMillis()
            val cloudAllowed = !settings.offlineAiMode &&
                selectedEngine != KeylessVoiceEngine.ANDROID_LOCAL &&
                isNetworkAvailable() &&
                (now >= cloudTtsBackoffUntilMs ||
                    selectedEngine == KeylessVoiceEngine.ELEVENLABS ||
                    selectedEngine == KeylessVoiceEngine.EDGE_TTS_SERVER)

            if (cloudAllowed) {
                val cloudId = "raphael_cloud_${System.currentTimeMillis()}"
                lastUtteranceId = cloudId
                val ok = when (selectedEngine) {
                    KeylessVoiceEngine.ELEVENLABS -> tryPlayElevenLabs(cleanSpeechText, settings, cloudId)
                    KeylessVoiceEngine.EDGE_TTS_SERVER -> tryPlayNeuralTts(cleanSpeechText, settings.copy(neuralTtsEnabled = true), cloudId)
                    else -> tryPlayKeylessCloudVoice(cleanSpeechText, selectedEngine, cloudId, settings)
                }
                if (ok) return@launch
                // Trip circuit breaker for 60s so next replies speak instantaneously via local TTS
                if (selectedEngine != KeylessVoiceEngine.ELEVENLABS && selectedEngine != KeylessVoiceEngine.EDGE_TTS_SERVER) {
                    cloudTtsBackoffUntilMs = System.currentTimeMillis() + 60_000L
                }
            }

            if (!ttsReady) {
                pendingSpeakText = rawText
                if (!ttsTriedGoogleFallback) {
                    ttsTriedGoogleFallback = true
                    runCatching {
                        tts?.shutdown()
                        tts = TextToSpeech(applicationContext, this@RaphaelVoiceService, "com.google.android.tts")
                    }
                }
                return@launch
            }

            val preferredLocale = when (settings.languageTag) {
                "pt-BR" -> Locale("pt", "BR")
                "en-US" -> Locale.US
                "es-ES" -> Locale("es", "ES")
                else -> Locale("pt", "PT")
            }
            applyBestAvailableTtsLocale(preferredLocale)
            val pitch = settings.voicePitch.coerceIn(0.6f, 1.3f)
            val rate = settings.voiceRate.coerceIn(0.7f, 1.6f)
            tts?.setPitch(pitch)
            tts?.setSpeechRate(rate)

            val chunks = prepareSpeechChunks(rawText)
            if (chunks.isEmpty()) {
                speechWatchdogJob?.cancel()
                isSpeakingNow = false
                if (continuousMode && !userPausedListening) scheduleMicRestart(300L)
                return@launch
            }

            // 2. Opt-in experimental robotic DSP WAV path WITH strict 3.5s safety timeout!
            if (settings.roboticVoiceEnabled) {
                val combined = chunks.joinToString(" ").take(650)
                val ttsDir = File(cacheDir, "tts").apply { mkdirs() }
                val rawFile = File(ttsDir, "raw_${System.currentTimeMillis()}.wav")
                val uttId = "raphael_robot_${System.currentTimeMillis()}"
                lastUtteranceId = uttId
                pendingRobotFiles[uttId] = rawFile to combined
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.SPEAKING,
                        statusExplanation = "A aplicar filtro DSP metálico..."
                    )
                }
                val synthParams = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                }
                val res = runCatching {
                    tts?.synthesizeToFile(combined, synthParams, rawFile, uttId) ?: TextToSpeech.ERROR
                }.getOrDefault(TextToSpeech.ERROR)
                if (res != TextToSpeech.SUCCESS) {
                    pendingRobotFiles.remove(uttId)
                    runCatching { rawFile.delete() }
                    speakPlainFallbackRobotic(combined, pitch, rate)
                    return@launch
                }
                // Watchdog: on 32-bit Android some TTS engines hang silently on synthesizeToFile
                dspWatchdogJob = serviceScope.launch {
                    delay(3500L)
                    val stuck = pendingRobotFiles.remove(uttId)
                    if (stuck != null && lastUtteranceId == uttId) {
                        runCatching { stuck.first.delete() }
                        speakPlainFallbackRobotic(stuck.second, pitch, rate)
                    }
                }
                return@launch
            }

            // 3. INSTANT DEFAULT PATH: direct tts.speak() with deep crisp JARVIS pitch & zero delay!
            val baseId = System.currentTimeMillis()
            lastUtteranceId = "raphael_${baseId}_${chunks.lastIndex}"
            RaphaelVoiceBus.update {
                it.copy(
                    phase = HologramPhase.SPEAKING,
                    statusExplanation = "RAPHAEL a responder por voz..."
                )
            }

            val speakParams = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }

            var failed = false
            chunks.forEachIndexed { idx, chunk ->
                val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val uttId = "raphael_${baseId}_$idx"
                val res = tts?.speak(chunk, queueMode, speakParams, uttId) ?: TextToSpeech.ERROR
                if (res == TextToSpeech.ERROR) {
                    failed = true
                }
            }

            if (failed) {
                isSpeakingNow = false
                if (continuousMode) {
                    startVoiceEngines(forceRestart = true)
                } else {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.IDLE,
                            statusExplanation = "Motor de voz indisponível. Abra 'Definições de Voz Android' na aba IAs."
                        )
                    }
                }
            }
        }
    }

    private suspend fun tryPlayElevenLabs(
        text: String,
        settings: RaphaelSettings,
        uttId: String
    ): Boolean {
        val apiKey = settings.elevenLabsApiKey.trim()
        val voiceId = settings.elevenLabsVoiceId.trim().ifBlank { "pNInz6obpgDQGcFmaJgB" }
        if (apiKey.isEmpty()) return false
        val snippet = text.take(450).trim()
        if (snippet.isBlank()) return false

        val audioFile = withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("text", snippet)
                    put("model_id", "eleven_multilingual_v2")
                }.toString()
                val req = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                    .addHeader("xi-api-key", apiKey)
                    .addHeader("Accept", "audio/mpeg")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                ttsHttpClient.newCall(req).execute().use { resp ->
                    val bytes = resp.body?.bytes()
                    if (!resp.isSuccessful || bytes == null || bytes.size < 512) return@runCatching null
                    val dir = File(cacheDir, "tts").apply { mkdirs() }
                    val file = File(dir, "eleven_${System.currentTimeMillis()}.mp3")
                    FileOutputStream(file).use { it.write(bytes) }
                    file
                }
            }.getOrNull()
        } ?: return false

        if (uttId != lastUtteranceId) {
            runCatching { audioFile.delete() }
            return true
        }

        return runCatching {
            releaseRobotPlayer()
            robotPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioFile.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (robotPlayer === mp) robotPlayer = null
                    runCatching { audioFile.delete() }
                    if (uttId == lastUtteranceId) finishSpeakingAndResume()
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (robotPlayer === mp) robotPlayer = null
                    runCatching { audioFile.delete() }
                    if (uttId == lastUtteranceId) {
                        speakPlainFallbackRobotic(snippet, settings.voicePitch, settings.voiceRate)
                    }
                    true
                }
                prepare()
                start()
            }
            RaphaelVoiceBus.update {
                it.copy(phase = HologramPhase.SPEAKING, statusExplanation = "RAPHAEL a falar (ElevenLabs)...")
            }
            true
        }.getOrElse {
            runCatching { audioFile.delete() }
            false
        }
    }

    private suspend fun tryPlayKeylessCloudVoice(
        text: String,
        engineOption: KeylessVoiceEngine,
        uttId: String,
        settings: RaphaelSettings
    ): Boolean {
        val snippet = text.take(240).trim()
        if (snippet.isBlank()) return false

        val encoded = runCatching { URLEncoder.encode(snippet, "UTF-8") }.getOrNull() ?: return false
        val url = when (engineOption) {
            KeylessVoiceEngine.STREAMELEMENTS_PT_PT ->
                "https://api.streamelements.com/kappa/v2/speech?voice=Cristiano&text=$encoded"
            KeylessVoiceEngine.STREAMELEMENTS_PT_BR ->
                "https://api.streamelements.com/kappa/v2/speech?voice=Ricardo&text=$encoded"
            KeylessVoiceEngine.STREAMELEMENTS_VITORIA ->
                "https://api.streamelements.com/kappa/v2/speech?voice=Vitoria&text=$encoded"
            KeylessVoiceEngine.GOOGLE_TRANSLATE_TTS -> {
                val tl = if (settings.languageTag == "pt-PT") "pt-PT" else "pt-BR"
                "https://translate.google.com/translate_tts?ie=UTF-8&q=$encoded&tl=$tl&client=tw-ob"
            }
            else -> return false
        }

        val audioFile = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36")
                    .get()
                    .build()
                ttsHttpClient.newCall(req).execute().use { resp ->
                    val bytes = resp.body?.bytes()
                    val ct = resp.header("Content-Type").orEmpty()
                    if (!resp.isSuccessful || bytes == null || bytes.size < 512) return@runCatching null
                    if (!ct.contains("audio") && !ct.contains("mpeg") && !ct.contains("octet-stream")) return@runCatching null
                    val dir = File(cacheDir, "tts").apply { mkdirs() }
                    val file = File(dir, "keyless_${System.currentTimeMillis()}.mp3")
                    FileOutputStream(file).use { it.write(bytes) }
                    file
                }
            }.getOrNull()
        } ?: return false

        if (uttId != lastUtteranceId) {
            runCatching { audioFile.delete() }
            return true
        }

        return runCatching {
            releaseRobotPlayer()
            robotPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioFile.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (robotPlayer === mp) robotPlayer = null
                    runCatching { audioFile.delete() }
                    if (uttId == lastUtteranceId) finishSpeakingAndResume()
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (robotPlayer === mp) robotPlayer = null
                    runCatching { audioFile.delete() }
                    if (uttId == lastUtteranceId) {
                        speakPlainFallbackRobotic(snippet, settings.voicePitch, settings.voiceRate)
                    }
                    true
                }
                prepare()
                start()
            }
            RaphaelVoiceBus.update {
                it.copy(
                    phase = HologramPhase.SPEAKING,
                    statusExplanation = "RAPHAEL a falar (${engineOption.label.substringAfter("• ").substringBefore(" (")})..."
                )
            }
            true
        }.getOrElse {
            runCatching { audioFile.delete() }
            false
        }
    }

    private fun applyBestAvailableTtsLocale(preferred: Locale) {
        val engine = tts ?: return
        val candidates = listOf(
            preferred,
            Locale("pt", "BR"),
            Locale("pt", "PT"),
            Locale("pt"),
            Locale.getDefault()
        )
        for (loc in candidates) {
            val res = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                // Pick the clearest high-quality Portuguese voice available on this phone
                runCatching {
                    val online = isNetworkAvailable()
                    val bestVoice = engine.voices
                        ?.filter { v ->
                            v.locale.language.equals("pt", ignoreCase = true) &&
                                (online || !v.isNetworkConnectionRequired)
                        }
                        ?.maxByOrNull { v ->
                            var score = v.quality
                            if (v.locale.country.equals(preferred.country, ignoreCase = true)) score += 200
                            val name = v.name.lowercase(Locale.ROOT)
                            if ("male" in name || "ptd" in name || "sfs" in name) score += 80
                            if (!v.isNetworkConnectionRequired) score += 40
                            score
                        }
                    if (bestVoice != null) {
                        engine.voice = bestVoice
                    }
                }
                return
            }
        }
    }

    private fun prepareSpeechChunks(rawText: String): List<String> {
        val cleaned = rawText
            .replace(Regex("```[\\s\\S]*?```"), ". Código apresentado no ecrã. ")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[*#_`~>|]"), " ")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isBlank()) return emptyList()

        val maxChunkLen = minOf(260, (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(180))
        val sentences = cleaned.split(Regex("(?<=[.!?;:])\\s+"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        for (sentence in sentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            if (s.length > maxChunkLen) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.setLength(0)
                }
                var start = 0
                while (start < s.length) {
                    var end = (start + maxChunkLen).coerceAtMost(s.length)
                    if (end < s.length) {
                        val lastSpace = s.lastIndexOf(' ', end)
                        if (lastSpace > start + 40) end = lastSpace
                    }
                    chunks.add(s.substring(start, end).trim())
                    start = end
                }
            } else if (current.length + s.length + 1 <= maxChunkLen) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(s)
            } else {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.setLength(0)
                }
                current.append(s)
            }
        }
        if (current.isNotEmpty()) {
            chunks.add(current.toString().trim())
        }
        return chunks
    }

    private fun stopSpeakingInternal() {
        dspWatchdogJob?.cancel()
        dspWatchdogJob = null
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        pendingSpeakText = null
        lastUtteranceId = null
        isSpeakingNow = false
        pendingRobotFiles.values.forEach { (f, _) -> runCatching { f.delete() } }
        pendingRobotFiles.clear()
        releaseRobotPlayer()
        tts?.stop()
        RaphaelVoiceBus.update {
            it.copy(
                phase = if (continuousMode && !userPausedListening) HologramPhase.LISTENING else HologramPhase.IDLE,
                statusExplanation = "Pronto para ouvir."
            )
        }
    }

    private fun startVoiceEngines(forceRestart: Boolean) {
        if (isSpeakingNow || userPausedListening) return
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            RaphaelVoiceBus.update {
                it.copy(
                    phase = HologramPhase.SUSPENDED,
                    isMicrophoneActive = false,
                    statusExplanation = "Permissão de microfone necessária para escuta contínua."
                )
            }
            return
        }

        // Prevent two parallel startVoiceEngines coroutines from spawning duplicate mic readers!
        startEnginesJob?.cancel()
        startEnginesJob = serviceScope.launch {
            val settings = config.currentSettings()
            cachedWakeWordEnabled = settings.wakeWordEnabled
            if (!isActive || isSpeakingNow || userPausedListening) return@launch
            val online = isNetworkAvailable() && !settings.offlineAiMode
            val voskModelId = VoskOfflineSpeechManager.firstAvailableModelId(applicationContext, settings.voskModelId)
            val firebaseReady = isFirebaseReady(applicationContext)
            val recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(this@RaphaelVoiceService)

            val shouldUseVosk = voskModelId != null && (
                settings.offlineAiMode ||
                    !online ||
                    settings.voiceCaptureMode == VoiceCaptureMode.VOSK_OFFLINE
                )
            val preferAudioRecord = !settings.offlineAiMode &&
                settings.voiceCaptureMode == VoiceCaptureMode.INDEPENDENT_AUDIO &&
                firebaseReady && online

            if (shouldUseVosk) {
                stopSystemRecognizerOnly()
                audioMonitorJob?.cancel()
                audioMonitorJob = null
                startVoskOfflineEngine(forceRestart, voskModelId!!)
            } else if (preferAudioRecord) {
                voskJob?.cancel()
                voskJob = null
                stopSystemRecognizerOnly()
                startIndependentContinuousAudioEngine(forceRestart)
            } else if (recognizerAvailable) {
                voskJob?.cancel()
                voskJob = null
                audioMonitorJob?.cancel()
                audioMonitorJob = null
                if (!online && voskModelId == null) {
                    RaphaelVoiceBus.update {
                        it.copy(
                            usingVoskOffline = false,
                            statusExplanation = "Sem internet: baixe a Voz Offline Própria (Vosk ~31 MB) no botão Offline."
                        )
                    }
                }
                startOfflineSystemRecognizerLoop(forceRestart, settings.languageTag, preferOffline = !online)
            } else if (firebaseReady && online) {
                voskJob?.cancel()
                voskJob = null
                stopSystemRecognizerOnly()
                startIndependentContinuousAudioEngine(forceRestart)
            } else {
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.SUSPENDED,
                        isMicrophoneActive = false,
                        usingVoskOffline = false,
                        statusExplanation = "Baixe o motor de Voz Offline Própria (Vosk ~31 MB) no painel Offline para falar sem internet."
                    )
                }
            }
        }
    }

    private fun startIndependentContinuousAudioEngine(forceRestart: Boolean) {
        if (isSpeakingNow) return
        if (forceRestart) {
            audioMonitorJob?.cancel()
            audioMonitorJob = null
        } else if (audioMonitorJob?.isActive == true) {
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val initialStatus = if (directPushToTalk) {
            "Núcleo independente a ouvir — fale agora..."
        } else {
            "Escuta contínua independente ativa (inclusive com ecrã bloqueado)."
        }

        RaphaelVoiceBus.update {
            it.copy(
                phase = HologramPhase.LISTENING,
                isMicrophoneActive = true,
                usingIndependentAudioCore = true,
                partialTranscript = "",
                statusExplanation = initialStatus
            )
        }
        promoteToForeground("Microfone independente ativo (ecrã bloqueado suportado)")

        audioMonitorJob = serviceScope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            val recorder = createBestAudioRecord(sampleRate, minBuf * 3)
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.SUSPENDED,
                        isMicrophoneActive = false,
                        statusExplanation = "O Android suspendeu o acesso ao microfone. Verifique permissões e bateria."
                    )
                }
                recorder?.release()
                return@launch
            }

            val frameSize = 512 // ~32ms at 16kHz
            val frameBuffer = ShortArray(frameSize)
            val preSpeechRing = ArrayDeque<ShortArray>(20)
            val maxPreSpeechFrames = 16 // ~512ms pre-roll
            val speechSamples = ArrayList<Short>(sampleRate * 6)

            var ambientRms = 260.0
            var consecutiveSpeechFrames = 0
            var consecutiveSilenceFrames = 0
            var inSpeech = false
            val maxSpeechSamples = sampleRate * 14 // 14s cap per command

            try {
                recorder.startRecording()
                while (isActive && !isSpeakingNow && (continuousMode || directPushToTalk)) {
                    val read = recorder.read(frameBuffer, 0, frameSize)
                    if (read <= 0) {
                        delay(20)
                        continue
                    }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = frameBuffer[i].toDouble()
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / read)
                    val normalized = (rms / 5500.0).toFloat().coerceIn(0f, 1f)
                    RaphaelVoiceBus.update { it.copy(audioLevel = normalized) }

                    val startThreshold = max(ambientRms * 2.4, 520.0)
                    val keepThreshold = max(ambientRms * 1.55, 360.0)

                    if (!inSpeech) {
                        // Maintain rolling pre-speech buffer & adapt noise floor smoothly
                        val copy = frameBuffer.copyOf(read)
                        if (preSpeechRing.size >= maxPreSpeechFrames) {
                            preSpeechRing.removeFirst()
                        }
                        preSpeechRing.addLast(copy)

                        if (rms > startThreshold) {
                            consecutiveSpeechFrames++
                            if (consecutiveSpeechFrames >= 2) {
                                inSpeech = true
                                consecutiveSilenceFrames = 0
                                speechSamples.clear()
                                while (preSpeechRing.isNotEmpty()) {
                                    val pre = preSpeechRing.removeFirst()
                                    for (s in pre) speechSamples.add(s)
                                }
                                RaphaelVoiceBus.update {
                                    it.copy(partialTranscript = "A captar comando de voz...")
                                }
                            }
                        } else {
                            consecutiveSpeechFrames = 0
                            ambientRms = (ambientRms * 0.94 + rms * 0.06).coerceIn(150.0, 1800.0)
                        }
                    } else {
                        for (i in 0 until read) {
                            speechSamples.add(frameBuffer[i])
                        }
                        if (rms < keepThreshold) {
                            consecutiveSilenceFrames++
                        } else {
                            consecutiveSilenceFrames = 0
                        }

                        val endBySilence = consecutiveSilenceFrames >= 30 // ~960ms silence
                        val endByLength = speechSamples.size >= maxSpeechSamples

                        if (endBySilence || endByLength) {
                            inSpeech = false
                            consecutiveSpeechFrames = 0
                            consecutiveSilenceFrames = 0
                            RaphaelVoiceBus.update { it.copy(partialTranscript = "") }

                            // Require >= 0.45s (7200 samples) to ignore tiny clicks/taps
                            if (speechSamples.size >= 7200) {
                                val pcmArray = ShortArray(speechSamples.size) { idx -> speechSamples[idx] }
                                val wavBytes = encodePcmToWav(pcmArray, sampleRate)
                                val durationMs = (pcmArray.size * 1000L) / sampleRate
                                val wasDirect = directPushToTalk
                                if (wasDirect && !continuousMode) {
                                    directPushToTalk = false
                                }
                                RaphaelVoiceBus.emitAudio(
                                    RecognizedAudioEvent(
                                        wavBytes = wavBytes,
                                        directPushToTalk = wasDirect,
                                        durationMs = durationMs
                                    )
                                )
                                if (!continuousMode) {
                                    break
                                }
                            }
                            speechSamples.clear()
                        }
                    }
                }
            } catch (_: Exception) {
                if (!isSpeakingNow && continuousMode && !userPausedListening) {
                    scheduleMicRestart(2200L)
                } else if (!isSpeakingNow) {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.SUSPENDED,
                            isMicrophoneActive = false,
                            statusExplanation = "Captura independente interrompida temporariamente pelo sistema."
                        )
                    }
                }
            } finally {
                runCatching {
                    recorder.stop()
                    recorder.release()
                }
                if (continuousMode && !userPausedListening && !isSpeakingNow && isActive) {
                    scheduleMicRestart(500L)
                } else if (!continuousMode && !isSpeakingNow) {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.IDLE,
                            isMicrophoneActive = false,
                            audioLevel = 0f,
                            partialTranscript = ""
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createBestAudioRecord(sampleRate: Int, bufferBytes: Int): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.DEFAULT
        )
        for (src in sources) {
            val rec = runCatching {
                AudioRecord(
                    src,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec
            }
            rec?.release()
        }
        return null
    }

    private fun encodePcmToWav(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeStr(s: String) {
            out.write(s.toByteArray(Charsets.US_ASCII))
        }
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLE(totalSize)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1) // PCM format
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2) // byte rate
        writeShortLE(2) // block align
        writeShortLE(16) // bits per sample
        writeStr("data")
        writeIntLE(dataSize)
        for (s in samples) {
            writeShortLE(s.toInt())
        }
        return out.toByteArray()
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun startOfflineSystemRecognizerLoop(
        forceRestart: Boolean,
        languageTag: String,
        preferOffline: Boolean = false
    ) {
        mainHandler.post {
            if (isSpeakingNow) return@post
            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(applicationContext).apply {
                        setRecognitionListener(createOfflineRecognitionListener())
                    }
                }
                if (forceRestart && isRecognizerActive) {
                    runCatching { speechRecognizer?.cancel() }
                    isRecognizerActive = false
                }
                if (isRecognizerActive) return@post

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                    if (preferOffline) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                isRecognizerActive = true
                speechRecognizer?.startListening(intent)
                val modeDesc = if (preferOffline) "Escuta offline ativa (diga Rapha ou Raphael)." else "Escuta ativa online/offline (diga Rapha ou Raphael)."
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.LISTENING,
                        isMicrophoneActive = true,
                        usingIndependentAudioCore = false,
                        statusExplanation = modeDesc
                    )
                }
            } catch (_: Exception) {
                isRecognizerActive = false
                if (isFirebaseReady(applicationContext) && isNetworkAvailable()) {
                    startIndependentContinuousAudioEngine(forceRestart = true)
                } else {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.SUSPENDED,
                            isMicrophoneActive = false,
                            statusExplanation = "Use o botão de Voz Alternativo ou ative o Reconhecimento de Voz Google."
                        )
                    }
                }
            }
        }
    }

    private fun startVoskOfflineEngine(forceRestart: Boolean, modelId: String) {
        if (isSpeakingNow) return
        if (forceRestart) {
            voskJob?.cancel()
            voskJob = null
        } else if (voskJob?.isActive == true) {
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val spec = VoskOfflineSpeechManager.modelSpecFor(modelId)
        RaphaelVoiceBus.update {
            it.copy(
                phase = HologramPhase.LISTENING,
                isMicrophoneActive = true,
                usingIndependentAudioCore = true,
                usingVoskOffline = true,
                partialTranscript = "",
                statusExplanation = "A iniciar voz offline própria (${spec.shortLabel})..."
            )
        }
        promoteToForeground("Voz offline própria (Vosk) ativa")

        voskJob = serviceScope.launch(Dispatchers.IO) {
            val recognizerRes = VoskOfflineSpeechManager.createRecognizerResult(applicationContext, modelId, 16000f)
            val recognizer = recognizerRes.getOrElse { err ->
                val detail = err.localizedMessage ?: "Falha ao carregar o modelo Vosk offline."
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.SUSPENDED,
                        isMicrophoneActive = false,
                        usingVoskOffline = false,
                        statusExplanation = "Erro Vosk: $detail"
                    )
                }
                return@launch
            }

            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                runCatching { recognizer.close() }
                return@launch
            }
            val recorder = createBestAudioRecord(sampleRate, maxOf(minBuf * 2, 8192))
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recognizer.close() }
                recorder?.release()
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.SUSPENDED,
                        isMicrophoneActive = false,
                        usingVoskOffline = false,
                        statusExplanation = "Microfone indisponível no momento. Feche outras apps de áudio."
                    )
                }
                return@launch
            }

            val buffer = ShortArray(2048)
            val byteBuffer = ByteArray(4096)
            val modeText = if (directPushToTalk) {
                "Voz offline Vosk (${spec.shortLabel}) a ouvir — fale agora..."
            } else {
                "Voz offline Vosk (${spec.shortLabel}) ativa — sem internet!"
            }
            RaphaelVoiceBus.update {
                it.copy(
                    phase = HologramPhase.LISTENING,
                    isMicrophoneActive = true,
                    usingVoskOffline = true,
                    statusExplanation = modeText
                )
            }

            try {
                recorder.startRecording()
                while (isActive && !isSpeakingNow && (continuousMode || directPushToTalk)) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read <= 0) {
                        delay(15)
                        continue
                    }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = buffer[i]
                        sumSq += s.toDouble() * s.toDouble()
                        byteBuffer[i * 2] = (s.toInt() and 0xFF).toByte()
                        byteBuffer[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                    }
                    val rms = sqrt(sumSq / read)
                    val level = (rms / 5000.0).toFloat().coerceIn(0f, 1f)
                    RaphaelVoiceBus.update { it.copy(audioLevel = level) }

                    val finalized = recognizer.acceptWaveForm(byteBuffer, read * 2)
                    if (finalized) {
                        val json = runCatching { JSONObject(recognizer.result) }.getOrNull()
                        val spoken = json?.optString("text")?.trim().orEmpty()
                        RaphaelVoiceBus.update { it.copy(partialTranscript = "") }
                        if (spoken.isNotBlank()) {
                            val wasDirect = directPushToTalk
                            directPushToTalk = false
                            val lower = spoken.lowercase(Locale.ROOT)
                            val hasWake = lower.contains("raphael") || lower.contains("rafael") || lower.contains("rapha") || lower.contains("rafa")
                            if (wasDirect || !continuousMode || hasWake || !cachedWakeWordEnabled) {
                                val cleaned = spoken.replace(Regex("(?i)\\b(ei|oi|ola|olá)?\\s*(raphael|rafael|rapha|rafa)\\b[,:\\s]*"), "").trim()
                                val finalText = cleaned.ifBlank { spoken }
                                val normKey = finalText.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
                                val nowMs = System.currentTimeMillis()
                                val isDup = normKey == lastVoskNormalized && (nowMs - lastVoskAtMs) < 2800L
                                if (!isDup && !isSpeakingNow) {
                                    lastVoskNormalized = normKey
                                    lastVoskAtMs = nowMs
                                    RaphaelVoiceBus.emitCommand(RecognizedCommandEvent(finalText, fromWakeWord = hasWake))
                                }
                                if (!continuousMode || userPausedListening) break
                            } else {
                                RaphaelVoiceBus.update {
                                    it.copy(statusExplanation = "Vosk ouviu \"$spoken\" (diga \"Rapha\" ou \"Raphael\").")
                                }
                            }
                        }
                    } else {
                        val pJson = runCatching { JSONObject(recognizer.partialResult) }.getOrNull()
                        val partial = pJson?.optString("partial")?.trim().orEmpty()
                        if (partial.isNotBlank()) {
                            RaphaelVoiceBus.update { it.copy(partialTranscript = partial) }
                        }
                    }
                }
            } catch (_: Exception) {
                if (!isSpeakingNow && continuousMode && !userPausedListening) {
                    scheduleMicRestart(2200L)
                } else if (!isSpeakingNow) {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.SUSPENDED,
                            isMicrophoneActive = false,
                            usingVoskOffline = false,
                            statusExplanation = "Escuta offline interrompida. Toque no holograma para retomar."
                        )
                    }
                }
            } finally {
                runCatching {
                    recorder.stop()
                    recorder.release()
                }
                runCatching { recognizer.close() }
                if (continuousMode && !userPausedListening && !isSpeakingNow && isActive) {
                    scheduleMicRestart(500L)
                } else if (!continuousMode && !isSpeakingNow) {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.IDLE,
                            isMicrophoneActive = false,
                            audioLevel = 0f,
                            partialTranscript = ""
                        )
                    }
                }
            }
        }
    }

    private fun stopSystemRecognizerOnly() {
        mainHandler.post {
            isRecognizerActive = false
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
        }
    }

    private fun pauseAllAudioCaptureForSpeech() {
        startEnginesJob?.cancel()
        startEnginesJob = null
        audioMonitorJob?.cancel()
        audioMonitorJob = null
        voskJob?.cancel()
        voskJob = null
        isRecognizerActive = false
        runCatching { speechRecognizer?.cancel() }
        RaphaelVoiceBus.update { it.copy(isMicrophoneActive = false, audioLevel = 0f, partialTranscript = "") }
    }

    private fun stopVoiceEngines(reason: String) {
        mainHandler.removeCallbacks(pendingRestartRunnable)
        startEnginesJob?.cancel()
        startEnginesJob = null
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        audioMonitorJob?.cancel()
        audioMonitorJob = null
        voskJob?.cancel()
        voskJob = null
        mainHandler.post {
            isRecognizerActive = false
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
            RaphaelVoiceBus.update {
                it.copy(
                    phase = if (isSpeakingNow) HologramPhase.SPEAKING else HologramPhase.IDLE,
                    isMicrophoneActive = false,
                    usingVoskOffline = false,
                    audioLevel = 0f,
                    partialTranscript = "",
                    statusExplanation = reason
                )
            }
            promoteToForeground("Núcleo em espera")
        }
    }

    private fun createOfflineRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() {
            if (isSpeakingNow || tts?.isSpeaking == true) {
                stopSpeakingInternal()
            }
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (!isSpeakingNow) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                RaphaelVoiceBus.update { it.copy(audioLevel = normalized) }
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            isRecognizerActive = false
        }

        override fun onError(error: Int) {
            isRecognizerActive = false
            if (isSpeakingNow) return
            if (continuousMode) {
                val backoffMs = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1400L
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 450L
                    else -> 1100L
                }
                mainHandler.removeCallbacks(pendingRestartRunnable)
                mainHandler.postDelayed(pendingRestartRunnable, backoffMs)
            } else {
                directPushToTalk = false
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Não percebi a fala. Toque no holograma ou use o botão de Voz Alternativo."
                    SpeechRecognizer.ERROR_AUDIO -> "Erro no microfone. Feche outras apps que usem áudio."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem rede para voz online — tente dizer um comando local."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
                    else -> "Pronto para ouvir. Toque para tentar novamente."
                }
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.IDLE,
                        isMicrophoneActive = false,
                        audioLevel = 0f,
                        partialTranscript = "",
                        statusExplanation = msg
                    )
                }
            }
        }

        override fun onResults(results: Bundle?) {
            isRecognizerActive = false
            if (isSpeakingNow) return
            val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
            RaphaelVoiceBus.update { it.copy(partialTranscript = "") }
            if (spoken.isNotBlank()) {
                val wasDirect = directPushToTalk
                directPushToTalk = false
                val lower = spoken.lowercase(Locale.ROOT)
                val hasWake = lower.contains("raphael") || lower.contains("rafael") || lower.contains("rapha") || lower.contains("rafa")
                if (wasDirect || !continuousMode || hasWake || !isWakeWordStrictlyRequired()) {
                    val cleaned = spoken.replace(Regex("(?i)\\b(ei|oi|olá|ola)?\\s*(raphael|rafael|rapha|rafa)\\b[,:\\s]*"), "").trim()
                    val finalText = cleaned.ifBlank { spoken }
                    val normKey = finalText.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
                    val nowMs = System.currentTimeMillis()
                    // Android SpeechRecognizer famously fires onResults twice on several OEM ROMs
                    if (normKey != lastRecognizerNormalized || (nowMs - lastRecognizerAtMs) >= 2800L) {
                        lastRecognizerNormalized = normKey
                        lastRecognizerAtMs = nowMs
                        RaphaelVoiceBus.emitCommand(RecognizedCommandEvent(finalText, fromWakeWord = hasWake))
                    }
                    if (continuousMode && !userPausedListening && !isSpeakingNow) {
                        scheduleMicRestart(700L)
                    }
                } else {
                    RaphaelVoiceBus.update {
                        it.copy(statusExplanation = "Ouvi \"$spoken\" (diga \"Rapha\" ou \"Raphael\").")
                    }
                    scheduleMicRestart(400L)
                }
            } else if (continuousMode && !userPausedListening && !isSpeakingNow) {
                scheduleMicRestart(400L)
            } else {
                directPushToTalk = false
                RaphaelVoiceBus.update {
                    it.copy(phase = HologramPhase.IDLE, isMicrophoneActive = false, audioLevel = 0f)
                }
            }
        }

        private fun isWakeWordStrictlyRequired(): Boolean = cachedWakeWordEnabled

        override fun onPartialResults(partialResults: Bundle?) {
            if (isSpeakingNow) return
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (partial.isNotBlank()) {
                RaphaelVoiceBus.update { it.copy(partialTranscript = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_VOICE_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_VOICE_ID,
                    getString(R.string.voice_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.voice_channel_desc)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun promoteToForeground(statusText: String) {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_VOICE_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("RAPHAEL AI 1988004")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }
}
