package com.example.maps

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GeoThemeMapItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val wikiFileOrQuery: String,
    val fallbackCityQuery: String,
    val isExactWikiFile: Boolean = true
)

object GeoThemesCatalog {

    val themes: List<GeoThemeMapItem> = listOf(
        GeoThemeMapItem(
            id = "guine_bissau",
            title = "Guiné-Bissau Oficial",
            subtitle = "Regiões, ilhas Bijagós e capital Bissau",
            category = "País",
            wikiFileOrQuery = "File:Guinea-Bissau_location_map.svg",
            fallbackCityQuery = "Bissau Guiné-Bissau",
            isExactWikiFile = true
        ),
        GeoThemeMapItem(
            id = "world_political",
            title = "Mapa-Múndi Político",
            subtitle = "Todos os países e fronteiras atuais do planeta",
            category = "Mundial",
            wikiFileOrQuery = "File:World_map_blank_without_borders.svg",
            fallbackCityQuery = "Political world map countries",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "world_physical",
            title = "Mapa-Múndi Físico",
            subtitle = "Relevo, cadeias montanhosas, desertos e oceanos",
            category = "Físico",
            wikiFileOrQuery = "Physical world map relief continents",
            fallbackCityQuery = "Physical world map relief continents",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "west_africa",
            title = "África Ocidental",
            subtitle = "Guiné-Bissau, Senegal, Cabo Verde, Guiné, Mali e vizinhos",
            category = "Região",
            wikiFileOrQuery = "West Africa political map",
            fallbackCityQuery = "West Africa political map",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "cplp",
            title = "Países Lusófonos (CPLP)",
            subtitle = "Guiné-Bissau, Angola, Cabo Verde, Brasil, Portugal, Moçambique",
            category = "Temático",
            wikiFileOrQuery = "Community of Portuguese Language Countries map",
            fallbackCityQuery = "CPLP map Portuguese language countries",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "timezones",
            title = "Fusos Horários Globais",
            subtitle = "Diferença horária mundial em UTC",
            category = "Temático",
            wikiFileOrQuery = "World time zones map",
            fallbackCityQuery = "World time zones map",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "climate_biomes",
            title = "Clima & Biomas (Köppen)",
            subtitle = "Florestas tropicais, savanas, desertos e zonas polares",
            category = "Clima",
            wikiFileOrQuery = "Koppen-Geiger climate classification world map",
            fallbackCityQuery = "Koppen climate classification world map",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "brazil_portugal",
            title = "Brasil & Regiões",
            subtitle = "Estados, fronteiras e bacias hidrográficas do Brasil",
            category = "País",
            wikiFileOrQuery = "Brazil political map states",
            fallbackCityQuery = "Brasilia Brazil",
            isExactWikiFile = false
        ),
        GeoThemeMapItem(
            id = "portugal_districts",
            title = "Portugal & Ilhas",
            subtitle = "Distritos continentais, Açores e Madeira",
            category = "País",
            wikiFileOrQuery = "Portugal districts map",
            fallbackCityQuery = "Lisboa Portugal",
            isExactWikiFile = false
        )
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun resolveMapImageUrl(item: GeoThemeMapItem): String? = withContext(Dispatchers.IO) {
        if (item.isExactWikiFile) {
            fetchExactFileThumb(item.wikiFileOrQuery)?.let { return@withContext it }
        }
        searchCommonsMapImage(item.wikiFileOrQuery)
            ?: searchCommonsMapImage(item.fallbackCityQuery)
    }

    private fun fetchExactFileThumb(fileTitle: String): String? = runCatching {
        val enc = URLEncoder.encode(fileTitle, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&titles=$enc&prop=imageinfo&iiprop=url&iiurlwidth=1280&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "RaphaelAI/3.4 (Android; Silenio da Silva)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val root = JSONObject(resp.body?.string().orEmpty())
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching null
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val infoArr = page.optJSONArray("imageinfo") ?: continue
                val info = infoArr.optJSONObject(0) ?: continue
                val thumb = info.optString("thumburl")
                if (thumb.startsWith("https://")) return@runCatching thumb
                val full = info.optString("url")
                if (full.startsWith("https://") && !full.endsWith(".svg", ignoreCase = true)) {
                    return@runCatching full
                }
            }
            null
        }
    }.getOrNull()

    private fun searchCommonsMapImage(query: String): String? = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=6&gsrsearch=$enc&prop=imageinfo&iiprop=url|mime&iiurlwidth=1280&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "RaphaelAI/3.4 (Android; Silenio da Silva)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val root = JSONObject(resp.body?.string().orEmpty())
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching null
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val title = page.optString("title").lowercase()
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime").lowercase()
                if (!mime.startsWith("image/")) continue
                val thumb = info.optString("thumburl")
                if (thumb.startsWith("https://") && (title.contains("map") || title.contains("mapa") || title.contains("world") || title.contains("africa") || title.contains("koppen") || title.contains("time") || title.contains("portugal") || title.contains("brazil") || title.contains("cplp"))) {
                    return@runCatching thumb
                }
                val full = info.optString("url")
                if (full.startsWith("https://") && (mime == "image/png" || mime == "image/jpeg")) {
                    return@runCatching full
                }
            }
            null
        }
    }.getOrNull()
}
