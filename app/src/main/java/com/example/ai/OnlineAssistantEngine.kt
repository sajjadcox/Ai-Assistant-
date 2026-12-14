package com.example.ai

import com.example.core.DeviceInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebKnowledgeResult(
    val title: String,
    val summary: String,
    val sourceUrl: String,
    val relatedLinks: List<Pair<String, String>> = emptyList()
)

data class ExtractedPage(
    val url: String,
    val title: String,
    val extractedText: String
)

data class NewsHeadline(
    val title: String,
    val source: String,
    val link: String,
    val pubDate: String
)

class OnlineAssistantEngine(
    private val deviceInspector: DeviceInspector
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun askFreeOnlineAi(
        userPrompt: String,
        systemPrompt: String,
        history: List<PromptTurn>
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!deviceInspector.checkNetworkOnline()) {
            return@withContext Result.failure(IllegalStateException("Device is offline."))
        }
        try {
            val messagesArray = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                history.takeLast(8).forEach { turn ->
                    val role = if (turn.role == "USER") "user" else "assistant"
                    put(JSONObject().put("role", role).put("content", turn.content))
                }
                put(JSONObject().put("role", "user").put("content", userPrompt))
            }
            val bodyJson = JSONObject()
                .put("messages", messagesArray)
                .put("model", "openai")
                .toString()

            val req = Request.Builder()
                .url("https://text.pollinations.ai")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Online AI returned HTTP ${resp.code}"))
                }
                val text = resp.body?.string()?.trim().orEmpty()
                if (text.isEmpty()) {
                    Result.failure(IllegalStateException("Empty response from free online AI"))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun translateFree(
        text: String,
        sourceLangCode: String,
        targetLangCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!deviceInspector.checkNetworkOnline()) {
            return@withContext Result.failure(IllegalStateException("Internet is required for online translation."))
        }
        val clean = text.trim().take(480)
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter text to translate."))

        try {
            val q = URLEncoder.encode(clean, "UTF-8")
            val pair = URLEncoder.encode("$sourceLangCode|$targetLangCode", "UTF-8")
            val url = "https://api.mymemory.translated.net/get?q=$q&langpair=$pair"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Translation service HTTP ${resp.code}"))
                }
                val json = JSONObject(resp.body?.string() ?: "")
                val translated = json.optJSONObject("responseData")?.optString("translatedText")?.trim().orEmpty()
                if (translated.isEmpty()) {
                    Result.failure(IllegalStateException("No translation returned."))
                } else {
                    Result.success(decodeBasicHtmlEntities(translated))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLatestNews(isBengali: Boolean): Result<List<NewsHeadline>> =
        withContext(Dispatchers.IO) {
            if (!deviceInspector.checkNetworkOnline()) {
                return@withContext Result.failure(IllegalStateException("Device is offline."))
            }
            val feedUrls = if (isBengali) {
                listOf(
                    "https://feeds.bbci.co.uk/bengali/rss.xml" to "BBC বাংলা",
                    "https://news.google.com/rss?hl=bn&gl=BD&ceid=BD:bn" to "Google News BD"
                )
            } else {
                listOf(
                    "https://news.google.com/rss?hl=en-US&gl=BD&ceid=BD:en" to "Bangladesh News",
                    "https://feeds.bbci.co.uk/news/world/rss.xml" to "BBC World"
                )
            }

            for ((url, sourceName) in feedUrls) {
                val parsed = parseRssFeed(url, sourceName)
                if (parsed.isNotEmpty()) return@withContext Result.success(parsed)
            }
            Result.failure(IllegalStateException("Could not load live news feeds right now."))
        }

    private fun parseRssFeed(url: String, defaultSource: String): List<NewsHeadline> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string() ?: return emptyList()
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))

                val items = mutableListOf<NewsHeadline>()
                var insideItem = false
                var title = ""
                var link = ""
                var pubDate = ""
                var source = defaultSource

                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT && items.size < 8) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name.lowercase()) {
                                "item" -> {
                                    insideItem = true
                                    title = ""; link = ""; pubDate = ""; source = defaultSource
                                }
                                "title" -> if (insideItem) title = parser.nextText().trim()
                                "link" -> if (insideItem) link = parser.nextText().trim()
                                "pubdate" -> if (insideItem) pubDate = parser.nextText().trim()
                                "source" -> if (insideItem) source = parser.nextText().trim().ifEmpty { defaultSource }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                                insideItem = false
                                if (title.isNotBlank()) {
                                    items.add(NewsHeadline(title, source, link, pubDate))
                                }
                            }
                        }
                    }
                    eventType = parser.next()
                }
                items
            }
        }.getOrDefault(emptyList())
    }

    suspend fun queryPublicKnowledge(query: String): Result<WebKnowledgeResult> =
        withContext(Dispatchers.IO) {
            if (!deviceInspector.checkNetworkOnline()) {
                return@withContext Result.failure(IllegalStateException("Device is offline."))
            }

            val isBengali = query.any { it in '\u0980'..'\u09FF' }
            val wikiLang = if (isBengali) "bn" else "en"
            val cleanedTopic = query
                .replace(Regex("(?i)(search|google|bing|about|what is|who is|খুঁজে দাও|সার্চ করো|বলো|সম্পর্কে)"), "")
                .trim()
                .ifEmpty { query.trim() }

            val wikiResult = fetchWikipediaSummary(wikiLang, cleanedTopic)
            if (wikiResult != null) return@withContext Result.success(wikiResult)

            val ddgResult = fetchDuckDuckGoInstant(cleanedTopic)
            if (ddgResult != null) return@withContext Result.success(ddgResult)

            Result.failure(NoSuchElementException("No instant summary available; open browser search for full results."))
        }

    suspend fun extractWebpageText(rawUrl: String): Result<ExtractedPage> =
        withContext(Dispatchers.IO) {
            if (!deviceInspector.checkNetworkOnline()) {
                return@withContext Result.failure(IllegalStateException("Device is offline."))
            }
            val safeUrl = normalizeHttpsUrl(rawUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Only valid http/https URLs are supported."))

            return@withContext try {
                val request = Request.Builder()
                    .url(safeUrl)
                    .header("User-Agent", "Mozilla/5.0 (Android; ZARA Assistant)")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Webpage returned HTTP ${response.code}"))
                    }
                    val html = response.body?.string()?.take(450_000)
                        ?: return@withContext Result.failure(IllegalStateException("Empty webpage response"))
                    val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                        .find(html)?.groupValues?.getOrNull(1)?.let(::decodeBasicHtmlEntities)?.trim()
                        ?: safeUrl

                    val text = stripHtmlToReadableText(html)
                    if (text.length < 30) {
                        Result.failure(IllegalStateException("Webpage content could not be extracted cleanly (may require JavaScript)."))
                    } else {
                        Result.success(ExtractedPage(url = safeUrl, title = title, extractedText = text.take(4000)))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun fetchWikipediaSummary(lang: String, topic: String): WebKnowledgeResult? {
        return runCatching {
            val encodedSearch = URLEncoder.encode(topic, "UTF-8")
            val searchUrl = "https://$lang.wikipedia.org/w/api.php?action=opensearch&search=$encodedSearch&limit=1&namespace=0&format=json"
            val searchReq = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()
            val matchedTitle = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val arr = JSONArray(body)
                val titles = arr.optJSONArray(1)
                if (titles != null && titles.length() > 0) titles.optString(0) else null
            } ?: return null

            val titleSlug = URLEncoder.encode(matchedTitle.replace(" ", "_"), "UTF-8")
            val summaryUrl = "https://$lang.wikipedia.org/api/rest_v1/page/summary/$titleSlug"
            val sumReq = Request.Builder()
                .url(summaryUrl)
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()
            client.newCall(sumReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val extract = json.optString("extract").trim()
                if (extract.isEmpty()) return null
                val pageUrl = json.optJSONObject("content_urls")
                    ?.optJSONObject("desktop")
                    ?.optString("page")
                    ?: "https://$lang.wikipedia.org/wiki/$titleSlug"
                WebKnowledgeResult(
                    title = json.optString("title", matchedTitle),
                    summary = extract,
                    sourceUrl = pageUrl
                )
            }
        }.getOrNull()
    }

    private fun fetchDuckDuckGoInstant(query: String): WebKnowledgeResult? {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val abstractText = json.optString("AbstractText").trim()
                val heading = json.optString("Heading").trim().ifEmpty { query }
                val abstractUrl = json.optString("AbstractURL").trim()
                    .ifEmpty { "https://duckduckgo.com/?q=$encoded" }

                val related = mutableListOf<Pair<String, String>>()
                val topics = json.optJSONArray("RelatedTopics")
                if (topics != null) {
                    for (i in 0 until minOf(topics.length(), 4)) {
                        val item = topics.optJSONObject(i) ?: continue
                        val text = item.optString("Text").trim()
                        val firstUrl = item.optString("FirstURL").trim()
                        if (text.isNotEmpty() && firstUrl.isNotEmpty()) {
                            related.add(text to firstUrl)
                        }
                    }
                }

                if (abstractText.isEmpty() && related.isEmpty()) return null
                val combined = buildString {
                    if (abstractText.isNotEmpty()) append(abstractText)
                    if (related.isNotEmpty()) {
                        if (isNotEmpty()) append("\n\n")
                        related.forEach { (txt, _) -> append("• ").append(txt).append("\n") }
                    }
                }.trim()

                WebKnowledgeResult(
                    title = heading,
                    summary = combined,
                    sourceUrl = abstractUrl,
                    relatedLinks = related
                )
            }
        }.getOrNull()
    }

    private fun normalizeHttpsUrl(raw: String): String? {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else if (trimmed.contains(".") && !trimmed.contains(" ")) {
            "https://$trimmed"
        } else {
            null
        }
    }

    private fun stripHtmlToReadableText(html: String): String {
        val noScripts = html
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<noscript[^>]*>.*?</noscript>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("</(p|div|h1|h2|h3|h4|li|tr|br)>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")
        return decodeBasicHtmlEntities(noScripts)
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun decodeBasicHtmlEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
}
