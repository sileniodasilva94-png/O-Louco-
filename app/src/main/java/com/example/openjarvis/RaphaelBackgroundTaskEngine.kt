package com.example.openjarvis

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Executes scheduled or background Raphael tasks even when the app is closed or minimized.
 * Runs OpenJarvis Cloud Brain queries, universal HTTPS downloads, briefings, and updates
 * the local task queue + high-priority Android notification with the real result.
 */
class RaphaelBackgroundTaskReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID).orEmpty()
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Tarefa Raphael"
        val taskCommand = intent.getStringExtra(EXTRA_TASK_COMMAND).orEmpty()
        val taskType = intent.getStringExtra(EXTRA_TASK_TYPE) ?: "AI"
        if (taskCommand.isBlank()) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = OpenJarvisStore(context)
                val cfg = store.loadConfig()
                val skills = store.loadSkills().filter { it.enabled }

                val resultPair = when {
                    taskType == "DOWNLOAD" || OpenJarvisActionPlanner.isDownloadRequest(taskCommand) -> {
                        val url = OpenJarvisActionPlanner.extractFirstHttpsUrl(taskCommand) ?: taskCommand
                        val dl = RaphaelUniversalDownloader.enqueueDownload(context, url)
                        dl.message to if (dl.success) "FEITO" else "ERRO"
                    }
                    else -> {
                        val plan = OpenJarvisActionPlanner.plan(
                            prompt = taskCommand,
                            config = cfg,
                            enabledSkills = skills,
                            memoriesSummary = emptyList(),
                            activeProject = store.loadProjects().firstOrNull()
                        )
                        val brain = OpenJarvisCloudBrain(context)
                        val reply = brain.ask(taskCommand, plan, cfg)
                        reply.text to if (reply.success) "FEITO" else "ERRO"
                    }
                }
                val (resultText, status) = resultPair

                // Update stored task queue status
                if (taskId.isNotBlank()) {
                    val updated = store.loadTasks().map { t ->
                        if (t.id == taskId) t.copy(status = status, result = resultText.take(240)) else t
                    }
                    store.saveTasks(updated)
                }

                postResultNotification(context, taskTitle, resultText.take(400))
            } catch (e: Exception) {
                val errMsg = e.message?.take(180) ?: "Não foi possível concluir em segundo plano."
                if (taskId.isNotBlank()) {
                    runCatching {
                        val store = OpenJarvisStore(context)
                        val updated = store.loadTasks().map { t ->
                            if (t.id == taskId) t.copy(status = "ERRO", result = errMsg) else t
                        }
                        store.saveTasks(updated)
                    }
                }
                postResultNotification(context, "Falha: $taskTitle", errMsg)
            } finally {
                pending.finish()
            }
        }
    }

    private fun postResultNotification(context: Context, title: String, body: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Tarefas em Segundo Plano",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Resultados das tarefas executadas pelo Raphael fora do aplicativo"
                }
            )
        }
        val openIntent = Intent(context, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            context,
            (System.currentTimeMillis() and 0x7FFF).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .build()

        runCatching {
            nm.notify((System.currentTimeMillis() and 0x7FFF).toInt(), notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "raphael_bg_tasks_channel"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_TASK_COMMAND = "extra_task_command"
        const val EXTRA_TASK_TYPE = "extra_task_type"
    }
}

object RaphaelBackgroundScheduler {
    fun scheduleTask(
        context: Context,
        taskId: String,
        title: String,
        command: String,
        taskType: String = "AI",
        delayMinutes: Int = 1
    ): Result<String> = runCatching {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: throw IllegalStateException("AlarmManager indisponível.")
        val triggerAt = System.currentTimeMillis() + (delayMinutes.coerceAtLeast(1) * 60_000L)
        val intent = Intent(context, RaphaelBackgroundTaskReceiver::class.java).apply {
            putExtra(RaphaelBackgroundTaskReceiver.EXTRA_TASK_ID, taskId)
            putExtra(RaphaelBackgroundTaskReceiver.EXTRA_TASK_TITLE, title)
            putExtra(RaphaelBackgroundTaskReceiver.EXTRA_TASK_COMMAND, command)
            putExtra(RaphaelBackgroundTaskReceiver.EXTRA_TASK_TYPE, taskType)
        }
        val requestCode = (taskId.hashCode() and 0x7FFFFFFF) % 60_000
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        "Agendada para executar em $delayMinutes min mesmo fora do app."
    }
}
