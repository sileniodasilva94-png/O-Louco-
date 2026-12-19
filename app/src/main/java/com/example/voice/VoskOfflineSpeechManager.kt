package com.example.voice

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class VoskModelSpec(
    val id: String,
    val label: String,
    val shortLabel: String,
    val folderName: String,
    val downloadUrl: String,
    val approxSizeMb: Int,
    val description: String
)

data class VoskManagerState(
    val installedModelIds: Set<String> = emptySet(),
    val downloadingModelId: String? = null,
    val extractingModelId: String? = null,
    val progress: Float = 0f,
    val downloadedMb: Float = 0f,
    val totalMb: Float = 0f,
    val statusMessage: String = "Nenhum pacote de voz offline baixado ainda.",
    val errorMessage: String? = null,
    val offlineTtsReady: Boolean? = null,
    val offlineTtsStatus: String = "Toque em 'Testar Voz Local' para verificar o pacote de voz offline."
)

/**
 * Self-contained offline neural Speech-to-Text manager powered by Vosk (Alpha Cephei).
 * Replaces the phone's built-in SpeechRecognizer completely, works on 32-bit armeabi-v7a
 * and 64-bit arm64-v8a Android with zero Google dependency and zero internet after download.
 */
object VoskOfflineSpeechManager {

    val supportedModels: List<VoskModelSpec> = listOf(
        VoskModelSpec(
            id = "pt",
            label = "Português (PT / BR)",
            shortLabel = "PT",
            folderName = "vosk-model-small-pt-0.3",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip",
            approxSizeMb = 31,
            description = "Modelo neural compacto para comandos e fala em português 100% offline."
        ),
        VoskModelSpec(
            id = "en",
            label = "English (US)",
            shortLabel = "EN",
            folderName = "vosk-model-small-en-us-0.15",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
            approxSizeMb = 40,
            description = "Lightweight English offline speech recognition engine."
        ),
        VoskModelSpec(
            id = "es",
            label = "Español",
            shortLabel = "ES",
            folderName = "vosk-model-small-es-0.42",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip",
            approxSizeMb = 39,
            description = "Reconocimiento de voz neuronal ligero en español 100% offline."
        )
    )

    private val _state = MutableStateFlow(VoskManagerState())
    val state: StateFlow<VoskManagerState> = _state.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val modelLock = Any()
    @Volatile
    private var loadedModelId: String? = null
    @Volatile
    private var loadedModel: Model? = null
    @Volatile
    private var activeCall: okhttp3.Call? = null

    fun modelSpecFor(idOrLanguage: String): VoskModelSpec {
        val norm = idOrLanguage.lowercase()
        return when {
            norm.startsWith("en") -> supportedModels.first { it.id == "en" }
            norm.startsWith("es") -> supportedModels.first { it.id == "es" }
            else -> supportedModels.first { it.id == "pt" }
        }
    }

    private fun modelsRoot(context: Context): File =
        File(context.applicationContext.filesDir, "vosk_models").apply { mkdirs() }

    private fun modelDir(context: Context, spec: VoskModelSpec): File =
        File(modelsRoot(context), spec.id)

    fun isModelValid(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val hasConf = File(dir, "conf").isDirectory
        val hasAm = File(dir, "am").isDirectory
        val hasGraph = File(dir, "graph").isDirectory
        return hasConf && hasAm && hasGraph
    }

    fun isModelInstalled(context: Context, modelId: String): Boolean {
        val spec = modelSpecFor(modelId)
        return isModelValid(modelDir(context, spec))
    }

    fun hasAnyInstalledModel(context: Context): Boolean =
        supportedModels.any { isModelValid(modelDir(context, it)) }

    fun firstAvailableModelId(context: Context, preferredId: String): String? {
        val preferred = modelSpecFor(preferredId).id
        if (isModelInstalled(context, preferred)) return preferred
        return supportedModels.firstOrNull { isModelInstalled(context, it.id) }?.id
    }

    fun installedSizeMb(context: Context, modelId: String): Int {
        val dir = modelDir(context, modelSpecFor(modelId))
        if (!dir.exists()) return 0
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return ((bytes / (1024.0 * 1024.0)).toInt()).coerceAtLeast(1)
    }

    fun refreshInstalled(context: Context) {
        val installed = supportedModels
            .filter { isModelValid(modelDir(context, it)) }
            .map { it.id }
            .toSet()
        val msg = when {
            installed.isEmpty() -> "Baixe o pacote Português (~31 MB) para ativar voz 100% offline."
            else -> "Voz offline própria pronta (${installed.joinToString { it.uppercase() }})."
        }
        _state.value = _state.value.copy(
            installedModelIds = installed,
            statusMessage = if (_state.value.downloadingModelId == null && _state.value.extractingModelId == null) msg else _state.value.statusMessage
        )
    }

