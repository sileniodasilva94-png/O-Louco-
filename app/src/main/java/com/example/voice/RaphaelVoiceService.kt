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
import java.util.concurrent.atomic.AtomicLong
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
    val activeEngineName: String = "Nenhum",
    val lastErrorLabel: String = "",
    val lastHeardTranscript: String = "",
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

    @Volatile
    private var isProcessingCommand: Boolean = false
    @Volatile
    private var processingStartedAtMs: Long = 0L
    @Volatile
    private var lastSpeechFinishedAtMs: Long = 0L
    @Volatile
    private var lastSpokenTextNormalized: String = ""
    @Volatile
    private var lastEmittedNormalized: String = ""
    @Volatile
    private var lastEmittedAtMs: Long = 0L

    private const val COMMAND_DEDUP_WINDOW_MS = 5000L
    private const val POST_SPEECH_ECHO_COOLDOWN_MS = 700L
    private const val MAX_PROCESSING_STUCK_MS = 22_000L

    fun normalizeCommandText(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[.,!?;:\"'()\\[\\]{}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun recordSpokenText(rawText: String) {
        lastSpokenTextNormalized = normalizeCommandText(rawText).take(400)
    }

    fun markSpeechFinished() {
        lastSpeechFinishedAtMs = System.currentTimeMillis()
    }

    fun isInEchoCooldown(): Boolean =
        (System.currentTimeMillis() - lastSpeechFinishedAtMs) < POST_SPEECH_ECHO_COOLDOWN_MS

    fun isEchoOfLastSpeech(raw: String): Boolean {
        val norm = normalizeCommandText(raw)
        if (norm.length < 4) return false
        val sinceSpeechMs = System.currentTimeMillis() - lastSpeechFinishedAtMs
        if (sinceSpeechMs > 5000L) return false
        val spoken = lastSpokenTextNormalized
        if (spoken.isBlank()) return false
        if (spoken.contains(norm)) return true
        val words = norm.split(' ').filter { it.length >= 3 }
        if (words.size >= 3) {
            val hits = words.count { spoken.contains(it) }
            if (hits * 100 / words.size >= 75) return true
        }
        return false
    }

    fun resetForDirectMicTap() {
        synchronized(this) {
            isProcessingCommand = false
            processingStartedAtMs = 0L
            lastEmittedNormalized = ""
            lastEmittedAtMs = 0L
        }
        _state.value = _state.value.copy(
            lastErrorLabel = "",
            partialTranscript = ""
        )
    }

    fun speechErrorLabel(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Erro de áudio (mic ocupado por outra app)"
        SpeechRecognizer.ERROR_CLIENT -> "Erro interno do reconhecedor Android"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone recusada"
        SpeechRecognizer.ERROR_NETWORK -> "Sem rede para voz online"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Tempo de rede esgotado"
        SpeechRecognizer.ERROR_NO_MATCH -> "Nenhuma fala reconhecida"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Reconhecedor ocupado"
        SpeechRecognizer.ERROR_SERVER -> "Erro no servidor de voz"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Silêncio detetado"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Idioma não suportado"
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Idioma indisponível offline"
        else -> "Código de voz #$errorCode"
    }

    fun isProcessing(): Boolean {
        if (isProcessingCommand && processingStartedAtMs > 0L &&
            (System.currentTimeMillis() - processingStartedAtMs) > MAX_PROCESSING_STUCK_MS
        ) {
            // Auto-recover so a hung AI/network task can NEVER mute the microphone permanently!
            isProcessingCommand = false
            processingStartedAtMs = 0L
            if (_state.value.phase == HologramPhase.PROCESSING) {
                _state.value = _state.value.copy(
                    phase = if (_state.value.isMicrophoneActive) HologramPhase.LISTENING else HologramPhase.IDLE,
                    statusExplanation = "Pronto para ouvir novamente."
                )
            }
        }
        return isProcessingCommand
    }

    fun setProcessing(active: Boolean) {
        isProcessingCommand = active
        processingStartedAtMs = if (active) System.currentTimeMillis() else 0L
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

    private fun isNearDuplicateLocked(norm: String, now: Long): Boolean {
        val prev = lastEmittedNormalized
        if (prev.isBlank() || (now - lastEmittedAtMs) >= COMMAND_DEDUP_WINDOW_MS) return false
        if (norm == prev) return true
        val shorter = if (norm.length <= prev.length) norm else prev
        val longer = if (norm.length <= prev.length) prev else norm
        if (shorter.length >= 6 && longer.contains(shorter)) {
            if (shorter.length * 100 / longer.length >= 75) return true
        }
        return false
    }

    fun emitCommand(event: RecognizedCommandEvent) {
        val norm = normalizeCommandText(event.text)
        if (norm.isBlank()) return
        val now = System.currentTimeMillis()
        val busy = isProcessing()
        synchronized(this) {
            val phase = _state.value.phase
            if (phase == HologramPhase.SPEAKING || busy) return
            if ((now - lastSpeechFinishedAtMs) < POST_SPEECH_ECHO_COOLDOWN_MS) return
            if (isEchoOfLastSpeech(norm)) return
            if (isNearDuplicateLocked(norm, now)) return
            lastEmittedNormalized = norm
            lastEmittedAtMs = now
        }
        _recognizedCommands.tryEmit(event)
    }

    fun emitAudio(event: RecognizedAudioEvent) {
        val phase = _state.value.phase
        if (phase == HologramPhase.SPEAKING || isProcessingCommand || phase == HologramPhase.PROCESSING) return
        if (isInEchoCooldown()) return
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
        const val ACTION_PAUSE_FOR_DIALOG = "com.example.voice.PAUSE_FOR_DIALOG"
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

        fun pauseTemporarilyForDialog(context: Context) {
            val intent = Intent(context, RaphaelVoiceService::class.java).apply {
                action = ACTION_PAUSE_FOR_DIALOG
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
    private var micKeepAliveJob: Job? = null
    private var startEnginesJob: Job? = null
    private val engineGeneration = AtomicLong(0L)
    @Volatile
    private var lastMicActivityAtMs: Long = 0L
    @Volatile
    private var cachedVoiceLangTag: String = ""
    @Volatile
    private var pausedForDialog: Boolean = false
    private val pendingRobotFiles = ConcurrentHashMap<String, Pair<File, String>>()
    private val ttsHttpClient = OkHttpClient.Builder()
        .connectTimeout(2000, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .writeTimeout(2000, TimeUnit.MILLISECONDS)
        .build()
    @Volatile
    private var cloudTtsBackoffUntilMs: Long = 0L
    @Volatile
    private var isSpeakingNow = false
    @Volatile
    private var lastUtteranceId: String? = null
    @Volatile
    private var activeSpeechSessionId: Long = 0L
    private val speechQueueLock = Any()
    private val pendingSpeechChunks = ArrayDeque<String>()
    @Volatile
    private var currentSpeechPitch: Float = 0.94f
    @Volatile
    private var currentSpeechRate: Float = 1.28f
    @Volatile
    private var pendingCloudRemainder: String = ""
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
    @Volatile
    private var isRecognizerActive = false
    @Volatile
    private var cachedWakeWordEnabled = false
    @Volatile
    private var speechLangFallbackActive = false
    @Volatile
    private var voskFailedThisSession = false
    @Volatile
    private var consecutiveRecognizerErrors = 0
    private var recognizerReadyTimeoutJob: Job? = null
    private var audioMonitorJob: Job? = null
    private var voskJob: Job? = null

    private val pendingRestartRunnable = Runnable {
        if (continuousMode && !userPausedListening && !pausedForDialog && !isSpeakingNow && !RaphaelVoiceBus.isProcessing()) {
            startVoiceEngines(forceRestart = false)
        }
    }

    private fun scheduleMicRestart(delayMs: Long = 450L) {
        mainHandler.removeCallbacks(pendingRestartRunnable)
        if (continuousMode && !userPausedListening && !pausedForDialog && !isSpeakingNow) {
            mainHandler.postDelayed(pendingRestartRunnable, delayMs)
        }
    }

    private fun startMicKeepAliveWatchdog() {
        micKeepAliveJob?.cancel()
        micKeepAliveJob = serviceScope.launch {
            while (isActive) {
                delay(5000L)
                if (!continuousMode || userPausedListening || pausedForDialog || isSpeakingNow || RaphaelVoiceBus.isProcessing()) {
                    continue
                }
                val hasMic = ContextCompat.checkSelfPermission(this@RaphaelVoiceService, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (!hasMic) continue

                val voskAlive = voskJob?.isActive == true
                val audioAlive = audioMonitorJob?.isActive == true
                val recAlive = isRecognizerActive
                val anyEngineActive = voskAlive || audioAlive || recAlive
                val now = System.currentTimeMillis()
                val staleActivity = lastMicActivityAtMs > 0L && (now - lastMicActivityAtMs) > 20_000L

                if (!anyEngineActive || staleActivity) {
                    lastMicActivityAtMs = now
                    startVoiceEngines(forceRestart = staleActivity)
                }
            }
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
        startMicKeepAliveWatchdog()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val initialMicActive = action != ACTION_STOP_LISTENING && action != ACTION_PAUSE_FOR_DIALOG
        val initialStatus = when (action) {
            ACTION_STOP_LISTENING -> "Escuta pausada • toque Ouvir agora"
            ACTION_PAUSE_FOR_DIALOG -> "A ouvir no diálogo de voz..."
            else -> "Microfone sempre ativo"
        }
        promoteToForeground(initialStatus, initialMicActive)
        when (action) {
            ACTION_START_CONTINUOUS -> {
                userPausedListening = false
                pausedForDialog = false
                continuousMode = true
                directPushToTalk = false
                acquireLockscreenWakeLock()
                if (!isSpeakingNow) {
                    val stale = lastMicActivityAtMs > 0L && (System.currentTimeMillis() - lastMicActivityAtMs) > 18_000L
                    startVoiceEngines(forceRestart = stale)
                }
                promoteToForeground("Microfone sempre ativo", isMicActive = true)
            }
            ACTION_LISTEN_ONCE -> {
                userPausedListening = false
                pausedForDialog = false
                directPushToTalk = true
                lastRecognizerNormalized = ""
                lastVoskNormalized = ""
                RaphaelVoiceBus.resetForDirectMicTap()
                stopSpeakingInternal()
                serviceScope.launch {
                    val keepAlwaysOn = config.currentSettings().continuousListening
                    continuousMode = keepAlwaysOn
                    if (keepAlwaysOn) acquireLockscreenWakeLock()
                    startVoiceEngines(forceRestart = true)
                }
                promoteToForeground("Ouvindo seu comando...", isMicActive = true)
            }
            ACTION_PAUSE_FOR_DIALOG -> {
                pausedForDialog = true
                stopVoiceEngines("A ouvir no diálogo de voz...")
                promoteToForeground("A ouvir no diálogo de voz...", isMicActive = false)
            }
            ACTION_STOP_LISTENING -> {
                userPausedListening = true
                pausedForDialog = false
                continuousMode = false
                directPushToTalk = false
                releaseLockscreenWakeLock()
                stopVoiceEngines("Escuta pausada pelo utilizador.")
                promoteToForeground("Escuta pausada • toque Ouvir agora", isMicActive = false)
            }
            ACTION_SPEAK -> {
                pausedForDialog = false
                val text = intent.getStringExtra(EXTRA_SPEAK_TEXT).orEmpty()
                if (text.isNotBlank()) speakInternal(text)
            }
            ACTION_STOP_SPEAKING -> {
                pausedForDialog = false
                stopSpeakingInternal()
                if (continuousMode && !userPausedListening) scheduleMicRestart(350L)
            }
            null -> {
                // Service restarted by Android (START_STICKY): restore continuous listening if enabled
                serviceScope.launch {
                    val s = config.currentSettings()
                    if (s.continuousListening && !userPausedListening && !pausedForDialog) {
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
        engineGeneration.incrementAndGet()
        micKeepAliveJob?.cancel()
        micKeepAliveJob = null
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
                    resetChunkWatchdog()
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
                    mainHandler.post {
                        if (hasMoreSpeechChunks()) {
                            speakNextQueuedChunk()
                        } else {
                            finishSpeakingAndResume()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    handleTtsError(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    handleTtsError(utteranceId)
                }
            })

            // Pre-cache best PT voice ONCE during init so utterances start with zero IPC lag
            serviceScope.launch {
                val langTag = runCatching { config.currentSettings().languageTag }.getOrDefault("pt-PT")
                val preferredLocale = localeForTag(langTag)
                applyBestAvailableTtsLocale(preferredLocale, langTag, force = true)
            }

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

    private fun hasMoreSpeechChunks(): Boolean = synchronized(speechQueueLock) {
        pendingSpeechChunks.isNotEmpty()
    }

    private fun clearSpeechQueue() {
        synchronized(speechQueueLock) {
            pendingSpeechChunks.clear()
        }
        pendingCloudRemainder = ""
    }

    private fun resetChunkWatchdog(timeoutMs: Long = 32_000L) {
        speechWatchdogJob?.cancel()
        val sessionId = activeSpeechSessionId
        speechWatchdogJob = serviceScope.launch {
            delay(timeoutMs)
            if (isSpeakingNow && activeSpeechSessionId == sessionId) {
                if (hasMoreSpeechChunks()) {
                    speakNextQueuedChunk()
                } else {
                    finishSpeakingAndResume()
                }
            }
        }
    }

    private fun speakNextQueuedChunk() {
        val nextChunk = synchronized(speechQueueLock) {
            if (pendingSpeechChunks.isEmpty()) null else pendingSpeechChunks.removeFirst()
        }
        if (nextChunk == null) {
            finishSpeakingAndResume()
            return
        }
        val engine = tts
        if (engine == null || !ttsReady) {
            finishSpeakingAndResume()
            return
        }
        val uttId = "raphael_s${activeSpeechSessionId}_${System.nanoTime()}"
        lastUtteranceId = uttId
        isSpeakingNow = true
        resetChunkWatchdog()
        val speakParams = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val res = runCatching {
            engine.speak(nextChunk, TextToSpeech.QUEUE_FLUSH, speakParams, uttId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (res != TextToSpeech.SUCCESS) {
            // Skip a bad chunk instead of aborting the whole reply
            if (hasMoreSpeechChunks()) {
                mainHandler.postDelayed({ speakNextQueuedChunk() }, 60L)
            } else {
                finishSpeakingAndResume()
            }
        }
    }

    private fun startChunkedLocalSpeech(
        chunks: List<String>,
        pitch: Float,
        rate: Float,
        statusLabel: String = "RAPHAEL a responder por voz..."
    ) {
        if (chunks.isEmpty()) {
            finishSpeakingAndResume()
            return
        }
        activeSpeechSessionId++
        currentSpeechPitch = pitch.coerceIn(0.5f, 1.4f)
        currentSpeechRate = rate.coerceIn(0.6f, 1.8f)
        tts?.setPitch(currentSpeechPitch)
        tts?.setSpeechRate(currentSpeechRate)
        synchronized(speechQueueLock) {
            pendingSpeechChunks.clear()
            chunks.forEach { pendingSpeechChunks.addLast(it) }
        }
        RaphaelVoiceBus.update {
            it.copy(
                phase = HologramPhase.SPEAKING,
                statusExplanation = statusLabel
            )
        }
        speakNextQueuedChunk()
    }

    private fun handleCloudMediaCompleted(uttId: String, settings: RaphaelSettings) {
        if (uttId != lastUtteranceId) return
        val remainder = pendingCloudRemainder.trim()
        pendingCloudRemainder = ""
        if (remainder.isNotBlank() && ttsReady) {
            val remainderChunks = prepareSpeechChunks(remainder)
            if (remainderChunks.isNotEmpty()) {
                mainHandler.post {
                    val preferredLocale = localeForTag(settings.languageTag)
                    applyBestAvailableTtsLocale(preferredLocale, settings.languageTag, force = false)
                    startChunkedLocalSpeech(
                        remainderChunks,
                        settings.voicePitch,
                        settings.voiceRate,
                        "RAPHAEL a continuar leitura..."
                    )
                }
                return
            }
        }
        finishSpeakingAndResume()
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
            // Advance past any failing chunk so the rest of the reply is ALWAYS read!
            if (hasMoreSpeechChunks()) {
                speakNextQueuedChunk()
                return@post
            }
            speechWatchdogJob?.cancel()
            speechWatchdogJob = null
            isSpeakingNow = false
            RaphaelVoiceBus.markSpeechFinished()
            if (continuousMode && !userPausedListening && !pausedForDialog) {
                scheduleMicRestart(1050L)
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
        clearSpeechQueue()
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        isSpeakingNow = false
        RaphaelVoiceBus.markSpeechFinished()
        if (continuousMode && !userPausedListening && !pausedForDialog) {
            scheduleMicRestart(1050L)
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
        val chunks = prepareSpeechChunks(text)
        startChunkedLocalSpeech(chunks, pitch, rate, "RAPHAEL a responder por voz...")
    }

    private suspend fun tryPlayNeuralTts(rawText: String, settings: RaphaelSettings, uttId: String): Boolean {
        val endpoint = settings.ttsApiEndpoint.trim()
        val apiKey = settings.ttsApiKey.trim()
        if (!settings.neuralTtsEnabled || !endpoint.startsWith("https://")) return false
        val maxLen = 600
        val snippet = rawText.take(maxLen).trim()
        pendingCloudRemainder = if (rawText.length > maxLen) rawText.substring(maxLen).trim() else ""

        val audioFile = withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("model", settings.ttsModel.trim().ifBlank { "tts-1" })
                    put("input", snippet)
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
                    if (uttId == lastUtteranceId) handleCloudMediaCompleted(uttId, settings)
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
        clearSpeechQueue()
        activeSpeechSessionId++
        isSpeakingNow = true
        mainHandler.removeCallbacks(pendingRestartRunnable)
        dspWatchdogJob?.cancel()
        speechWatchdogJob?.cancel()
        pauseAllAudioCaptureForSpeech()
        // Per-chunk watchdog starts generously (32s) and resets on EVERY chunk so long replies NEVER stop early!
        resetChunkWatchdog(32_000L)

        serviceScope.launch {
            val settings = config.currentSettings()
            continuousMode = settings.continuousListening && !userPausedListening
            if (!settings.voiceOutputEnabled) {
                speechWatchdogJob?.cancel()
                isSpeakingNow = false
                RaphaelVoiceBus.markSpeechFinished()
                if (continuousMode && !userPausedListening && !pausedForDialog) scheduleMicRestart(300L)
                return@launch
            }

            val chunks = prepareSpeechChunks(rawText)
            val cleanSpeechText = chunks.joinToString(" ")
            if (chunks.isEmpty() || cleanSpeechText.isBlank()) {
                speechWatchdogJob?.cancel()
                isSpeakingNow = false
                RaphaelVoiceBus.markSpeechFinished()
                if (continuousMode && !userPausedListening && !pausedForDialog) scheduleMicRestart(300L)
                return@launch
            }
            RaphaelVoiceBus.recordSpokenText(cleanSpeechText)

            // 1. Skip cloud TTS completely when ANDROID_LOCAL is selected (zero latency!).
            val selectedEngine = settings.keylessVoiceEngine
            val now = System.currentTimeMillis()
            val cloudAllowed = !settings.offlineAiMode &&
                selectedEngine != KeylessVoiceEngine.ANDROID_LOCAL &&
                isNetworkAvailable() &&
                (now >= cloudTtsBackoffUntilMs ||
                    selectedEngine == KeylessVoiceEngine.VOICERSS ||
                    selectedEngine == KeylessVoiceEngine.ELEVENLABS ||
                    selectedEngine == KeylessVoiceEngine.EDGE_TTS_SERVER)

            if (cloudAllowed) {
                val cloudId = "raphael_cloud_${System.currentTimeMillis()}"
                lastUtteranceId = cloudId
                val ok = when (selectedEngine) {
                    KeylessVoiceEngine.VOICERSS -> tryPlayVoiceRss(cleanSpeechText, settings, cloudId)
                    KeylessVoiceEngine.ELEVENLABS -> tryPlayElevenLabs(cleanSpeechText, settings, cloudId)
                    KeylessVoiceEngine.EDGE_TTS_SERVER -> tryPlayNeuralTts(cleanSpeechText, settings.copy(neuralTtsEnabled = true), cloudId)
                    else -> tryPlayKeylessCloudVoice(cleanSpeechText, selectedEngine, cloudId, settings)
                }
                if (ok) return@launch
                if (selectedEngine != KeylessVoiceEngine.VOICERSS &&
                    selectedEngine != KeylessVoiceEngine.ELEVENLABS &&
                    selectedEngine != KeylessVoiceEngine.EDGE_TTS_SERVER) {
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

            val preferredLocale = localeForTag(settings.languageTag)
            applyBestAvailableTtsLocale(preferredLocale, settings.languageTag, force = false)
            val pitch = settings.voicePitch.coerceIn(0.6f, 1.3f)
            val rate = settings.voiceRate.coerceIn(0.7f, 1.85f)
            tts?.setPitch(pitch)
            tts?.setSpeechRate(rate)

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

            // 3. INSTANT SEQUENTIAL PATH: reads EVERY SINGLE CHUNK in full with zero drops & zero early cutoff!
            startChunkedLocalSpeech(
                chunks = chunks,
                pitch = pitch,
                rate = rate,
                statusLabel = "RAPHAEL a responder por voz..."
            )
        }
    }

    private suspend fun tryPlayVoiceRss(
        text: String,
        settings: RaphaelSettings,
        uttId: String
    ): Boolean {
        val apiKey = settings.voiceRssApiKey.trim()
        if (apiKey.isEmpty()) return false
        val maxLen = 360
        val snippet = text.take(maxLen).trim()
        if (snippet.isBlank()) return false
        pendingCloudRemainder = if (text.length > maxLen) text.substring(maxLen).trim() else ""

        val hl = if (settings.languageTag == "pt-BR") "pt-br" else "pt-pt"
        val encoded = runCatching { URLEncoder.encode(snippet, "UTF-8") }.getOrNull() ?: return false
        val speedParam = ((settings.voiceRate - 1.0f) * 8f).toInt().coerceIn(-5, 8)
        val url = "https://api.voicerss.org/?key=${URLEncoder.encode(apiKey, "UTF-8")}&hl=$hl&src=$encoded&c=MP3&f=24khz_16bit_mono&r=$speedParam"

        val audioFile = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .get()
                    .build()
                ttsHttpClient.newCall(req).execute().use { resp ->
                    val bytes = resp.body?.bytes()
                    val ct = resp.header("Content-Type").orEmpty()
                    if (!resp.isSuccessful || bytes == null || bytes.size < 512) return@runCatching null
                    if (ct.contains("text/plain", ignoreCase = true)) return@runCatching null
                    val dir = File(cacheDir, "tts").apply { mkdirs() }
                    val file = File(dir, "voicerss_${System.currentTimeMillis()}.mp3")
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
                    if (uttId == lastUtteranceId) handleCloudMediaCompleted(uttId, settings)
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
                it.copy(phase = HologramPhase.SPEAKING, statusExplanation = "RAPHAEL a falar (VoiceRSS)...")
            }
            true
        }.getOrElse {
            runCatching { audioFile.delete() }
            false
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
        val maxLen = 450
        val snippet = text.take(maxLen).trim()
        if (snippet.isBlank()) return false
        pendingCloudRemainder = if (text.length > maxLen) text.substring(maxLen).trim() else ""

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
                    if (uttId == lastUtteranceId) handleCloudMediaCompleted(uttId, settings)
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
        val maxLen = 240
        val snippet = text.take(maxLen).trim()
        if (snippet.isBlank()) return false
        pendingCloudRemainder = if (text.length > maxLen) text.substring(maxLen).trim() else ""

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
                    if (uttId == lastUtteranceId) handleCloudMediaCompleted(uttId, settings)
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

    private fun localeForTag(languageTag: String): Locale = when (languageTag) {
        "pt-BR" -> Locale("pt", "BR")
        "en-US" -> Locale.US
        "es-ES" -> Locale("es", "ES")
        else -> Locale("pt", "PT")
    }

    private fun applyBestAvailableTtsLocale(preferred: Locale, languageTag: String, force: Boolean = false) {
        val engine = tts ?: return
        if (!force && cachedVoiceLangTag == languageTag) return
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
                // Pick best local Portuguese voice ONCE per language change (no per-utterance Binder IPC stall!)
                runCatching {
                    val bestVoice = engine.voices
                        ?.filter { v ->
                            v.locale.language.equals("pt", ignoreCase = true) &&
                                !v.isNetworkConnectionRequired
                        }
                        ?.maxByOrNull { v ->
                            var score = v.quality
                            if (v.locale.country.equals(preferred.country, ignoreCase = true)) score += 200
                            val name = v.name.lowercase(Locale.ROOT)
                            if ("male" in name || "ptd" in name || "sfs" in name) score += 80
                            score
                        }
                    if (bestVoice != null) {
                        engine.voice = bestVoice
                    }
                }
                cachedVoiceLangTag = languageTag
                return
            }
        }
        cachedVoiceLangTag = languageTag
    }

    private fun prepareSpeechChunks(rawText: String): List<String> {
        val cleaned = rawText
            .replace(Regex("```[\\s\\S]*?```"), ". Código apresentado no ecrã. ")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("\\n+"), ". ")
            .replace(Regex("[•▪◦◆►▸*#_`~>|]"), " ")
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), " ")
            .replace(Regex("\\s*\\.\\s*\\.+"), ". ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isBlank()) return emptyList()

        // Short first chunk (110 chars) lets TTS begin speaking immediately on 32-bit Android
        val firstChunkMax = 110
        val defaultChunkMax = minOf(240, (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(180))
        val sentences = cleaned.split(Regex("(?<=[.!?;:])\\s+"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        fun currentLimit(): Int = if (chunks.isEmpty()) firstChunkMax else defaultChunkMax

        for (sentence in sentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            val limit = currentLimit()
            if (s.length > limit) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.setLength(0)
                }
                var start = 0
                while (start < s.length) {
                    val segLimit = currentLimit()
                    var end = (start + segLimit).coerceAtMost(s.length)
                    if (end < s.length) {
                        val lastSpace = s.lastIndexOf(' ', end)
                        if (lastSpace > start + 35) end = lastSpace
                    }
                    chunks.add(s.substring(start, end).trim())
                    start = end
                }
            } else if (current.length + s.length + 1 <= limit) {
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
        clearSpeechQueue()
        activeSpeechSessionId++
        dspWatchdogJob?.cancel()
        dspWatchdogJob = null
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        pendingSpeakText = null
        lastUtteranceId = null
        isSpeakingNow = false
        RaphaelVoiceBus.markSpeechFinished()
        pendingRobotFiles.values.forEach { (f, _) -> runCatching { f.delete() } }
        pendingRobotFiles.clear()
        releaseRobotPlayer()
        tts?.stop()
        RaphaelVoiceBus.update {
            it.copy(
                phase = if (continuousMode && !userPausedListening && !pausedForDialog) HologramPhase.LISTENING else HologramPhase.IDLE,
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

            val shouldUseVosk = voskModelId != null && !voskFailedThisSession && (
                settings.offlineAiMode ||
                    !online ||
                    settings.voiceCaptureMode == VoiceCaptureMode.VOSK_OFFLINE
                )
            val preferAudioRecord = !settings.offlineAiMode &&
                settings.voiceCaptureMode == VoiceCaptureMode.INDEPENDENT_AUDIO &&
                firebaseReady && online

            if (shouldUseVosk) {
                stopSystemRecognizerSync()
                audioMonitorJob?.cancel()
                audioMonitorJob = null
                delay(150L)
                voskModelId?.let { startVoskOfflineEngine(forceRestart, it) }
            } else if (preferAudioRecord) {
                voskJob?.cancel()
                voskJob = null
                stopSystemRecognizerSync()
                delay(150L)
                startIndependentContinuousAudioEngine(forceRestart)
            } else if (recognizerAvailable) {
                voskJob?.cancel()
                voskJob = null
                audioMonitorJob?.cancel()
                audioMonitorJob = null
                delay(150L)
                val effectiveLang = if (speechLangFallbackActive) "pt-BR" else settings.languageTag
                // Only force offline STT when user explicitly enabled Offline Mode (prevents silent ERROR_NETWORK on Wi-Fi/hotspot!)
                startOfflineSystemRecognizerLoop(forceRestart, effectiveLang, preferOffline = settings.offlineAiMode)
            } else if (firebaseReady && online) {
                voskJob?.cancel()
                voskJob = null
                stopSystemRecognizerSync()
                delay(150L)
                startIndependentContinuousAudioEngine(forceRestart)
            } else {
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.SUSPENDED,
                        isMicrophoneActive = false,
                        usingVoskOffline = false,
                        activeEngineName = "Indisponível",
                        lastErrorLabel = "Nenhum motor de voz pronto",
                        statusExplanation = "Baixe o motor de Voz Offline Própria (Vosk ~31 MB) no painel Offline ou ative o Reconhecimento de Voz do Google."
                    )
                }
            }
        }
    }

    private fun startIndependentContinuousAudioEngine(forceRestart: Boolean) {
        if (isSpeakingNow || userPausedListening || pausedForDialog) return
        if (forceRestart) {
            engineGeneration.incrementAndGet()
            audioMonitorJob?.cancel()
            audioMonitorJob = null
        } else if (audioMonitorJob?.isActive == true) {
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val myGen = engineGeneration.incrementAndGet()
        lastMicActivityAtMs = System.currentTimeMillis()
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
            if (myGen != engineGeneration.get()) return@launch
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            val recorder = createBestAudioRecord(sampleRate, minBuf * 3)
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                if (myGen == engineGeneration.get()) {
                    RaphaelVoiceBus.update {
                        it.copy(
                            phase = HologramPhase.SUSPENDED,
                            isMicrophoneActive = false,
                            statusExplanation = "O Android suspendeu o acesso ao microfone. Verifique permissões e bateria."
                        )
                    }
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
                while (isActive && myGen == engineGeneration.get() && !isSpeakingNow && !userPausedListening && !pausedForDialog && (continuousMode || directPushToTalk)) {
                    val read = recorder.read(frameBuffer, 0, frameSize)
                    if (read <= 0) {
                        delay(20)
                        continue
                    }
                    lastMicActivityAtMs = System.currentTimeMillis()
                    if (myGen != engineGeneration.get()) break

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = frameBuffer[i].toDouble()
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / read)
                    val normalized = (rms / 5500.0).toFloat().coerceIn(0f, 1f)
                    RaphaelVoiceBus.update { it.copy(audioLevel = normalized, activeEngineName = "AudioRecord + IA") }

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
                if (myGen == engineGeneration.get()) {
                    if (continuousMode && !userPausedListening && !pausedForDialog && !isSpeakingNow && isActive) {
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
        val myGen = engineGeneration.incrementAndGet()
        mainHandler.post {
            if (myGen != engineGeneration.get() || isSpeakingNow || userPausedListening || pausedForDialog) return@post
            try {
                if (forceRestart) {
                    runCatching {
                        speechRecognizer?.cancel()
                        speechRecognizer?.destroy()
                    }
                    speechRecognizer = null
                    isRecognizerActive = false
                }
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(applicationContext)
                }
                if (isRecognizerActive) return@post
                // Always rebind listener with the current generation so callbacks are never dropped on reuse.
                speechRecognizer?.setRecognitionListener(createOfflineRecognitionListener(myGen))

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                    if (preferOffline) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    // Fast JARVIS-like end-of-speech detection (saves ~2 full seconds per command!)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 400L)
                }
                isRecognizerActive = true
                lastMicActivityAtMs = System.currentTimeMillis()
                recognizerReadyTimeoutJob?.cancel()
                recognizerReadyTimeoutJob = serviceScope.launch {
                    delay(4500L)
                    if (myGen == engineGeneration.get() && isRecognizerActive && !isSpeakingNow && !userPausedListening) {
                        isRecognizerActive = false
                        runCatching {
                            speechRecognizer?.cancel()
                            speechRecognizer?.destroy()
                            speechRecognizer = null
                        }
                        RaphaelVoiceBus.update {
                            it.copy(
                                activeEngineName = "Android Speech",
                                lastErrorLabel = "Sem resposta do mic — a reiniciar..."
                            )
                        }
                        if (continuousMode) scheduleMicRestart(300L)
                    }
                }
                speechRecognizer?.startListening(intent)
                val modeDesc = if (preferOffline) "Escuta offline ativa ($languageTag)." else "Escuta contínua ativa ($languageTag)."
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.LISTENING,
                        isMicrophoneActive = true,
                        usingIndependentAudioCore = false,
                        activeEngineName = "Android Speech ($languageTag)",
                        statusExplanation = modeDesc
                    )
                }
            } catch (e: Exception) {
                isRecognizerActive = false
                runCatching {
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                }
                if (continuousMode && !userPausedListening && !pausedForDialog && !isSpeakingNow) {
                    scheduleMicRestart(1200L)
                } else if (isFirebaseReady(applicationContext) && isNetworkAvailable()) {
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
        if (isSpeakingNow || userPausedListening || pausedForDialog) return
        if (forceRestart) {
            engineGeneration.incrementAndGet()
            voskJob?.cancel()
            voskJob = null
        } else if (voskJob?.isActive == true) {
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val myGen = engineGeneration.incrementAndGet()
        lastMicActivityAtMs = System.currentTimeMillis()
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
            if (myGen != engineGeneration.get()) return@launch
            val recognizerRes = VoskOfflineSpeechManager.createRecognizerResult(applicationContext, modelId, 16000f)
            val recognizer = recognizerRes.getOrElse { err ->
                if (myGen == engineGeneration.get()) {
                    voskFailedThisSession = true
                    val detail = err.localizedMessage ?: "Falha ao carregar o modelo Vosk offline."
                    if (SpeechRecognizer.isRecognitionAvailable(this@RaphaelVoiceService)) {
                        RaphaelVoiceBus.update {
                            it.copy(
                                usingVoskOffline = false,
                                statusExplanation = "Vosk indisponível ($detail). A usar microfone Android automaticamente!"
                            )
                        }
                        mainHandler.post {
                            if (!isSpeakingNow && !userPausedListening && !pausedForDialog) {
                                startOfflineSystemRecognizerLoop(
                                    forceRestart = true,
                                    languageTag = if (speechLangFallbackActive) "pt-BR" else "pt-PT",
                                    preferOffline = false
                                )
                            }
                        }
                    } else {
                        RaphaelVoiceBus.update {
                            it.copy(
                                phase = HologramPhase.SUSPENDED,
                                isMicrophoneActive = false,
                                usingVoskOffline = false,
                                statusExplanation = "Erro Vosk: $detail"
                            )
                        }
                    }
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
                if (myGen == engineGeneration.get()) {
                    voskFailedThisSession = true
                    if (SpeechRecognizer.isRecognitionAvailable(this@RaphaelVoiceService)) {
                        mainHandler.post {
                            if (!isSpeakingNow && !userPausedListening && !pausedForDialog) {
                                startOfflineSystemRecognizerLoop(forceRestart = true, languageTag = "pt-BR", preferOffline = false)
                            }
                        }
                    } else {
                        RaphaelVoiceBus.update {
                            it.copy(
                                phase = HologramPhase.SUSPENDED,
                                isMicrophoneActive = false,
                                usingVoskOffline = false,
                                statusExplanation = "Microfone indisponível no momento. Feche outras apps de áudio."
                            )
                        }
                    }
                }
                return@launch
            }

            val buffer = ShortArray(2048)
            val byteBuffer = ByteArray(4096)
            val modeText = if (directPushToTalk) {
                "Voz offline Vosk (${spec.shortLabel}) a ouvir — fale agora..."
            } else {
                "Voz offline Vosk (${spec.shortLabel}) sempre ativa!"
            }
            if (myGen == engineGeneration.get()) {
                RaphaelVoiceBus.update {
                    it.copy(
                        phase = HologramPhase.LISTENING,
                        isMicrophoneActive = true,
                        usingVoskOffline = true,
                        statusExplanation = modeText
                    )
                }
            }

            try {
                recorder.startRecording()
                while (isActive && myGen == engineGeneration.get() && !isSpeakingNow && !userPausedListening && !pausedForDialog && (continuousMode || directPushToTalk)) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read <= 0) {
                        delay(15)
                        continue
                    }
                    lastMicActivityAtMs = System.currentTimeMillis()
                    if (myGen != engineGeneration.get()) break

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = buffer[i]
                        sumSq += s.toDouble() * s.toDouble()
                        byteBuffer[i * 2] = (s.toInt() and 0xFF).toByte()
                        byteBuffer[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                    }
                    val rms = sqrt(sumSq / read)
                    val level = (rms / 5000.0).toFloat().coerceIn(0f, 1f)
                    RaphaelVoiceBus.update { it.copy(audioLevel = level, activeEngineName = "Vosk Offline (${spec.shortLabel})") }

                    val finalized = recognizer.acceptWaveForm(byteBuffer, read * 2)
                    if (finalized && myGen == engineGeneration.get()) {
                        val json = runCatching { JSONObject(recognizer.result) }.getOrNull()
                        val spoken = json?.optString("text")?.trim().orEmpty()
                        RaphaelVoiceBus.update { it.copy(partialTranscript = "") }
                        if (spoken.isNotBlank() && !isSpeakingNow && !RaphaelVoiceBus.isProcessing() && !RaphaelVoiceBus.isInEchoCooldown()) {
                            val wasDirect = directPushToTalk
                            directPushToTalk = false
                            val lower = spoken.lowercase(Locale.ROOT)
                            val hasWake = lower.contains("raphael") || lower.contains("rafael") || lower.contains("rapha") || lower.contains("rafa")
                            if (wasDirect || !continuousMode || hasWake || !cachedWakeWordEnabled) {
                                val cleaned = spoken.replace(Regex("(?i)\\b(ei|oi|ola|olá)?\\s*(raphael|rafael|rapha|rafa)\\b[,:\\s]*"), "").trim()
                                val finalText = cleaned.ifBlank { spoken }
                                val normKey = RaphaelVoiceBus.normalizeCommandText(finalText)
                                val nowMs = System.currentTimeMillis()
                                val isDup = normKey == lastVoskNormalized && (nowMs - lastVoskAtMs) < 6000L
                                if (!isDup && !RaphaelVoiceBus.isEchoOfLastSpeech(finalText)) {
                                    lastVoskNormalized = normKey
                                    lastVoskAtMs = nowMs
                                    RaphaelVoiceBus.update { it.copy(lastHeardTranscript = finalText, lastErrorLabel = "") }
                                    RaphaelVoiceBus.emitCommand(RecognizedCommandEvent(finalText, fromWakeWord = hasWake))
                                }
                                if (!continuousMode || userPausedListening) break
                            } else {
                                RaphaelVoiceBus.update {
                                    it.copy(statusExplanation = "Vosk ouviu \"$spoken\" (diga \"Rapha\" ou \"Raphael\").")
                                }
                            }
                        }
                    } else if (myGen == engineGeneration.get() && !isSpeakingNow && !RaphaelVoiceBus.isProcessing()) {
                        val pJson = runCatching { JSONObject(recognizer.partialResult) }.getOrNull()
                        val partial = pJson?.optString("partial")?.trim().orEmpty()
                        if (partial.isNotBlank()) {
                            RaphaelVoiceBus.update { it.copy(partialTranscript = partial) }
                        }
                    }
                }
            } catch (_: Exception) {
                if (myGen == engineGeneration.get()) {
                    if (!isSpeakingNow && continuousMode && !userPausedListening && !pausedForDialog) {
                        scheduleMicRestart(1800L)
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
                }
            } finally {
                runCatching {
                    recorder.stop()
                    recorder.release()
                }
                runCatching { recognizer.close() }
                if (myGen == engineGeneration.get()) {
                    if (continuousMode && !userPausedListening && !pausedForDialog && !isSpeakingNow && isActive) {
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
    }

    private fun stopSystemRecognizerSync() {
        recognizerReadyTimeoutJob?.cancel()
        recognizerReadyTimeoutJob = null
        isRecognizerActive = false
        val runnable = Runnable {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run()
        } else {
            mainHandler.postAtFrontOfQueue(runnable)
        }
    }

    private fun stopSystemRecognizerOnly() {
        stopSystemRecognizerSync()
    }

    private fun pauseAllAudioCaptureForSpeech() {
        engineGeneration.incrementAndGet()
        recognizerReadyTimeoutJob?.cancel()
        recognizerReadyTimeoutJob = null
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
        engineGeneration.incrementAndGet()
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

    private fun createOfflineRecognitionListener(myGen: Long) = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (myGen == engineGeneration.get()) {
                consecutiveRecognizerErrors = 0
                recognizerReadyTimeoutJob?.cancel()
                recognizerReadyTimeoutJob = null
                lastMicActivityAtMs = System.currentTimeMillis()
                RaphaelVoiceBus.update { it.copy(lastErrorLabel = "", isMicrophoneActive = true) }
            }
        }

        override fun onBeginningOfSpeech() {
            if (myGen != engineGeneration.get()) return
            lastMicActivityAtMs = System.currentTimeMillis()
            // NEVER let speaker echo interrupt RAPHAEL while it is reading a reply aloud!
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (myGen != engineGeneration.get()) return
            lastMicActivityAtMs = System.currentTimeMillis()
            if (!isSpeakingNow) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                RaphaelVoiceBus.update { it.copy(audioLevel = normalized) }
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            if (myGen == engineGeneration.get()) {
                isRecognizerActive = false
            }
        }

        override fun onError(error: Int) {
            if (myGen != engineGeneration.get()) return
            isRecognizerActive = false
            lastMicActivityAtMs = System.currentTimeMillis()
            if (isSpeakingNow || userPausedListening || pausedForDialog) return

            // Fallback language if phone doesn't support pt-PT in Google Speech Services
            if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
            ) {
                speechLangFallbackActive = true
            }

            // Destroy & recreate SpeechRecognizer on real errors (prevents permanent dead mic on OEM ROMs)
            val needsRecreate = error != SpeechRecognizer.ERROR_NO_MATCH &&
                error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            if (needsRecreate) {
                runCatching {
                    speechRecognizer?.cancel()
                    speechRecognizer?.destroy()
                }
                speechRecognizer = null
            }

            recognizerReadyTimeoutJob?.cancel()
            recognizerReadyTimeoutJob = null
            val errLabel = RaphaelVoiceBus.speechErrorLabel(error)
            if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                consecutiveRecognizerErrors++
                RaphaelVoiceBus.update { it.copy(lastErrorLabel = errLabel, statusExplanation = errLabel) }
                if (consecutiveRecognizerErrors >= 2) {
                    consecutiveRecognizerErrors = 0
                    val voskModelId = VoskOfflineSpeechManager.firstAvailableModelId(applicationContext, "pt")
                    if (voskModelId != null && !voskFailedThisSession) {
                        RaphaelVoiceBus.update {
                            it.copy(
                                lastErrorLabel = "",
                                statusExplanation = "A mudar automaticamente para Vosk Offline..."
                            )
                        }
                        startVoskOfflineEngine(forceRestart = true, modelId = voskModelId)
                        return
                    }
                    if (isFirebaseReady(applicationContext) && isNetworkAvailable()) {
                        RaphaelVoiceBus.update {
                            it.copy(
                                lastErrorLabel = "",
                                statusExplanation = "A mudar automaticamente para captação independente..."
                            )
                        }
                        startIndependentContinuousAudioEngine(forceRestart = true)
                        return
                    }
                }
            }
            if (continuousMode) {
                val backoffMs = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 900L
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 180L
                    SpeechRecognizer.ERROR_AUDIO -> 1000L
                    else -> 650L
                }
                mainHandler.removeCallbacks(pendingRestartRunnable)
                mainHandler.postDelayed({
                    if (continuousMode && !userPausedListening && !pausedForDialog && !isSpeakingNow && !RaphaelVoiceBus.isProcessing()) {
                        startVoiceEngines(forceRestart = needsRecreate)
                    }
                }, backoffMs)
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
            if (myGen != engineGeneration.get()) return
            consecutiveRecognizerErrors = 0
            isRecognizerActive = false
            lastMicActivityAtMs = System.currentTimeMillis()
            if (isSpeakingNow || userPausedListening || pausedForDialog) return
            val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
            RaphaelVoiceBus.update { it.copy(partialTranscript = "") }
            if (spoken.isNotBlank() && !RaphaelVoiceBus.isProcessing() && !RaphaelVoiceBus.isInEchoCooldown()) {
                val wasDirect = directPushToTalk
                directPushToTalk = false
                val lower = spoken.lowercase(Locale.ROOT)
                val hasWake = lower.contains("raphael") || lower.contains("rafael") || lower.contains("rapha") || lower.contains("rafa")
                if (wasDirect || !continuousMode || hasWake || !isWakeWordStrictlyRequired()) {
                    val cleaned = spoken.replace(Regex("(?i)\\b(ei|oi|olá|ola)?\\s*(raphael|rafael|rapha|rafa)\\b[,:\\s]*"), "").trim()
                    val finalText = cleaned.ifBlank { spoken }
                    val normKey = RaphaelVoiceBus.normalizeCommandText(finalText)
                    val nowMs = System.currentTimeMillis()
                    // Android SpeechRecognizer fires duplicate onResults on several OEM ROMs
                    if ((normKey != lastRecognizerNormalized || (nowMs - lastRecognizerAtMs) >= 6000L) &&
                        !RaphaelVoiceBus.isEchoOfLastSpeech(finalText)
                    ) {
                        lastRecognizerNormalized = normKey
                        lastRecognizerAtMs = nowMs
                        RaphaelVoiceBus.update { it.copy(lastHeardTranscript = finalText, lastErrorLabel = "") }
                        RaphaelVoiceBus.emitCommand(RecognizedCommandEvent(finalText, fromWakeWord = hasWake))
                    }
                    if (continuousMode && !userPausedListening && !isSpeakingNow) {
                        scheduleMicRestart(750L)
                    }
                } else {
                    RaphaelVoiceBus.update {
                        it.copy(statusExplanation = "Ouvi \"$spoken\" (diga \"Rapha\" ou \"Raphael\").")
                    }
                    scheduleMicRestart(400L)
                }
            } else if (continuousMode && !userPausedListening && !isSpeakingNow) {
                scheduleMicRestart(450L)
            } else {
                directPushToTalk = false
                RaphaelVoiceBus.update {
                    it.copy(phase = HologramPhase.IDLE, isMicrophoneActive = false, audioLevel = 0f)
                }
            }
        }

        private fun isWakeWordStrictlyRequired(): Boolean = cachedWakeWordEnabled

        override fun onPartialResults(partialResults: Bundle?) {
            if (myGen != engineGeneration.get() || isSpeakingNow || RaphaelVoiceBus.isProcessing()) return
            lastMicActivityAtMs = System.currentTimeMillis()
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

    private fun promoteToForeground(
        statusText: String,
        isMicActive: Boolean = RaphaelVoiceBus.state.value.isMicrophoneActive
    ) {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = Intent(this, RaphaelVoiceService::class.java).apply {
            action = if (isMicActive) ACTION_STOP_LISTENING else ACTION_START_CONTINUOUS
        }
        val togglePi = PendingIntent.getService(
            this,
            2,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleLabel = if (isMicActive) "Pausar mic" else "Ouvir agora"
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_VOICE_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("RAPHAEL AI 4 • Sempre Atento")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(pi)
            .addAction(R.mipmap.ic_launcher, "Abrir", pi)
            .addAction(R.mipmap.ic_launcher, toggleLabel, togglePi)
            .build()

        runCatching {
            val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && hasMic) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { err ->
            RaphaelVoiceBus.update {
                it.copy(lastErrorLabel = "Aviso serviço: ${err.javaClass.simpleName}")
            }
        }
    }
}
