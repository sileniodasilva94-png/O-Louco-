package com.example.openjarvis

import android.content.Context
import com.example.security.RaphaelSecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Official Meta WhatsApp Business Cloud API (Graph API v21.0), Telegram Bot API,
 * and Discord Webhook integration. Credentials live exclusively in RaphaelSecretVault
 * and are never logged, exported, or echoed in error messages.
 */
class WhatsAppBusinessManager(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun isValidPhoneE164(raw: String): Boolean {
        val digits = raw.replace(Regex("[^0-9]"), "")
        return digits.length in 10..15
    }

    fun normalizePhoneDigits(raw: String): String = raw.replace(Regex("[^0-9]"), "")

    fun isSenderAuthorized(senderPhone: String, allowlistCsv: String): Boolean {
        val normalized = normalizePhoneDigits(senderPhone)
        if (normalized.isEmpty()) return false
        val allowed = allowlistCsv.split(",", ";", "\n")
            .map { normalizePhoneDigits(it) }
            .filter { it.isNotEmpty() }
        // If user has not restricted allowlist yet, return false for autonomous external commands
        // until at least one authorized number is configured (fail-closed safety).
        return allowed.isNotEmpty() && allowed.contains(normalized)
    }

    private fun friendlyGraphError(code: Int, body: String): String {
        val apiMsg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
        return when (code) {
            401 -> "Token expirado ou inválido. Gere um Token Permanente na Meta e salve novamente."
            403 -> "Sem permissão na Meta Cloud API. Verifique 'whatsapp_business_messaging' no aplicativo."
            404 -> "Phone Number ID ou WABA ID não encontrado. Confirme o número no painel da Meta."
            400 -> if (apiMsg.contains("template", true)) "Modelo (template) inválido ou parâmetros incorretos."
            else "Pedido recusado pela Meta: ${apiMsg.take(120).ifBlank { "confira número e janela de 24h" }}"
            429 -> "Limite temporário da Meta atingido. Aguarde alguns segundos."
            else -> "Falha na Meta Cloud API ($code). ${apiMsg.take(90)}"
        }
    }

    suspend fun testConnection(): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val phoneId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)
            require(token.isNotBlank() && phoneId.isNotBlank()) {
                "Preencha e salve o Token Permanente e o Phone Number ID primeiro."
            }
            val url = "$GRAPH_BASE/$phoneId?fields=display_phone_number,verified_name,quality_rating"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                val o = JSONObject(body)
                val phone = o.optString("display_phone_number", phoneId)
                val name = o.optString("verified_name", "WhatsApp Business")
                phone to name
            }
        }
    }

    suspend fun sendTextMessage(toRaw: String, message: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
                val phoneId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)
                require(token.isNotBlank() && phoneId.isNotBlank()) {
                    "WhatsApp Cloud não configurado. Salve Token e Phone Number ID."
                }
                val to = normalizePhoneDigits(toRaw)
                require(isValidPhoneE164(to)) { "Número inválido. Use código do país + DDD + número (ex: 5511999999999)." }
                require(message.isNotBlank()) { "Escreva uma mensagem antes de enviar." }

                val payload = JSONObject().apply {
                    put("messaging_product", "whatsapp")
                    put("recipient_type", "individual")
                    put("to", to)
                    put("type", "text")
                    put("text", JSONObject().apply {
                        put("preview_url", true)
                        put("body", message.trim().take(4096))
                    })
                }
                val req = Request.Builder()
                    .url("$GRAPH_BASE/$phoneId/messages")
                    .addHeader("Authorization", "Bearer $token")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                    val id = runCatching {
                        JSONObject(body).optJSONArray("messages")?.optJSONObject(0)?.optString("id")
                    }.getOrNull().orEmpty()
                    "Enviada com sucesso${if (id.isNotBlank()) " (ID: ${id.take(12)}…)" else ""}"
                }
            }
        }

    suspend fun listTemplates(): Result<List<WhatsAppTemplateItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val wabaId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_WABA_ID)
            require(token.isNotBlank() && wabaId.isNotBlank()) {
                "Salve o Token Permanente e o WhatsApp Business Account ID (WABA)."
            }
            val url = "$GRAPH_BASE/$wabaId/message_templates?fields=name,language,status,components&limit=25"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                val arr = JSONObject(body).optJSONArray("data") ?: JSONArray()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val comps = o.optJSONArray("components") ?: JSONArray()
                    var preview = ""
                    var params = 0
                    for (j in 0 until comps.length()) {
                        val c = comps.optJSONObject(j) ?: continue
                        if (c.optString("type").equals("BODY", true)) {
                            preview = c.optString("text", "")
                            params = Regex("\\{\\{\\d+\\}\\}").findAll(preview).count()
                        }
                    }
                    WhatsAppTemplateItem(
                        name = o.optString("name"),
                        language = o.optString("language", "pt_BR"),
                        status = o.optString("status", "UNKNOWN"),
                        bodyPreview = preview,
                        paramCount = params
                    )
                }
            }
        }
    }

    suspend fun sendTemplateMessage(
        toRaw: String,
        template: WhatsAppTemplateItem,
        parameters: List<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val phoneId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)
            require(token.isNotBlank() && phoneId.isNotBlank()) { "Configure Token e Phone Number ID." }
            val to = normalizePhoneDigits(toRaw)
            require(isValidPhoneE164(to)) { "Número inválido (use DDI + DDD + número)." }

            val tpl = JSONObject().apply {
                put("name", template.name)
                put("language", JSONObject().put("code", template.language))
                if (parameters.any { it.isNotBlank() }) {
                    val paramArr = JSONArray()
                    parameters.forEach { p ->
                        paramArr.put(JSONObject().put("type", "text").put("text", p.trim()))
                    }
                    put("components", JSONArray().put(
                        JSONObject().put("type", "body").put("parameters", paramArr)
                    ))
                }
            }
            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", to)
                put("type", "template")
                put("template", tpl)
            }
            val req = Request.Builder()
                .url("$GRAPH_BASE/$phoneId/messages")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                "Template '${template.name}' enviado para +$to."
            }
        }
    }

    suspend fun sendImageMessage(
        toRaw: String,
        imageUrl: String,
        caption: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val phoneId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)
            require(token.isNotBlank() && phoneId.isNotBlank()) { "Configure Token e Phone Number ID." }
            val to = normalizePhoneDigits(toRaw)
            require(isValidPhoneE164(to)) { "Número inválido (use DDI + DDD + número)." }
            val cleanUrl = imageUrl.trim()
            require(OpenJarvisRouter.isValidServerUrl(cleanUrl, allowLoopbackHttp = false)) {
                "Informe um link HTTPS público válido para a imagem."
            }
            val imgObj = JSONObject().put("link", cleanUrl)
            if (caption.isNotBlank()) imgObj.put("caption", caption.trim().take(1024))
            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", to)
                put("type", "image")
                put("image", imgObj)
            }
            val req = Request.Builder()
                .url("$GRAPH_BASE/$phoneId/messages")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                "Imagem enviada no WhatsApp para +$to."
            }
        }
    }

    suspend fun sendDocumentMessage(
        toRaw: String,
        documentUrl: String,
        filename: String = "documento.pdf",
        caption: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val phoneId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)
            require(token.isNotBlank() && phoneId.isNotBlank()) { "Configure Token e Phone Number ID." }
            val to = normalizePhoneDigits(toRaw)
            require(isValidPhoneE164(to)) { "Número inválido (use DDI + DDD + número)." }
            val cleanUrl = documentUrl.trim()
            require(OpenJarvisRouter.isValidServerUrl(cleanUrl, allowLoopbackHttp = false)) {
                "Informe um link HTTPS público válido para o documento."
            }
            val safeName = RaphaelUniversalDownloader.sanitizeFileName(filename.ifBlank { "documento.pdf" })
            val docObj = JSONObject().put("link", cleanUrl).put("filename", safeName)
            if (caption.isNotBlank()) docObj.put("caption", caption.trim().take(1024))
            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", to)
                put("type", "document")
                put("document", docObj)
            }
            val req = Request.Builder()
                .url("$GRAPH_BASE/$phoneId/messages")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                "Documento '$safeName' enviado para +$to."
            }
        }
    }

    suspend fun sendInteractiveButtons(
        toRaw: String,
        bodyText: String,
        buttonLabels: List<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val phoneId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)
            require(token.isNotBlank() && phoneId.isNotBlank()) { "Configure Token e Phone Number ID." }
            val to = normalizePhoneDigits(toRaw)
            require(isValidPhoneE164(to)) { "Número inválido (use DDI + DDD + número)." }
            require(bodyText.isNotBlank()) { "Escreva o texto da mensagem interativa." }
            val cleanButtons = buttonLabels.map { it.trim().take(20) }.filter { it.isNotBlank() }.take(3)
            require(cleanButtons.isNotEmpty()) { "Informe pelo menos 1 botão (até 3)." }

            val btnsArr = JSONArray()
            cleanButtons.forEachIndexed { idx, label ->
                btnsArr.put(
                    JSONObject()
                        .put("type", "reply")
                        .put("reply", JSONObject().put("id", "btn_${idx + 1}").put("title", label))
                )
            }
            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", to)
                put("type", "interactive")
                put(
                    "interactive",
                    JSONObject()
                        .put("type", "button")
                        .put("body", JSONObject().put("text", bodyText.trim().take(1024)))
                        .put("action", JSONObject().put("buttons", btnsArr))
                )
            }
            val req = Request.Builder()
                .url("$GRAPH_BASE/$phoneId/messages")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(friendlyGraphError(resp.code, body))
                "Mensagem interativa com ${cleanButtons.size} botão(ões) enviada para +$to."
            }
        }
    }

    fun openDirectWhatsAppChat(toRaw: String, message: String): Result<String> = runCatching {
        val to = normalizePhoneDigits(toRaw)
        val encoded = android.net.Uri.encode(message.trim())
        val uri = if (to.isNotBlank()) {
            android.net.Uri.parse("https://wa.me/$to?text=$encoded")
        } else {
            android.net.Uri.parse("https://wa.me/?text=$encoded")
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Abrindo conversa direta no WhatsApp!"
    }

    suspend fun testTelegram(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.TELEGRAM_BOT_TOKEN)
            require(token.isNotBlank()) { "Cole e salve o Bot Token do Telegram." }
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/getMe")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("Token Telegram inválido (${resp.code}).")
                val user = JSONObject(body).optJSONObject("result")?.optString("username", "bot").orEmpty()
                "Bot conectado: @$user"
            }
        }
    }

    suspend fun sendTelegramMessage(text: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.TELEGRAM_BOT_TOKEN)
            val chatId = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.TELEGRAM_CHAT_ID)
            require(token.isNotBlank() && chatId.isNotBlank()) { "Salve Bot Token e Chat ID do Telegram." }
            val payload = JSONObject().put("chat_id", chatId).put("text", text.take(4000))
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Erro ao enviar no Telegram (${resp.code}).")
                "Mensagem enviada no Telegram."
            }
        }
    }

    suspend fun sendDiscordWebhook(text: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = RaphaelSecretVault.getSecret(context, RaphaelSecretVault.DISCORD_WEBHOOK_URL).trim()
            require(url.startsWith("https://discord.com/api/webhooks/") || url.startsWith("https://discordapp.com/api/webhooks/")) {
                "Use um Webhook HTTPS oficial do Discord (https://discord.com/api/webhooks/...)."
            }
            val payload = JSONObject().put("content", text.take(1900))
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Discord recusou o webhook (${resp.code}).")
                "Mensagem enviada no Discord."
            }
        }
    }

    /**
     * Parses an incoming authorized WhatsApp command into a concrete task action.
     */
    fun classifyIncomingCommand(text: String): Pair<String, String> {
        val norm = text.trim().lowercase(Locale.ROOT)
        return when {
            norm.startsWith("pesquisa") || norm.startsWith("busca") -> "PESQUISA" to text.trim()
            norm.contains("resumo") || norm.contains("briefing") -> "BRIEFING" to "Resumo do dia"
            norm.startsWith("monitor") -> "MONITOR" to text.trim()
            norm.contains("lembr") || norm.contains("agenda") -> "LEMBRETE" to text.trim()
            norm.contains("carro") || norm.contains("projeto") || norm.contains("motor") -> "MECANICA" to text.trim()
            else -> "CHAT" to text.trim()
        }
    }

    companion object {
        private const val GRAPH_BASE = "https://graph.facebook.com/v21.0"
    }
}
