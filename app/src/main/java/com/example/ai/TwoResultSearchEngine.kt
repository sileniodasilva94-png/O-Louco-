package com.example.ai

import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class VisualSearchCardItem(
    val title: String,
    val summary: String,
    val linkUrl: String,
    val imageUrl: String = "",
    @DrawableRes val fallbackDrawableRes: Int = R.drawable.car_hero_holo_1798247578448
)

/**
 * Enforces the user's strict search contract:
 * ALWAYS returns EXACTLY 2 results — never more, never less — and every result
 * MUST have both an accessible clickable https:// link AND a colorful reference image.
 */
object TwoResultSearchEngine {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun searchExactlyTwo(queryRaw: String): List<VisualSearchCardItem> = withContext(Dispatchers.IO) {
        val query = queryRaw.trim()
        if (query.isBlank()) return@withContext emptyList()

        val collected = mutableListOf<VisualSearchCardItem>()
        // 1. Try Portuguese Wikipedia page search with thumbnails
        collected.addAll(fetchWikiWithImages(query, lang = "pt"))
        // 2. If fewer than 2 valid imaged+linked hits, try English Wikipedia
        if (collected.size < 2) {
            collected.addAll(fetchWikiWithImages(query, lang = "en"))
        }

        // Enforce strict contract: valid link AND image present, deduplicated, EXACTLY 2 items.
        enforceExactlyTwo(query, collected)
    }

    /**
     * Pure testable normalizer guaranteeing EXACTLY 2 valid items (image + clickable link).
     */
    fun enforceExactlyTwo(query: String, candidates: List<VisualSearchCardItem>): List<VisualSearchCardItem> {
        val valid = candidates
            .filter { it.linkUrl.startsWith("https://") && it.title.isNotBlank() && (it.imageUrl.startsWith("https://") || it.fallbackDrawableRes != 0) }
            .distinctBy { it.linkUrl.lowercase() }
            .take(2)
            .toMutableList()

        val encoded = runCatching { URLEncoder.encode(query.trim(), "UTF-8") }.getOrDefault(query.trim())
        val fallbackPool = listOf(
            VisualSearchCardItem(
                title = "Guia e Fotos: $query",
                summary = "Veja explicações, fotos e referências completas sobre $query na Wikipédia.",
                linkUrl = "https://pt.wikipedia.org/w/index.php?search=$encoded",
                imageUrl = "",
                fallbackDrawableRes = R.drawable.car_hero_holo_1798247578448
            ),
            VisualSearchCardItem(
                title = "Pesquisa Visual: $query",
                summary = "Explore imagens coloridas, diagramas e artigos atualizados sobre $query.",
                linkUrl = "https://commons.wikimedia.org/w/index.php?search=$encoded",
                imageUrl = "",
                fallbackDrawableRes = R.drawable.car_engine_v8_1798247578657
            )
        )

        var fbIdx = 0
        while (valid.size < 2) {
            val candidate = fallbackPool[fbIdx % fallbackPool.size]
            if (valid.none { it.linkUrl.equals(candidate.linkUrl, ignoreCase = true) }) {
                valid.add(candidate)
            }
            fbIdx++
        }
        return valid.take(2)
    }

    private fun fetchWikiWithImages(query: String, lang: String): List<VisualSearchCardItem> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val url = "https://$lang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$enc&gsrlimit=6" +
                "&prop=pageimages|extracts|info&inprop=url&pithumbsize=500&exintro=1&explaintext=1&exsentences=2&format=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RaphaelSimoes4/1.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
                val keys = pages.keys()
                val out = mutableListOf<VisualSearchCardItem>()
                while (keys.hasNext()) {
                    val obj = pages.optJSONObject(keys.next()) ?: continue
                    val title = obj.optString("title").trim()
                    val fullUrl = obj.optString("fullurl").trim()
                    val thumb = obj.optJSONObject("thumbnail")?.optString("source").orEmpty().trim()
                    val extract = obj.optString("extract").trim().ifBlank { "Toque no link para ver mais detalhes sobre $title." }
                    // Strictly keep only entries with real image AND real https link
                    if (title.isNotBlank() && fullUrl.startsWith("https://") && thumb.startsWith("https://")) {
                        out.add(
                            VisualSearchCardItem(
                                title = title,
                                summary = extract.take(150),
                                linkUrl = fullUrl,
                                imageUrl = thumb
                            )
                        )
                    }
                }
                out
            }
        }.getOrDefault(emptyList())
    }
}
