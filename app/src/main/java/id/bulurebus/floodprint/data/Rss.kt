package id.bulurebus.floodprint.data

import android.util.Xml
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.xmlpull.v1.XmlPullParser

data class MediaItem(val title: String, val source: String, val url: String, val publishedAt: Long?, val imageUrl: String?)

/** RSS media, sama dengan web/src/config/news-sources.ts. Hanya judul, waktu, gambar, dan tautan. */
object Rss {
    val sources = listOf(
        "CNN Indonesia" to "https://www.cnnindonesia.com/nasional/rss",
        "CNBC Indonesia" to "https://www.cnbcindonesia.com/news/rss",
        "Tempo" to "https://rss.tempo.co/nasional",
        "Republika" to "https://www.republika.co.id/rss",
        "Liputan6" to "https://feed.liputan6.com/rss/news",
    )

    /** null bila semua sumber gagal dimuat. */
    suspend fun load(): List<MediaItem>? = coroutineScope {
        val results = sources.map { (name, url) -> async(Dispatchers.IO) { runCatching { fetch(name, url) }.getOrNull() } }.awaitAll()
        if (results.all { it == null }) null
        else results.filterNotNull().flatten().sortedByDescending { it.publishedAt ?: 0L }
    }

    private fun fetch(source: String, address: String): List<MediaItem> {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; FloodprintApp/1.0)")
        try {
            val parser = Xml.newPullParser()
            parser.setInput(connection.inputStream, null)
            val items = mutableListOf<MediaItem>()
            var fields: MutableMap<String, String>? = null
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) {
                    val tag = parser.name
                    val current = fields
                    if (tag == "item") {
                        fields = mutableMapOf()
                    } else if (current != null) {
                        when (tag) {
                            "enclosure", "media:content", "media:thumbnail" ->
                                parser.getAttributeValue(null, "url")?.let { current.putIfAbsent("image", it) }
                            "title", "link", "pubDate" -> current[tag] = parser.nextText().trim()
                        }
                    }
                } else if (parser.eventType == XmlPullParser.END_TAG && parser.name == "item") {
                    val f = fields ?: continue
                    fields = null
                    val title = f["title"].orEmpty()
                    val link = f["link"].orEmpty()
                    if (title.isNotEmpty() && link.startsWith("http")) {
                        items += MediaItem(title, source, link, date(f["pubDate"]), f["image"]?.takeIf { it.startsWith("http") })
                    }
                }
            }
            return items
        } finally {
            connection.disconnect()
        }
    }

    private fun date(text: String?): Long? {
        if (text == null) return null
        for (pattern in listOf("EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd HH:mm:ss")) {
            runCatching { SimpleDateFormat(pattern, Locale.US).parse(text)?.time }.getOrNull()?.let { return it }
        }
        return null
    }

    fun matches(item: MediaItem, filter: NewsFilter) =
        filter.keywords.any { item.title.contains(it, ignoreCase = true) }
}
