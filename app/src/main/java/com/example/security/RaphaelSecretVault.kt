package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local Android Keystore AES-256-GCM vault for user-supplied API keys and tokens
 * (ElevenLabs, Meta WhatsApp Business Cloud API, Telegram, Discord, OpenAI, Anthropic, etc.).
 * Values are never hardcoded and never written into plaintext backup exports or logs.
 */
object RaphaelSecretVault {
    private const val PREFS_NAME = "raphael_secret_vault_v1"
    private const val KEY_ALIAS = "raphael_openjarvis_aes_key"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val CIPHER_TRANSFORM = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    // Secret keys
    const val ELEVENLABS_API_KEY = "elevenlabs_api_key"
    const val WA_ACCESS_TOKEN = "wa_access_token"
    const val WA_PHONE_NUMBER_ID = "wa_phone_number_id"
    const val WA_WABA_ID = "wa_waba_id"
    const val WA_VERIFY_TOKEN = "wa_verify_token"
    const val TELEGRAM_BOT_TOKEN = "telegram_bot_token"
    const val TELEGRAM_CHAT_ID = "telegram_chat_id"
    const val DISCORD_WEBHOOK_URL = "discord_webhook_url"
    const val ENGINE_OPENAI_KEY = "engine_openai_key"
    const val ENGINE_ANTHROPIC_KEY = "engine_anthropic_key"
    const val ENGINE_OPENROUTER_KEY = "engine_openrouter_key"
    const val ENGINE_MINIMAX_KEY = "engine_minimax_key"
    const val ENGINE_OLLAMA_KEY = "engine_ollama_key"
    const val ENGINE_VLLM_KEY = "engine_vllm_key"
    const val ENGINE_SGLANG_KEY = "engine_sglang_key"
    const val ENGINE_LLAMACPP_KEY = "engine_llamacpp_key"
    const val MCP_SERVER_TOKEN = "mcp_server_token"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        gen.generateKey()
    }.getOrNull()

    fun putSecret(context: Context, key: String, value: String) {
        val trimmed = value.trim()
        val p = prefs(context)
        if (trimmed.isEmpty()) {
            p.edit().remove(key).apply()
            return
        }
        val secretKey = getOrCreateKey()
        if (secretKey != null) {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(trimmed.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            val encoded = "ENC:" + Base64.encodeToString(combined, Base64.NO_WRAP)
            p.edit().putString(key, encoded).apply()
        }
    }

    fun getSecret(context: Context, key: String): String {
        val stored = prefs(context).getString(key, null) ?: return ""
        if (!stored.startsWith("ENC:")) return ""
        val secretKey = getOrCreateKey() ?: return ""
        return runCatching {
            val bytes = Base64.decode(stored.removePrefix("ENC:"), Base64.NO_WRAP)
            val ivLen = bytes[0].toInt() and 0xFF
            if (ivLen !in 12..16 || bytes.size <= 1 + ivLen) return@runCatching ""
            val iv = bytes.copyOfRange(1, 1 + ivLen)
            val payload = bytes.copyOfRange(1 + ivLen, bytes.size)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(payload), StandardCharsets.UTF_8)
        }.getOrDefault("")
    }

    fun hasSecret(context: Context, key: String): Boolean = getSecret(context, key).isNotBlank()

    fun maskSecret(value: String): String {
        val v = value.trim()
        if (v.isEmpty()) return "Não configurado"
        if (v.length <= 6) return "••••••"
        return "${v.take(3)}••••${v.takeLast(3)}"
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
