package com.example.openjarvis

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.net.URI
import java.util.Locale

data class DownloadEnqueueResult(
    val success: Boolean,
    val downloadId: Long = -1L,
    val fileName: String = "",
    val destinationLabel: String = "",
    val message: String = ""
)

/**
 * Real universal media & file downloader powered by Android's official DownloadManager.
 * Downloads videos, photos, images, audio, PDFs, or any HTTPS file straight to the
 * device's public Movies / Pictures / Music / Downloads folder with system progress
 * notification — zero broad storage permissions required on Android 10–16.
 */
object RaphaelUniversalDownloader {

    fun isSafeDownloadUrl(raw: String): Boolean {
        val clean = raw.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) return false
        return runCatching {
            val uri = URI(clean)
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            host.isNotBlank() &&
                host != "localhost" &&
                host != "127.0.0.1" &&
                !host.startsWith("10.") &&
                !host.startsWith("192.168.") &&
                host != "169.254.169.254"
        }.getOrDefault(false)
    }

    fun sanitizeFileName(rawName: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringBefore('?')
            .substringBefore('#')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.', '_')
        if (base.isBlank()) return "raphael_download_${System.currentTimeMillis()}"
        return base.take(90)
    }

    private fun destinationFor(fileName: String): Pair<String, String> {
        val lower = fileName.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm") || lower.endsWith(".mov") || lower.endsWith(".avi") ->
                Environment.DIRECTORY_MOVIES to "Vídeos (Movies)"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") ->
                Environment.DIRECTORY_PICTURES to "Imagens (Pictures)"
            lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".ogg") || lower.endsWith(".flac") ->
                Environment.DIRECTORY_MUSIC to "Músicas (Music)"
            else -> Environment.DIRECTORY_DOWNLOADS to "Downloads"
        }
    }

    fun enqueueDownload(
        context: Context,
        rawUrl: String,
        preferredName: String = ""
    ): DownloadEnqueueResult {
        val cleanUrl = rawUrl.trim()
        if (!isSafeDownloadUrl(cleanUrl)) {
            return DownloadEnqueueResult(
                success = false,
                message = "Use apenas links HTTPS públicos válidos (ex: https://...)."
            )
        }

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return DownloadEnqueueResult(success = false, message = "DownloadManager indisponível neste aparelho.")

        val safeName = sanitizeFileName(preferredName.ifBlank { cleanUrl })
        val (dirType, dirLabel) = destinationFor(safeName)

        return runCatching {
            val request = DownloadManager.Request(Uri.parse(cleanUrl))
                .setTitle("Raphael Download: $safeName")
                .setDescription("A guardar em $dirLabel")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(dirType, safeName)

            val id = dm.enqueue(request)
            DownloadEnqueueResult(
                success = true,
                downloadId = id,
                fileName = safeName,
                destinationLabel = dirLabel,
                message = "Download iniciado! \"$safeName\" está a ser guardado em $dirLabel (veja o progresso na barra de notificações)."
            )
        }.getOrElse { err ->
            DownloadEnqueueResult(
                success = false,
                message = "Não foi possível iniciar o download: ${err.message?.take(90) ?: "verifique o link"}."
            )
        }
    }
}