    suspend fun downloadAndInstallModel(context: Context, modelId: String): Result<String> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val spec = modelSpecFor(modelId)
        if (_state.value.downloadingModelId != null || _state.value.extractingModelId != null) {
            return@withContext Result.failure(IllegalStateException("Já existe um download em curso."))
        }

        val root = modelsRoot(appCtx)
        val zipFile = File(root, "${spec.id}_download.zip")
        val tempExtractDir = File(root, "${spec.id}_extract_tmp")
        val finalDir = modelDir(appCtx, spec)

        _state.value = _state.value.copy(
            downloadingModelId = spec.id,
            extractingModelId = null,
            progress = 0f,
            downloadedMb = 0f,
            totalMb = spec.approxSizeMb.toFloat(),
            statusMessage = "A baixar ${spec.label} (~${spec.approxSizeMb} MB)...",
            errorMessage = null
        )

        try {
            runCatching { zipFile.delete() }
            runCatching { tempExtractDir.deleteRecursively() }
            tempExtractDir.mkdirs()

            val req = Request.Builder()
                .url(spec.downloadUrl)
                .header("User-Agent", "RaphaelAI/2.0 (Android)")
                .get()
                .build()

            val call = httpClient.newCall(req)
            activeCall = call

            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Erro HTTP ${resp.code} ao baixar o modelo de voz.")
                }
                val body = resp.body ?: throw IllegalStateException("Resposta vazia do servidor de voz.")
                val contentLength = body.contentLength()
                val expectedBytes = if (contentLength > 0L) contentLength else spec.approxSizeMb * 1024L * 1024L

