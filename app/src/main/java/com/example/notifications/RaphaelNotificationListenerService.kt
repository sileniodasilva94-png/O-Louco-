package com.example.notifications

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.core.ActionExecutionResult
import com.example.core.CapturedNotification
import com.example.core.NotificationReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class CachedReplyAction(
    val pendingIntent: android.app.PendingIntent,
    val remoteInputs: Array<RemoteInput>
)

object RaphaelNotificationStore {
    private val _notifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
    val notifications: StateFlow<List<CapturedNotification>> = _notifications.asStateFlow()

    private val _importantAlerts = kotlinx.coroutines.flow.MutableSharedFlow<CapturedNotification>(extraBufferCapacity = 16)
    val importantAlerts: kotlinx.coroutines.flow.SharedFlow<CapturedNotification> = _importantAlerts

    private val replyActions = ConcurrentHashMap<String, CachedReplyAction>()

    fun isSensitiveNotificationText(text: String): Boolean {
        val lower = text.lowercase()
        val sensitiveTokens = listOf(
            "senha", "password", "palavras-passe", "palavra-passe",
            "código", "codigo", "otp", "pin ", " pin", "token",
            "verificação", "verificacao", "verification", "2fa", "passcode"
        )
        return sensitiveTokens.any { lower.contains(it) }
    }

    fun addOrUpdate(item: CapturedNotification, replyAction: CachedReplyAction? = null) {
        val current = _notifications.value.filterNot { it.key == item.key }
        _notifications.value = (listOf(item) + current).take(60)
        if (replyAction != null) {
            replyActions[item.key] = replyAction
        } else {
            replyActions.remove(item.key)
        }
        if (item.isImportant && item.text.isNotBlank() && !isSensitiveNotificationText("${item.title} ${item.text}")) {
            _importantAlerts.tryEmit(item)
        }
    }

    fun removeByKey(key: String) {
        _notifications.value = _notifications.value.filterNot { it.key == key }
        replyActions.remove(key)
    }

    fun clear() {
        _notifications.value = emptyList()
        replyActions.clear()
    }

    fun sendReply(context: Context, key: String, replyText: String): ActionExecutionResult {
        val cached = replyActions[key]
            ?: return ActionExecutionResult(false, "Esta notificação não permite resposta direta automática.")
        if (replyText.isBlank()) {
            return ActionExecutionResult(false, "Escreva ou diga o texto da resposta.")
        }
        val notifMeta = _notifications.value.firstOrNull { it.key == key }
        val channelName = notifMeta?.appName?.ifBlank { "Mensagem" } ?: "Mensagem"
        val recipientName = notifMeta?.title?.ifBlank { channelName } ?: channelName
        return runCatching {
            val fillIntent = Intent()
            val bundle = Bundle()
            for (input in cached.remoteInputs) {
                bundle.putCharSequence(input.resultKey, replyText.trim())
            }
            RemoteInput.addResultsToIntent(cached.remoteInputs, fillIntent, bundle)
            cached.pendingIntent.send(context, 0, fillIntent)
            com.example.system.RaphaelMessageNotifier.notifyMessageStatus(
                context = context,
                channel = channelName,
                recipient = recipientName,
                preview = replyText.trim(),
                success = true,
                speakConfirmation = true
            )
            ActionExecutionResult(true, "Resposta enviada para $recipientName ($channelName). Confirmação notificada.")
        }.getOrElse { e ->
            val reason = e.localizedMessage ?: "notificação expirada"
            com.example.system.RaphaelMessageNotifier.notifyMessageStatus(
                context = context,
                channel = channelName,
                recipient = recipientName,
                preview = replyText.trim(),
                success = false,
                detail = reason,
                speakConfirmation = true
            )
            ActionExecutionResult(false, "Não foi possível enviar a resposta ($reason). Abra a aplicação para responder.")
        }
    }

    fun findLatestReplyable(keyword: String): CapturedNotification? {
        val clean = keyword.lowercase().trim()
        return _notifications.value.firstOrNull { n ->
            n.canReply && (
                clean.isBlank() ||
                    n.appName.lowercase().contains(clean) ||
                    n.packageName.lowercase().contains(clean) ||
                    n.title.lowercase().contains(clean)
                )
        }
    }

    fun isEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val cn = ComponentName(context, RaphaelNotificationListenerService::class.java)
        return flat.split(":").any { it.equals(cn.flattenToString(), ignoreCase = true) }
    }
}

class RaphaelNotificationReaderImpl(private val context: Context) : NotificationReader {
    override fun isNotificationAccessEnabled(): Boolean =
        RaphaelNotificationStore.isEnabled(context)

    override fun getCapturedNotifications(): List<CapturedNotification> =
        RaphaelNotificationStore.notifications.value

    override fun summarizeNotifications(filterPackageKeyword: String): String {
        val all = getCapturedNotifications()
        if (!isNotificationAccessEnabled()) {
            return "O acesso às notificações ainda não está ativado nas definições do Android."
        }
        val cleanFilter = filterPackageKeyword.lowercase().trim()
        val list = if (cleanFilter.isBlank()) {
            all
        } else {
            all.filter {
                it.appName.lowercase().contains(cleanFilter) ||
                    it.packageName.lowercase().contains(cleanFilter) ||
                    it.title.lowercase().contains(cleanFilter)
            }
        }
        if (list.isEmpty()) {
            return if (cleanFilter.isBlank()) {
                "Não existem novas notificações capturadas neste momento."
            } else {
                "Não existem notificações recentes de \"$filterPackageKeyword\"."
            }
        }
        val important = list.filter { it.isImportant }
        val header = "Existem ${list.size} notificações recentes (${important.size} prioritárias):\n"
        val preview = list.take(6).joinToString("\n") { n ->
            val tag = if (n.isImportant) "[IMPORTANTE] " else ""
            val replyHint = if (n.canReply) " [Resposta direta]" else ""
            "• $tag${n.appName}$replyHint: ${n.title} — ${n.text.take(100)}"
        }
        return header + preview
    }

    override fun replyToNotification(key: String, replyText: String): ActionExecutionResult =
        RaphaelNotificationStore.sendReply(context, key, replyText)

    override fun clearCapturedNotifications() {
        RaphaelNotificationStore.clear()
    }
}

class RaphaelNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(sbn.packageName)

        val lower = "$title $text ${sbn.packageName}".lowercase()
        val isImportant = notification.category in setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_MESSAGE,
            Notification.CATEGORY_ALARM,
            Notification.CATEGORY_EVENT,
            Notification.CATEGORY_EMAIL
        ) || lower.contains("urgente") || lower.contains("banco") || lower.contains("reuni") ||
            lower.contains("chamada") || lower.contains("whatsapp") || lower.contains("gmail")

        val replyAction = notification.actions?.firstNotNullOfOrNull { action ->
            val inputs = action.remoteInputs
            val pi = action.actionIntent
            if (!inputs.isNullOrEmpty() && pi != null) {
                CachedReplyAction(pi, inputs)
            } else null
        }

        RaphaelNotificationStore.addOrUpdate(
            item = CapturedNotification(
                key = sbn.key,
                appName = appLabel,
                packageName = sbn.packageName,
                title = title.ifBlank { appLabel },
                text = text,
                timestamp = sbn.postTime,
                isImportant = isImportant,
                canReply = replyAction != null
            ),
            replyAction = replyAction
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        RaphaelNotificationStore.removeByKey(sbn.key)
    }
}
