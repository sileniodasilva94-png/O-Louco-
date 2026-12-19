package com.example.system

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.ai.WebContentExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads images, PDFs, audio, video, and the official Guiné-Bissau map using
 * Android DownloadManager and scoped MediaStore APIs (zero broad storage permissions).
 */
object RaphaelDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Official Wikimedia Commons Guiné-Bissau map titles (resolved dynamically to crisp PNG)
    private val guineaBissauMapCandidates = listOf(
        "File:Guinea-Bissau_-_Location_Map_(2013)_-_GNB_-_UNOCHA.svg",
        "File:Guinea-Bissau_location_map.svg",
        "File:LocationGuineaBissau.svg"
    )

    suspend fun resolveGuineaBissauMapUrl(): String? {
        for (title in guineaBissauMapCandidates) {
            val url = WebContentExtractor.resolveCommonsImageUrl(title, widthPx = 1400)
            if (!url.isNullOrBlank()) return url
        }
        return null
    }

    suspend fun downloadGuineaBissauMap(context: Context): Result<String> {
        val url = resolveGuineaBissauMapUrl()
            ?: return Result.failure(IllegalStateException("Não foi possível obter o mapa da Guiné-Bissau agora. Verifique a internet."))
        return downloadImageToGallery(context, url, "Mapa_Guine_Bissau_Raphael.png")
    }

    suspend fun downloadImageToGallery(
        context: Context,
        imageUrl: String,
        fileName: String = "Raphael_Img_${System.currentTimeMillis()}.jpg"
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!imageUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Link de imagem inválido (use HTTPS)."))
        }
        try {
            val req = Request.Builder()
                .url(imageUrl)
                .header("User-Agent", "RaphaelAI/3.0 (Android)")
                .get()
                .build()
            val bytes = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Erro HTTP ${resp.code} ao baixar imagem.")
                }
                resp.body?.bytes() ?: throw IllegalStateException("Imagem vazia.")
            }
            val mime = when {
                fileName.endsWith(".png", true) -> "image/png"
                fileName.endsWith(".webp", true) -> "image/webp"
                else -> "image/jpeg"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RaphaelAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Falha ao criar ficheiro na Galeria.")
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                Result.success("Imagem guardada na Galeria (Pictures/RaphaelAI/$fileName).")
            } else {
                // Fallback to app-scoped external pictures dir + DownloadManager notice
                enqueueDownload(context, imageUrl, fileName, Environment.DIRECTORY_PICTURES)
            }
        } catch (e: Exception) {
            // Fall back to DownloadManager if direct bytes download fails
            enqueueDownload(context, imageUrl, fileName, Environment.DIRECTORY_PICTURES)
        }
    }

    fun enqueueDownload(
        context: Context,
        url: String,
        fileName: String? = null,
        directory: String = Environment.DIRECTORY_DOWNLOADS
    ): Result<String> {
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Link inválido para download."))
        }
        return runCatching {
            val safeName = (fileName ?: Uri.parse(url).lastPathSegment ?: "raphael_download_${System.currentTimeMillis()}")
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(80)
                .ifBlank { "raphael_file_${System.currentTimeMillis()}" }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(safeName)
                .setDescription("Download iniciado pelo RAPHAEL AI")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalPublicDir(directory, safeName)
            dm.enqueue(request)
            "Download iniciado: $safeName (pasta Transferências / Notificações)."
        }
    }

    fun saveTextReportToCacheAndShareable(context: Context, title: String, content: String): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "relatorio" }
        val file = File(dir, "${safeName}_${System.currentTimeMillis()}.txt")
        file.writeText(content)
        return file
    }
}