                BufferedInputStream(body.byteStream(), 32 * 1024).use { input ->
                    FileOutputStream(zipFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var bytesRead = 0L
                        var lastEmit = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                            bytesRead += count
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 180L) {
                                lastEmit = now
                                val ratio = (bytesRead.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 0.99f)
                                val dlMb = bytesRead / (1024f * 1024f)
                                val totMb = expectedBytes / (1024f * 1024f)
                                _state.value = _state.value.copy(
                                    progress = ratio,
                                    downloadedMb = dlMb,
                                    totalMb = totMb,
                                    statusMessage = "A baixar ${spec.label}: ${(ratio * 100).toInt()}% (${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB)"
                                )
                            }
                        }
                    }
                }
            }
            activeCall = null

            if (zipFile.length() < 5_000_000L) {
                throw IllegalStateException("O ficheiro baixado parece incompleto. Verifique a sua ligação.")
            }

            // Extraction phase
            _state.value = _state.value.copy(
                downloadingModelId = null,
                extractingModelId = spec.id,
                progress = 0.99f,
                statusMessage = "A instalar motor de voz offline ${spec.label}..."
            )

            unzipSafely(zipFile, tempExtractDir)
            runCatching { zipFile.delete() }

            // Vosk archives contain a single top-level directory (e.g. vosk-model-small-pt-0.3/)
            val extractedRoot = findModelRoot(tempExtractDir)
                ?: throw IllegalStateException("Estrutura inválida no pacote de voz baixado.")

            releaseModelIfMatches(spec.id)
            if (finalDir.exists()) finalDir.deleteRecursively()
            if (!extractedRoot.renameTo(finalDir)) {
                extractedRoot.copyRecursively(finalDir, overwrite = true)
            }
            runCatching { tempExtractDir.deleteRecursively() }

            if (!isModelValid(finalDir)) {
                runCatching { finalDir.deleteRecursively() }
                throw IllegalStateException("Falha ao validar os ficheiros do modelo de voz.")
            }

            val updatedInstalled = supportedModels
                .filter { isModelValid(modelDir(appCtx, it)) }
                .map { it.id }
                .toSet()

            _state.value = _state.value.copy(
                installedModelIds = updatedInstalled,
                downloadingModelId = null,
                extractingModelId = null,
                progress = 1f,
                statusMessage = "Voz offline ${spec.label} instalada e pronta (sem internet)!",
                errorMessage = null
            )
            Result.success("Voz offline ${spec.label} instalada com sucesso!")
        } catch (ce: CancellationException) {
            cleanupTemp(zipFile, tempExtractDir)
            _state.value = _state.value.copy(
                downloadingModelId = null,
                extractingModelId = null,
                progress = 0f,
                statusMessage = "Download cancelado."
            )
            throw ce
        } catch (e: Exception) {
            activeCall = null
            cleanupTemp(zipFile, tempExtractDir)
            val errMsg = e.localizedMessage ?: "Falha ao baixar o pacote de voz offline."
            _state.value = _state.value.copy(
                downloadingModelId = null,
                extractingModelId = null,
                progress = 0f,
                statusMessage = "Erro no download da voz offline.",
                errorMessage = errMsg
            )
            Result.failure(e)
        }
    }

    fun cancelActiveDownload() {
        runCatching { activeCall?.cancel() }
        activeCall = null
    }

    suspend fun deleteModel(context: Context, modelId: String): Boolean = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val spec = modelSpecFor(modelId)
        releaseModelIfMatches(spec.id)
        val deleted = runCatching { modelDir(appCtx, spec).deleteRecursively() }.getOrDefault(false)
        refreshInstalled(appCtx)
        deleted
    }

    fun getOrLoadModel(context: Context, modelId: String): Model? =
        getOrLoadModelResult(context, modelId).getOrNull()

    fun getOrLoadModelResult(context: Context, modelId: String): Result<Model> {
        val targetId = firstAvailableModelId(context, modelId)
            ?: return Result.failure(IllegalStateException("Nenhum pacote de voz Vosk instalado. Baixe Português (~31 MB) primeiro."))
        synchronized(modelLock) {
            if (loadedModel != null && loadedModelId == targetId) {
                return Result.success(loadedModel!!)
            }
            runCatching { loadedModel?.close() }
            loadedModel = null
            loadedModelId = null
            val dir = modelDir(context, modelSpecFor(targetId))
            if (!isModelValid(dir)) {
                return Result.failure(IllegalStateException("Ficheiros do modelo '$targetId' incompletos. Apague e baixe novamente."))
            }
            return try {
                runCatching { LibVosk.setLogLevel(LogLevel.WARNINGS) }
                val m = Model(dir.absolutePath)
                loadedModel = m
                loadedModelId = targetId
                _state.value = _state.value.copy(
                    errorMessage = null,
                    statusMessage = "Motor de voz Vosk (${targetId.uppercase()}) carregado e pronto offline!"
                )
                Result.success(m)
            } catch (t: Throwable) {
                val detail = "${t.javaClass.simpleName}: ${t.localizedMessage ?: "falha nativa ao carregar libvosk"}"
                _state.value = _state.value.copy(
                    errorMessage = detail,
                    statusMessage = "Falha ao iniciar o motor Vosk neste aparelho."
                )
                Result.failure(IllegalStateException(detail, t))
            }
        }
    }

    fun createRecognizer(context: Context, modelId: String, sampleRate: Float = 16000f): Recognizer? =
        createRecognizerResult(context, modelId, sampleRate).getOrNull()

    fun createRecognizerResult(context: Context, modelId: String, sampleRate: Float = 16000f): Result<Recognizer> {
        val modelRes = getOrLoadModelResult(context, modelId)
        val model = modelRes.getOrElse { return Result.failure(it) }
        return try {
            Result.success(Recognizer(model, sampleRate))
        } catch (t: Throwable) {
            val detail = "${t.javaClass.simpleName}: ${t.localizedMessage ?: "falha ao criar reconhecedor"}"
            _state.value = _state.value.copy(errorMessage = detail)
            Result.failure(IllegalStateException(detail, t))
        }
    }

    fun updateOfflineTtsStatus(ready: Boolean, message: String) {
        _state.value = _state.value.copy(
            offlineTtsReady = ready,
            offlineTtsStatus = message
        )
    }

    fun releaseModel() {
        synchronized(modelLock) {
            runCatching { loadedModel?.close() }
            loadedModel = null
            loadedModelId = null
        }
    }

    private fun releaseModelIfMatches(id: String) {
        synchronized(modelLock) {
            if (loadedModelId == id) {
                runCatching { loadedModel?.close() }
                loadedModel = null
                loadedModelId = null
            }
        }
    }

    private fun findModelRoot(extractDir: File): File? {
        if (isModelValid(extractDir)) return extractDir
        val children = extractDir.listFiles().orEmpty()
        return children.firstOrNull { it.isDirectory && isModelValid(it) }
    }

    private fun unzipSafely(zipFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalPath + File.separator
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile), 32 * 1024)).use { zis ->
            val buffer = ByteArray(16 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                val canonicalOut = outFile.canonicalPath
                if (!canonicalOut.startsWith(canonicalDest)) {
                    throw SecurityException("Entrada ZIP inválida detetada.")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val count = zis.read(buffer)
                            if (count == -1) break
                            fos.write(buffer, 0, count)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun cleanupTemp(zipFile: File, tempDir: File) {
        runCatching { zipFile.delete() }
        runCatching { tempDir.deleteRecursively() }
    }
}
