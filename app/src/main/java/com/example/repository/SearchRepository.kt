package com.example.repository

import android.text.Html
import android.util.Xml
import com.example.data.local.SearchAndBrowserDao
import com.example.data.local.SearchHistoryEntity
import com.example.domain.model.SearchCategory
import com.example.domain.model.SearchResultItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SearchRepository(
    private val dao: SearchAndBrowserDao,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    fun observeHistory(): Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()

    suspend fun recordSearch(query: String, category: SearchCategory) {
        val clean = query.trim()
        if (clean.isBlank()) return
        dao.deleteSearchQuery(clean)
        dao.insertSearchHistory(
            SearchHistoryEntity(
                queryText = clean,
                category = category.name,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        dao.deleteSearchHistoryById(id)
    }

    suspend fun clearHistory() {
        dao.clearSearchHistory()
    }

    suspend fun fetchSuggestions(query: String, preferArabic: Boolean): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val lang = chooseWikiLang(clean, preferArabic)
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=6&namespace=0&format=json"
        return@withContext runCatching {
            val body = executeGet(url) ?: return@runCatching emptyList()
            val arr = JSONArray(body)
            if (arr.length() < 2) return@runCatching emptyList()
            val suggestions = arr.getJSONArray(1)
            buildList {
                for (i in 0 until suggestions.length()) {
                    val s = suggestions.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun search(
        query: String,
        category: SearchCategory,
        preferArabic: Boolean
    ): Result<List<SearchResultItem>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext Result.success(emptyList())
        try {
            val items = when (category) {
                SearchCategory.ALL -> searchAll(clean, preferArabic)
                SearchCategory.INFO -> searchWikipedia(clean, preferArabic) + searchDuckDuckGo(clean)
                SearchCategory.NEWS -> searchNews(clean, preferArabic)
                SearchCategory.IMAGES -> searchWikimediaImages(clean)
                SearchCategory.VIDEOS -> searchWikimediaVideos(clean)
            }
            Result.success(items.distinctBy { it.url })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun searchAll(query: String, preferArabic: Boolean): List<SearchResultItem> = coroutineScope {
        val wikiDeferred = async { runCatching { searchWikipedia(query, preferArabic) }.getOrDefault(emptyList()) }
        val ddgDeferred = async { runCatching { searchDuckDuckGo(query) }.getOrDefault(emptyList()) }
        val newsDeferred = async { runCatching { searchNews(query, preferArabic).take(4) }.getOrDefault(emptyList()) }

        val wiki = wikiDeferred.await()
        val ddg = ddgDeferred.await()
        val news = newsDeferred.await()
        if (wiki.isEmpty() && ddg.isEmpty() && news.isEmpty()) {
            // Re-run primary call to surface real network exception if device is offline
            searchWikipedia(query, preferArabic)
        }
        (ddg + wiki + news)
    }

    private fun searchWikipedia(query: String, preferArabic: Boolean): List<SearchResultItem> {
        val lang = chooseWikiLang(query, preferArabic)
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&utf8=&format=json&srlimit=10"
        val body = executeGet(url) ?: return emptyList()
        val json = JSONObject(body)
        val results = json.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()

        return buildList {
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val rawSnippet = obj.optString("snippet")
                val snippet = stripHtml(rawSnippet)
                if (title.isBlank()) continue
                val pageUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                add(
                    SearchResultItem(
                        id = "wiki_${lang}_${obj.optLong("pageid", i.toLong())}",
                        title = title,
                        url = pageUrl,
                        snippet = snippet.ifBlank { title },
                        sourceName = if (lang == "ar") "ويكيبيديا العربية" else "Wikipedia",
                        category = SearchCategory.INFO
                    )
                )
            }
        }
    }

    private fun searchDuckDuckGo(query: String): List<SearchResultItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
        val body = executeGet(url) ?: return emptyList()
        val json = JSONObject(body)
        val list = mutableListOf<SearchResultItem>()

        val abstractText = json.optString("AbstractText").trim()
        val abstractUrl = json.optString("AbstractURL").trim()
        val heading = json.optString("Heading").trim().ifBlank { query }
        val source = json.optString("AbstractSource").trim().ifBlank { "DuckDuckGo" }
        val image = json.optString("Image").trim().takeIf { it.startsWith("http") }

        if (abstractText.isNotBlank() && abstractUrl.startsWith("http")) {
            list.add(
                SearchResultItem(
                    id = "ddg_abs_${abstractUrl.hashCode()}",
                    title = heading,
                    url = abstractUrl,
                    snippet = abstractText,
                    sourceName = source,
                    category = SearchCategory.INFO,
                    thumbnailUrl = image
                )
            )
        }

        val related = json.optJSONArray("RelatedTopics") ?: JSONArray()
        for (i in 0 until related.length()) {
            val item = related.optJSONObject(i) ?: continue
            val firstUrl = item.optString("FirstURL").trim()
            val text = item.optString("Text").trim()
            if (firstUrl.startsWith("http") && text.isNotBlank()) {
                val title = text.substringBefore(" - ").take(90)
                list.add(
                    SearchResultItem(
                        id = "ddg_rel_${firstUrl.hashCode()}",
                        title = title,
                        url = firstUrl,
                        snippet = text,
                        sourceName = "DuckDuckGo Web",
                        category = SearchCategory.ALL
                    )
                )
            }
            if (list.size >= 8) break
        }
        return list
    }

    private fun searchNews(query: String, preferArabic: Boolean): List<SearchResultItem> {
        val isAr = hasArabicChars(query) || preferArabic
        val encoded = URLEncoder.encode(query, "UTF-8")
        val rssUrl = if (isAr) {
            "https://news.google.com/rss/search?q=$encoded&hl=ar&gl=SY&ceid=SY:ar"
        } else {
            "https://news.google.com/rss/search?q=$encoded&hl=en-US&gl=US&ceid=US:en"
        }
        val xmlBody = executeGet(rssUrl) ?: return emptyList()
        return parseGoogleNewsRss(xmlBody)
    }

    private fun parseGoogleNewsRss(xmlBody: String): List<SearchResultItem> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xmlBody))
        val items = mutableListOf<SearchResultItem>()

        var eventType = parser.eventType
        var insideItem = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var source = "News"

        while (eventType != XmlPullParser.END_DOCUMENT && items.size < 12) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    when {
                        tag == "item" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            description = ""
                            pubDate = ""
                            source = "News"
                        }
                        insideItem && tag == "title" -> title = runCatching { parser.nextText() }.getOrDefault("")
                        insideItem && tag == "link" -> link = runCatching { parser.nextText() }.getOrDefault("")
                        insideItem && tag == "description" -> description = stripHtml(runCatching { parser.nextText() }.getOrDefault(""))
                        insideItem && tag == "pubDate" -> pubDate = runCatching { parser.nextText() }.getOrDefault("")
                        insideItem && tag == "source" -> source = runCatching { parser.nextText() }.getOrDefault("News")
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && insideItem) {
                        if (title.isNotBlank() && link.startsWith("http")) {
                            items.add(
                                SearchResultItem(
                                    id = "news_${link.hashCode()}",
                                    title = title.trim(),
                                    url = link.trim(),
                                    snippet = description.ifBlank { title.trim() },
                                    sourceName = source.ifBlank { "Google News" },
                                    category = SearchCategory.NEWS,
                                    publishedAt = pubDate.take(22).ifBlank { null }
                                )
                            )
                        }
                        insideItem = false
                    }
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun searchWikimediaImages(query: String): List<SearchResultItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded&gsrlimit=12&prop=imageinfo&iiprop=url|mime&iiurlwidth=640&format=json"
        return parseCommonsMedia(executeGet(url), SearchCategory.IMAGES)
    }

    private fun searchWikimediaVideos(query: String): List<SearchResultItem> {
        val encoded = URLEncoder.encode("filetype:video $query", "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded&gsrlimit=12&prop=imageinfo&iiprop=url|mime&iiurlwidth=640&format=json"
        return parseCommonsMedia(executeGet(url), SearchCategory.VIDEOS)
    }

    private fun parseCommonsMedia(body: String?, category: SearchCategory): List<SearchResultItem> {
        if (body.isNullOrBlank()) return emptyList()
        val json = JSONObject(body)
        val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val list = mutableListOf<SearchResultItem>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val page = pages.optJSONObject(k) ?: continue
            val title = page.optString("title").removePrefix("File:").trim()
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val directUrl = info.optString("url").trim()
            val thumbUrl = info.optString("thumburl").trim().ifBlank { directUrl }
            val descUrl = info.optString("descriptionurl").trim().ifBlank { directUrl }
            val mime = info.optString("mime").trim()
            if (category == SearchCategory.IMAGES && !mime.startsWith("image/")) continue
            if (descUrl.startsWith("http")) {
                list.add(
                    SearchResultItem(
                        id = "media_${k}_${descUrl.hashCode()}",
                        title = title,
                        url = descUrl,
                        snippet = if (mime.isNotBlank()) mime else category.labelEn,
                        sourceName = "Wikimedia Commons",
                        category = category,
                        thumbnailUrl = if (thumbUrl.startsWith("http")) thumbUrl else null
                    )
                )
            }
        }
        return list
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ThawraPlusAndroid/1.0 (https://github.com/smadya005-web)")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            return response.body?.string()
        }
    }

    private fun chooseWikiLang(query: String, preferArabic: Boolean): String =
        if (hasArabicChars(query) || preferArabic) "ar" else "en"

    private fun hasArabicChars(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' }

    private fun stripHtml(raw: String): String =
        Html.fromHtml(raw, Html.FROM_HTML_MODE_COMPACT).toString().trim()
}
