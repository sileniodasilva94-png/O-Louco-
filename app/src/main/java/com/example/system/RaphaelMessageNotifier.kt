package com.example.system

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.voice.RaphaelVoiceService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicInteger

data class SentMessageAlert(
    val id: Int,
    val channel: String,
    val recipient: String,
    val preview: String,
    val success: Boolean,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Posts high-priority Android notifications, in-app alerts, Toast messages, and optional
 * short spoken confirmations whenever RAPHAEL sends (or fails to send) a message.
 */
object RaphaelMessageNotifier {
    const val CHANNEL_SENT_ID = "raphael_sent_messages_channel"
    const val ACTION_SMS_SENT = "com.example.system.ACTION_SMS_SENT"
    const val EXTRA_RECIPIENT = "extra_recipient"
    const val EXTRA_PREVIEW = "extra_preview"
    const val EXTRA_PART_INDEX = "extra_part_index"
    const val EXTRA_PART_COUNT = "extra_part_count"

    private val notificationIdSeq = AtomicInteger(4200)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _alerts = MutableSharedFlow<SentMessageAlert>(extraBufferCapacity = 16)
    val alerts: SharedFlow<SentMessageAlert> = _alerts.asSharedFlow()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_SENT_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_SENT_ID,
                    "Mensagens Enviadas (Raphael)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisa quando uma mensagem por WhatsApp ou SMS é enviada ou falha."
                    enableVibration(true)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun notifyMessageStatus(
        context: Context,
        channel: String,
        recipient: String,
        preview: String,
        success: Boolean,
        detail: String = "",
        speakConfirmation: Boolean = true
    ) {
        val appCtx = context.applicationContext
        val cleanRecipient = recipient.trim().ifBlank { "contacto" }
        val shortPreview = preview.trim().take(90)
        val notifId = notificationIdSeq.incrementAndGet()

        val title = if (success) {
            "Mensagem enviada ($channel)"
        } else {
            "Falha ao enviar ($channel)"
        }
        val body = buildString {
            if (success) {
                append("Para: $cleanRecipient")
                if (shortPreview.isNotBlank()) append(" — \"$shortPreview\"")
            } else {
                append("Não foi possível enviar para $cleanRecipient")
                if (detail.isNotBlank()) append(": $detail")
            }
        }

        _alerts.tryEmit(
            SentMessageAlert(
                id = notifId,
                channel = channel,
                recipient = cleanRecipient,
                preview = shortPreview,
                success = success,
                detail = detail.ifBlank { body }
            )
        )

        ensureChannel(appCtx)
        runCatching {
            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val pi = PendingIntent.getActivity(
                appCtx,
                notifId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(appCtx, CHANNEL_SENT_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(notifId, notification)
        }

        mainHandler.post {
            runCatching {
                Toast.makeText(appCtx, "$title: $cleanRecipient", Toast.LENGTH_SHORT).show()
            }
        }

        if (speakConfirmation) {
            val spoken = if (success) {
                "Mensagem enviada por $channel para $cleanRecipient."
            } else {
                "Atenção: não consegui enviar a mensagem por $channel para $cleanRecipient."
            }
            RaphaelVoiceService.speak(appCtx, spoken)
        }
    }
}

/**
 * Receives real carrier confirmation for background SMS sends dispatched via [SmsManager].
 */
class RaphaelSmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != RaphaelMessageNotifier.ACTION_SMS_SENT) return
        val recipient = intent.getStringExtra(RaphaelMessageNotifier.EXTRA_RECIPIENT).orEmpty()
        val preview = intent.getStringExtra(RaphaelMessageNotifier.EXTRA_PREVIEW).orEmpty()
        val partIndex = intent.getIntExtra(RaphaelMessageNotifier.EXTRA_PART_INDEX, 0)
        val partCount = intent.getIntExtra(RaphaelMessageNotifier.EXTRA_PART_COUNT, 1)

        // For multipart SMS, only alert once on the last part (or immediately on any failure).
        val ok = resultCode == Activity.RESULT_OK
        if (ok && partIndex < partCount - 1) return

        val errDetail = when (resultCode) {
            Activity.RESULT_OK -> ""
            SmsManager.RESULT_ERROR_NO_SERVICE -> "sem rede móvel"
            SmsManager.RESULT_ERROR_RADIO_OFF -> "modo avião ou rede desligada"
            SmsManager.RESULT_ERROR_NULL_PDU -> "erro técnico de PDU"
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "operadora recusou ou sem saldo"
            else -> "código $resultCode"
        }

        RaphaelMessageNotifier.notifyMessageStatus(
            context = context,
            channel = "SMS",
            recipient = recipient,
            preview = preview,
            success = ok,
            detail = errDetail,
            speakConfirmation = true
        )
    }
}
