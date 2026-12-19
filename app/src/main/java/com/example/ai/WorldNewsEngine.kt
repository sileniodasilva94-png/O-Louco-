package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WorldNewsArticle(
    val title: String,
    val url: String,
    val source: String,
    val category: String,
    val publishedAt: String,
    val summary: String = ""
)

data class WorldNewsReport(
    val articles: List<WorldNewsArticle>,
    val categorySummary: Map<String, Int>,
    val formattedText: String,
    val imageUrls: List<String> = emptyList()
)

/**
 * Fetches live worldwide news via zero-key HTTPS RSS feeds covering
 * Global Conflicts/Geopolitics, Technology/AI, Africa/Guinea-Bissau/Lusofonia, and Science/Economy.
 */
object WorldNewsEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private data class FeedSpec(val category: String, val url: String, val fallbackSource: String)

    private fun defaultFeeds(): List<FeedSpec> = listOf(
        FeedSpec(
            category = "Mundo & Guerras",
            url = "https://news.google.com/rss/search?q=mundo+guerra+geopolitica+conflito+ONU&hl=pt-PT&gl=PT&ceid=PT:pt-150",
            fallbackSource = "Google News Mundo"
        ),
        FeedSpec(
            category = "Tecnologia & IA",
            url = "https://news.google.com/rss/search?q=inteligencia+artificial+tecnologia+smartphones+ciencia&hl=pt-PT&gl=PT&ceid=PT:pt-150",
            fallbackSource = "Google News Tech"
        ),
        FeedSpec(
            category = "Guiné-Bissau & África",
            url = "https://news.google.com/rss/search?q=%22Guine-Bissau%22+OR+%22Guinea-Bissau%22+OR+Africa+Lusofonia&hl=pt-PT&gl=PT&ceid=PT:pt-150",
            fallbackSource = "Google News África"
        ),
        FeedSpec(
            category = "Economia & Global",
            url = "https://news.google.com/rss/search?q=economia+mundial+energia+mercados+financas&hl=pt-PT&gl=PT&ceid=PT:pt-150",
            fallbackSource = "Google News Economia"
        ),
        FeedSpec(
            category = "BBC Mundo",
            url = "https://feeds.bbci.co.uk/portuguese/rss.xml",
            fallbackSource = "BBC Brasil"
        )
    )

    fun isWorldNewsRequest(text: String): Boolean {
        val norm = text.lowercase()
        val triggers = listOf(
            "últimas notícias", "ultimas noticias", "notícias do mundo", "noticias do mundo",
            "me mostra as notícias", "me mostra as noticias", "atualizações", "atualizacoes",
            "notícias de guerra", "noticias de guerra", "guerra hoje", "notícias de tecnologia",
            "noticias de tecnologia", "resumo do mundo", "o que aconteceu no mundo",
            "notícias mundiais", "noticias mundiais", "notícias atuais", "noticias atuais",
            "manchetes", "breaking news", "world news"
        )
        return triggers.any { norm.contains(it) }
    }

    suspend fun fetchWorldNews(
        topicFilter: String = "",
        maxPerFeed: Int = 4,
        includeImages: Boolean = true
    ): WorldNewsReport = withContext(Dispatchers.IO) {
        val feeds = if (topicFilter.isNotBlank()) {
            val encoded = URLEncoder.encode(topicFilter, "UTF-8")
            listOf(
                FeedSpec(
                    category = "Destaque: $topicFilter",
                    url = "https://news.google.com/rss/search?q=$encoded&hl=pt-PT&gl=PT&ceid=PT:pt-150",
                    fallbackSource = "Google News"
                ),
                FeedSpec(
                    category = "Cobertura Global",
                    url = "https://news.google.com/rss/search?q=$encoded&hl=en-US&gl=US&ceid=US:en",
                    fallbackSource = "Global RSS"
                )
            ) + defaultFeeds().take(2)
        } else {
            defaultFeeds()
        }

        val fetchedLists = coroutineScope {
            feeds.map { spec ->
                async { fetchSingleFeed(spec, maxPerFeed) }
            }.awaitAll()
        }

        val deduped = LinkedHashMap<String, WorldNewsArticle>()
        fetchedLists.flatten().forEach { article ->
            val key = article.title.lowercase().take(55)
            if (key.isNotBlank() && !deduped.containsKey(key)) {
                deduped[key] = article
            }
        }
        val articles = deduped.values.toList()
        val counts = articles.groupingBy { it.category }.eachCount()

        val sb = StringBuilder()
        if (articles.isEmpty()) {
            sb.append("Não consegui obter manchetes em tempo real agora. Verifique a ligação à internet e tente novamente.")
        } else {
            sb.append("Panorama Mundial em Tempo Real (${articles.size} manchetes de ${counts.size} frentes):\n\n")
            val grouped = articles.groupBy { it.category }
            grouped.forEach { (cat, list) ->
                sb.append("【 $cat 】\n")
                list.forEachIndexed { idx, a ->
                    sb.append("${idx + 1}. ${a.title}\n")
                    val meta = listOfNotNull(
                        a.source.takeIf { it.isNotBlank() },
                        a.publishedAt.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) sb.append("   Fonte: $meta\n")
                    if (a.url.isNotBlank()) sb.append("   ${a.url}\n")
                }
                sb.append("\n")
            }
            sb.append("Toque em 'Ler no App' para abrir qualquer artigo sem sair do RAPHAEL.")
        }

        val imageQuery = topicFilter.ifBlank { "world news diplomacy technology earth" }
        val images = if (includeImages) {
            runCatching { WebContentExtractor.fetchReferenceImages(imageQuery, limit = 4) }
                .getOrDefault(emptyList())
        } else emptyList()

        WorldNewsReport(
            articles = articles,
            categorySummary = counts,
            formattedText = sb.toString().trim(),
            imageUrls = images
        )
    }

    private fun fetchSingleFeed(spec: FeedSpec, limit: Int): List<WorldNewsArticle> {
        return runCatching {
            val req = Request.Builder()
                .url(spec.url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 12) RaphaelAI/3.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) return@runCatching emptyList()
                parseRssXml(xml, spec.category, spec.fallbackSource, limit)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseRssXml(
        xml: String,
        category: String,
        fallbackSource: String,
        limit: Int
    ): List<WorldNewsArticle> {
        val out = mutableListOf<WorldNewsArticle>()
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var event = parser.eventType
        var insideItem = false
        var title = ""
        var link = ""
        var source = ""
        var pubDate = ""
        var desc = ""

        while (event != XmlPullParser.END_DOCUMENT && out.size < limit) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name?.lowercase()) {
                        "item", "entry" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            source = ""
                            pubDate = ""
                            desc = ""
                        }
                        "title" -> if (insideItem) title = safeNextText(parser)
                        "link" -> if (insideItem) {
                            val href = parser.getAttributeValue(null, "href")
                            link = if (!href.isNullOrBlank()) href else safeNextText(parser)
                        }
                        "source" -> if (insideItem) source = safeNextText(parser)
                        "pubdate", "updated", "published" -> if (insideItem) pubDate = safeNextText(parser)
                        "description", "summary" -> if (insideItem) desc = cleanHtmlText(safeNextText(parser)).take(200)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (insideItem && (parser.name?.equals("item", true) == true || parser.name?.equals("entry", true) == true)) {
                        insideItem = false
                        val cleanTitle = cleanHtmlText(title)
                            .substringBeforeLast(" - ")
                            .ifBlank { cleanHtmlText(title) }
                        val resolvedSource = source.ifBlank {
                            if (title.contains(" - ")) title.substringAfterLast(" - ").trim() else fallbackSource
                        }
                        val shortDate = pubDate.take(16).trim()
                        if (cleanTitle.isNotBlank() && link.startsWith("http")) {
                            out.add(
                                WorldNewsArticle(
                                    title = cleanTitle,
                                    url = link.trim(),
                                    source = resolvedSource,
                                    category = category,
                                    publishedAt = shortDate,
                                    summary = desc
                                )
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return runCatching { parser.nextText().orEmpty() }.getOrDefault("")
    }

    private fun cleanHtmlText(raw: String): String {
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
