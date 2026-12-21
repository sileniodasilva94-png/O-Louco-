package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ExtractedWebPage(
    val url: String,
    val title: String,
    val textSnippet: String,
    val domain: String,
    val ok: Boolean
)

data class FactConsensusReport(
    val scorePercent: Int,
    val label: String,
    val sourceCount: Int,
    val explanation: String
)

/**
 * Fetches readable text directly from HTTPS websites (so RAPHAEL reads pages without
 * kicking the user out to an external browser), resolves up to 4 real reference images
 * from free keyless sources (Wikimedia Commons, Wikipedia pageimages, Openverse),
 * and computes a transparent cross-source probability/consensus score.
 */
object WebContentExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchPageText(url: String, maxChars: Int = 2800): ExtractedWebPage = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        val domain = runCatching {
            android.net.Uri.parse(cleanUrl).host.orEmpty().removePrefix("www.")
        }.getOrDefault("")
        if (!cleanUrl.startsWith("https://")) {
            return@withContext ExtractedWebPage(cleanUrl, domain, "", domain, false)
        }
        runCatching {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 RaphaelAI/3.0")
                .header("Accept", "text/html,application/xhtml+xml,text/plain")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@runCatching ExtractedWebPage(cleanUrl, domain, "", domain, false)
                }
                val raw = resp.body?.string().orEmpty().take(180_000)
                if (raw.isBlank()) {
                    return@runCatching ExtractedWebPage(cleanUrl, domain, "", domain, false)
                }
                val title = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
                    .find(raw)?.groupValues?.getOrNull(1)
                    ?.let(::stripHtml)
                    .orEmpty()
                    .ifBlank { domain }
                val stripped = raw
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<noscript[\\s\\S]*?</noscript>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<svg[\\s\\S]*?</svg>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<!--[\\s\\S]*?-->"), " ")
                    .replace(Regex("<header[\\s\\S]*?</header>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<footer[\\s\\S]*?</footer>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<nav[\\s\\S]*?</nav>", RegexOption.IGNORE_CASE), " ")
                val text = stripHtml(stripped)
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(maxChars)
                ExtractedWebPage(cleanUrl, title, text, domain, text.length >= 80)
            }
        }.getOrElse {
            ExtractedWebPage(cleanUrl, domain, "", domain, false)
        }
    }

    suspend fun fetchTopPagesContent(urls: List<String>, maxPages: Int = 2): List<ExtractedWebPage> = coroutineScope {
        urls.filter { it.startsWith("https://") }
            .distinct()
            .take(maxPages)
            .map { u ->
                async {
                    withTimeoutOrNull(4500L) { fetchPageText(u, maxChars = 1400) }
                }
            }
            .awaitAll()
            .filterNotNull()
            .filter { it.ok }
    }

    /**
     * Resolves up to [limit] real, verifiable photographic/diagram image URLs
     * from Openverse, Wikimedia Commons, and Wikipedia (zero API key required).
     */
    suspend fun fetchReferenceImages(query: String, limit: Int = 4): List<String> = withContext(Dispatchers.IO) {
        val cleanQuery = query
            .replace(Regex("(?i)\\b(pesquisa|pesquisar|procura|procurar|busca|buscar|sobre|imagem|imagens|foto|fotos|me mostra|mostra|ultimas noticias|últimas notícias)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { query.trim() }
        if (cleanQuery.isBlank()) return@withContext emptyList()

        val found = LinkedHashSet<String>()
        coroutineScope {
            val wikiJob = async { withTimeoutOrNull(4000L) { fetchWikimediaImages(cleanQuery, limit * 2) }.orEmpty() }
            val wikiPageJob = async { withTimeoutOrNull(3500L) { fetchWikipediaPageImages(cleanQuery, "pt") }.orEmpty() }
            val wikiEnJob = async { withTimeoutOrNull(3500L) { fetchWikipediaPageImages(cleanQuery, "en") }.orEmpty() }
            val openverseJob = async { withTimeoutOrNull(4000L) { fetchOpenverseImages(cleanQuery, limit * 2) }.orEmpty() }

            listOf(
                wikiPageJob.await(),
                wikiEnJob.await(),
                openverseJob.await(),
                wikiJob.await()
            ).flatten().forEach { url ->
                if (isValidImageUrl(url) && found.size < limit) {
                    found.add(url)
                }
            }
        }
        found.toList().take(limit)
    }

    private fun fetchOpenverseImages(query: String, limit: Int): List<String> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.openverse.org/v1/images/?q=$encoded&page_size=${limit.coerceIn(4, 12)}"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RaphaelAI/3.0 (Android)")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("results") ?: return@runCatching emptyList()
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val thumb = obj.optString("thumbnail").trim()
                    val full = obj.optString("url").trim()
                    val chosen = when {
                        isValidImageUrl(thumb) -> thumb
                        isValidImageUrl(full) -> full
                        else -> ""
                    }
                    if (chosen.isNotBlank()) list.add(chosen)
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchWikimediaImages(query: String, limit: Int): List<String> {
        return runCatching {
            val encoded = URLEncoder.encode("$query filetype:bitmap", "UTF-8")
            val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6" +
                "&gsrsearch=$encoded&gsrlimit=${limit.coerceIn(4, 12)}&prop=imageinfo&iiprop=url|mime&iiurlwidth=640&format=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RaphaelAI/3.0 (Android)")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching emptyList()
                val keys = pages.keys()
                val list = mutableListOf<String>()
                while (keys.hasNext()) {
                    val p = pages.optJSONObject(keys.next()) ?: continue
                    val ii = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val mime = ii.optString("mime").lowercase(Locale.ROOT)
                    if (!mime.startsWith("image/") || mime.contains("svg")) continue
                    val thumb = ii.optString("thumburl").ifBlank { ii.optString("url") }.trim()
                    if (isValidImageUrl(thumb)) list.add(thumb)
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchWikipediaPageImages(query: String, lang: String): List<String> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://$lang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded" +
                "&gsrlimit=6&prop=pageimages&pithumbsize=640&format=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RaphaelAI/3.0 (Android)")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching emptyList()
                val keys = pages.keys()
                val list = mutableListOf<String>()
                while (keys.hasNext()) {
                    val p = pages.optJSONObject(keys.next()) ?: continue
                    val thumb = p.optJSONObject("thumbnail")?.optString("source").orEmpty().trim()
                    if (isValidImageUrl(thumb)) list.add(thumb)
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Resolves a real high-res PNG thumbnail URL from Wikimedia Commons for a file title
     * (used e.g. for downloading the real Guiné-Bissau map!).
     */
    suspend fun resolveCommonsImageUrl(fileTitle: String, widthPx: Int = 1200): String? = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(fileTitle, "UTF-8")
            val url = "https://commons.wikimedia.org/w/api.php?action=query&titles=$encoded" +
                "&prop=imageinfo&iiprop=url&iiurlwidth=$widthPx&format=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RaphaelAI/3.0 (Android)")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching null
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val p = pages.optJSONObject(keys.next()) ?: continue
                    val ii = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val thumb = ii.optString("thumburl").ifBlank { ii.optString("url") }.trim()
                    if (thumb.startsWith("https://")) return@runCatching thumb
                }
                null
            }
        }.getOrNull()
    }

    /**
     * Computes a deterministic cross-source probability/consensus index based on
     * source count, distinct domains, authoritative references, and keyword overlap.
     */
    fun computeConsensusProbability(query: String, snippets: List<String>, urls: List<String>): FactConsensusReport {
        val uniqueDomains = urls.mapNotNull { u ->
            runCatching { android.net.Uri.parse(u).host?.lowercase(Locale.ROOT)?.removePrefix("www.") }.getOrNull()
        }.distinct()
        val authoritativeDomains = uniqueDomains.count { d ->
            d.contains("wikipedia") || d.contains("gov") || d.contains(".edu") ||
                d.contains("bbc.") || d.contains("reuters") || d.contains("apnews") ||
                d.contains("who.int") || d.contains("un.org") || d.contains("nature.com") ||
                d.contains("dw.com") || d.contains("rtp.pt") || d.contains("aljazeera")
        }
        val keywords = query.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}0-9]+"))
            .filter { it.length >= 4 }
            .distinct()
        val matchingSnippets = if (keywords.isEmpty()) snippets.size else {
            snippets.count { s ->
                val lower = s.lowercase(Locale.ROOT)
                keywords.count { lower.contains(it) } >= (keywords.size / 2).coerceAtLeast(1)
            }
        }
        val overlapRatio = if (snippets.isEmpty()) 0f else matchingSnippets.toFloat() / snippets.size.toFloat()
        val score = (
            35 +
                (uniqueDomains.size * 10).coerceAtMost(30) +
                (authoritativeDomains * 10).coerceAtMost(20) +
                (overlapRatio * 15).toInt()
            ).coerceIn(25, 98)

        val label = when {
            score >= 82 -> "Alta Probabilidade / Consenso Forte"
            score >= 62 -> "Probabilidade Moderada / Confirmar Detalhes"
            else -> "Evidência Inicial / Fontes Limitadas"
        }
        val explanation = "$score% baseado em ${uniqueDomains.size} domínios distintos" +
            if (authoritativeDomains > 0) " ($authoritativeDomains fonte(s) de referência)." else "."
        return FactConsensusReport(score, label, uniqueDomains.size, explanation)
    }

    private fun isValidImageUrl(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val lower = url.lowercase(Locale.ROOT)
        if (lower.contains(".svg") || lower.contains("favicon") || lower.contains("icon") || lower.contains("logo_small")) {
            return false
        }
        return true
    }

    private fun stripHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
