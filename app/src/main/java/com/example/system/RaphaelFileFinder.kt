package com.example.system

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.text.Normalizer
import java.util.Locale

data class LocalMediaMatch(
    val name: String,
    val uriString: String,
    val mimeType: String,
    val folderName: String,
    val sizeBytes: Long,
    val isVideo: Boolean,
    val isAudio: Boolean,
    val isImage: Boolean,
    val score: Int
)

/**
 * Play-Policy compliant local file finder using Storage Access Framework (OpenDocumentTree).
 * Never requires READ_EXTERNAL_STORAGE or READ_MEDIA_VIDEO; searches inside any folder(s)
 * the user grants once via Android's system folder picker.
 */
object RaphaelFileFinder {

    private const val MAX_SCANNED_FILES = 900
    private const val MAX_DEPTH = 4
    private const val MAX_RESULTS = 24

    private val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "ts")
    private val audioExtensions = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus", "wma")
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    private val animeHints = listOf(
        "anime", "naruto", "shippuden", "boruto", "one piece", "onepiece",
        "dragon ball", "dbz", "dbs", "goku", "bleach", "jujutsu", "jjk",
        "demon slayer", "kimetsu", "attack on titan", "shingeki", "aot",
        "solo leveling", "hunter x hunter", "hxh", "my hero", "boku no hero",
        "tokyo revengers", "black clover", "blue lock", "chainsaw", "death note",
        "fullmetal", "fma", "jojo", "sao", "sword art", "overlord", "slime",
        "tensura", "rimuru", "raphael", "isekai", "manga", "ova", "sub pt",
        "dublado", "legendado", "episod", "ep ", "ep.", "s01e", "s02e", "s03e"
    )

    private val musicHints = listOf(
        "musica", "music", "audio", "som", "beat", "rap", "trap", "funk",
        "kizomba", "semba", "afrobeat", "gumbé", "gumbe", "kuduro", "remix", "album", "track"
    )

    fun searchInTree(
        context: Context,
        treeUriString: String,
        rawQuery: String,
        onlyVideos: Boolean = false,
        onlyAudio: Boolean = false
    ): List<LocalMediaMatch> {
        if (treeUriString.isBlank()) return emptyList()
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return emptyList()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()

        val normQuery = normalize(rawQuery)
        val queryTokens = extractMeaningfulTokens(normQuery)
        val wantsVideo = onlyVideos || normQuery.contains("video") || normQuery.contains("filme") ||
            normQuery.contains("serie") || normQuery.contains("anime") || normQuery.contains("episod")
        val wantsAudio = onlyAudio || normQuery.contains("musica") || normQuery.contains("audio") ||
            normQuery.contains("som") || normQuery.contains("cancao") || normQuery.contains("faixa")
        val wantsAnime = normQuery.contains("anime") || normQuery.contains("desenho")

        val matches = mutableListOf<LocalMediaMatch>()
        var scanned = 0

        fun scanDir(parentDocId: String, folderLabel: String, depth: Int) {
            if (depth > MAX_DEPTH || scanned >= MAX_SCANNED_FILES) return
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            }.getOrNull() ?: return

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            )

            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext() && scanned < MAX_SCANNED_FILES) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val displayName = cursor.getString(nameIdx) ?: continue
                        val mime = cursor.getString(mimeIdx) ?: ""
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            // Skip hidden/system dirs for speed.
                            if (!displayName.startsWith(".")) {
                                scanDir(docId, displayName, depth + 1)
                            }
                            continue
                        }

                        scanned++
                        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        val isVideo = mime.startsWith("video/") || ext in videoExtensions
                        val isAudio = mime.startsWith("audio/") || ext in audioExtensions
                        val isImage = mime.startsWith("image/") || ext in imageExtensions

                        if (onlyVideos && !isVideo) continue
                        if (onlyAudio && !isAudio) continue
                        if (wantsVideo && !wantsAudio && !isVideo && !normQuery.contains("arquivo")) continue
                        if (wantsAudio && !wantsVideo && !isAudio) continue

                        val hay = normalize("$folderLabel $displayName")
                        var score = 0

                        if (queryTokens.isEmpty()) {
                            if (isVideo || isAudio || isImage) score += 2
                        } else {
                            for (token in queryTokens) {
                                if (hay.contains(token)) score += 10
                            }
                        }

                        if (wantsAnime) {
                            if (animeHints.any { hay.contains(it) }) score += 18
                            if (isVideo) score += 4
                        }
                        if (wantsAudio && isAudio) {
                            score += 5
                            if (musicHints.any { hay.contains(it) }) score += 4
                        }
                        if (wantsVideo && isVideo) {
                            score += 5
                        }

                        if (score > 0 || (queryTokens.isEmpty() && (isVideo || isAudio))) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            matches.add(
                                LocalMediaMatch(
                                    name = displayName,
                                    uriString = fileUri.toString(),
                                    mimeType = mime.ifBlank {
                                        when {
                                            isVideo -> "video/*"
                                            isAudio -> "audio/*"
                                            isImage -> "image/*"
                                            else -> "*/*"
                                        }
                                    },
                                    folderName = folderLabel,
                                    sizeBytes = size,
                                    isVideo = isVideo,
                                    isAudio = isAudio,
                                    isImage = isImage,
                                    score = score
                                )
                            )
                        }
                    }
                }
            }
        }

        scanDir(rootDocId, "Pasta Principal", 0)
        return matches
            .sortedWith(compareByDescending<LocalMediaMatch> { it.score }.thenByDescending { it.sizeBytes })
            .take(MAX_RESULTS)
    }

    private fun extractMeaningfulTokens(normQuery: String): List<String> {
        val stopWords = setOf(
            "de", "do", "da", "dos", "das", "no", "na", "nos", "nas", "em", "um", "uma",
            "o", "a", "os", "as", "meu", "minha", "meus", "minhas", "para", "pra", "por",
            "procura", "procurar", "busca", "buscar", "encontra", "encontrar", "acha", "achar",
            "gerenciador", "arquivo", "arquivos", "pasta", "pastas", "video", "videos",
            "musica", "musicas", "audio", "toca", "tocar", "abre", "abrir", "mostra", "mostrar",
            "raphael", "vai", "vamos", "la", "ali", "quero", "ver"
        )
        return normQuery
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stopWords }
    }

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
    }
}
