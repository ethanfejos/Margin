package app.margin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SearchResult(
    val title: String,
    val author: String,
    val coverUrl: String?,
    val pages: Int?,
    val year: Int?,
)

/** Title search against Open Library (free, no key). */
object BookSearch {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val url = URL(
            "https://openlibrary.org/search.json?q=$q&limit=25" +
                "&fields=title,author_name,cover_i,number_of_pages_median,first_publish_year"
        )
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "Margin reading journal (Android)")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val docs = json.parseToJsonElement(body).jsonObject["docs"] as? JsonArray ?: return@withContext emptyList()
            docs.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val author = (o["author_name"] as? JsonArray)
                    ?.take(2)
                    ?.joinToString(", ") { it.jsonPrimitive.content }
                    .orEmpty()
                val coverId = o["cover_i"]?.jsonPrimitive?.intOrNull
                SearchResult(
                    title = title,
                    author = author,
                    coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
                    pages = o["number_of_pages_median"]?.jsonPrimitive?.intOrNull,
                    year = o["first_publish_year"]?.jsonPrimitive?.intOrNull,
                )
            }
        } finally {
            conn.disconnect()
        }
    }
}
