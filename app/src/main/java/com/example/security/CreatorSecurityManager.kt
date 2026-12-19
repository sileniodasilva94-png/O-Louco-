package com.example.security

import com.example.config.RaphaelConfig
import com.example.config.RaphaelSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class CreatorSecurityState(
    val creatorVerified: Boolean = false,
    val instanceId: String = "",
    val isCopyBlocked: Boolean = false,
    val lastBlockCheckMessage: String = "",
    val checkingRemote: Boolean = false
)

/**
 * Manages Creator identity verification (code hash), Rimuru/Raphael loyalty mode,
 * unique per-install Instance ID, and optional HTTPS remote blocklist control for transferred copies.
 */
object CreatorSecurityManager {

    // SHA-256 of the creator's secret numeric code (plain code is never shown when locked)
    const val DEFAULT_CREATOR_CODE_HASH =
        "e024f99d9833acdc1c813685e1853b5792425800089b2ed267e8d56941bc999e"

    private val _state = MutableStateFlow(CreatorSecurityState())
    val state: StateFlow<CreatorSecurityState> = _state.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val codeTokenRegex = Regex("\\b\\d{6,10}\\b")

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun initialize(config: RaphaelConfig): RaphaelSettings {
        var settings = config.currentSettings()
        if (settings.instanceId.isBlank()) {
            val generated = generateInstanceId()
            config.updateSettings { it.copy(instanceId = generated) }
            settings = settings.copy(instanceId = generated)
        }
        _state.value = _state.value.copy(
            instanceId = settings.instanceId,
            isCopyBlocked = settings.isCopyBlocked
        )
        return settings
    }

    fun generateInstanceId(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        val p1 = (1..4).map { chars[rng.nextInt(chars.length)] }.joinToString("")
        val p2 = (1..4).map { chars[rng.nextInt(chars.length)] }.joinToString("")
        return "RPH-$p1-$p2"
    }

    fun verifyCode(input: String, expectedHash: String = DEFAULT_CREATOR_CODE_HASH): Boolean {
        val normalized = input.replace(Regex("[^0-9]"), "")
        if (normalized.isBlank()) return false
        val targetHash = expectedHash.ifBlank { DEFAULT_CREATOR_CODE_HASH }
        return sha256(normalized).equals(targetHash, ignoreCase = true)
    }

    fun containsCreatorCode(text: String, expectedHash: String = DEFAULT_CREATOR_CODE_HASH): Boolean {
        val targetHash = expectedHash.ifBlank { DEFAULT_CREATOR_CODE_HASH }
        if (verifyCode(text, targetHash)) return true
        return codeTokenRegex.findAll(text).any { match ->
            sha256(match.value).equals(targetHash, ignoreCase = true)
        }
    }

    fun markVerified() {
        _state.value = _state.value.copy(creatorVerified = true)
    }

    fun lockSession() {
        _state.value = _state.value.copy(creatorVerified = false)
    }

    fun isVerified(): Boolean = _state.value.creatorVerified

    fun syncBlockState(instanceId: String, blocked: Boolean) {
        _state.value = _state.value.copy(
            instanceId = instanceId.ifBlank { _state.value.instanceId },
            isCopyBlocked = blocked
        )
    }

    suspend fun setLocalCopyBlocked(config: RaphaelConfig, blocked: Boolean) {
        config.updateSettings { it.copy(isCopyBlocked = blocked) }
        _state.value = _state.value.copy(
            isCopyBlocked = blocked,
            lastBlockCheckMessage = if (blocked) "Cópia bloqueada localmente." else "Cópia desbloqueada pelo Criador."
        )
    }

    suspend fun checkRemoteBlocklist(config: RaphaelConfig): Result<Boolean> = withContext(Dispatchers.IO) {
        val settings = initialize(config)
        val url = settings.remoteBlocklistUrl.trim()
        if (url.isBlank()) {
            return@withContext Result.success(settings.isCopyBlocked)
        }
        if (!url.startsWith("https://")) {
            val msg = "O link de controlo remoto deve usar HTTPS."
            _state.value = _state.value.copy(lastBlockCheckMessage = msg)
            return@withContext Result.failure(IllegalArgumentException(msg))
        }

        _state.value = _state.value.copy(checkingRemote = true)
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RaphaelAI/3.0")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val msg = "Falha ao verificar lista remota (HTTP ${resp.code})."
                    _state.value = _state.value.copy(checkingRemote = false, lastBlockCheckMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val blockAll = json.optBoolean("block_all", false)
                val blockedIds = json.optJSONArray("blocked_instance_ids")
                val myId = settings.instanceId.trim().uppercase()
                var matched = blockAll
                if (!matched && blockedIds != null) {
                    for (i in 0 until blockedIds.length()) {
                        val id = blockedIds.optString(i).trim().uppercase()
                        if (id == myId || id == "*") {
                            matched = true
                            break
                        }
                    }
                }
                if (matched) {
                    config.updateSettings { it.copy(isCopyBlocked = true) }
                    _state.value = _state.value.copy(
                        checkingRemote = false,
                        isCopyBlocked = true,
                        lastBlockCheckMessage = "Cópia $myId bloqueada remotamente pelo Criador."
                    )
                    Result.success(true)
                } else {
                    _state.value = _state.value.copy(
                        checkingRemote = false,
                        isCopyBlocked = settings.isCopyBlocked,
                        lastBlockCheckMessage = "Verificado: instância $myId autorizada."
                    )
                    Result.success(settings.isCopyBlocked)
                }
            }
        } catch (e: Exception) {
            val msg = "Sem resposta do servidor de controlo: ${e.localizedMessage ?: "erro de rede"}"
            _state.value = _state.value.copy(checkingRemote = false, lastBlockCheckMessage = msg)
            Result.failure(e)
        }
    }

    fun buildBlocklistTemplate(currentInstanceId: String, blockThisCopy: Boolean = false): String {
        val idEntry = if (blockThisCopy && currentInstanceId.isNotBlank()) "\"$currentInstanceId\"" else "\"RPH-EXEM-0001\""
        return """
{
  "block_all": false,
  "blocked_instance_ids": [
    $idEntry
  ],
  "note": "Controlo remoto RAPHAEL AI — altere block_all para true ou adicione o ID da cópia."
}
        """.trimIndent()
    }
}
