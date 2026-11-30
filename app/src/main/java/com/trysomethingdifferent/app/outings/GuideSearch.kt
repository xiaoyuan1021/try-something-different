package com.trysomethingdifferent.app.outings

import android.net.Uri
import android.text.Html
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class GuideLink(val title: String, val url: String, val publisher: String)

internal enum class GuideSource(val title: String, val domain: String? = null) {
    WEB("全网"), DOUYIN("抖音", "douyin.com"), XIAOHONGSHU("小红书", "xiaohongshu.com");

    fun accepts(host: String, url: String): Boolean {
        val targetDomain = domain ?: return true
        if (host != targetDomain && !host.endsWith(".$targetDomain")) return false
        val sections = Uri.parse(url).pathSegments
        return when (this) {
            WEB -> true
            DOUYIN -> host == "v.douyin.com" || sections.any { it == "video" || it == "note" }
            XIAOHONGSHU -> sections.firstOrNull() == "explore" || sections.take(2) == listOf("discovery", "item")
        }
    }
}

internal data class GuideResult(val title: String, val links: List<GuideLink> = emptyList(), val problem: String? = null)

internal data class GuideQuery(val terms: String, val wikiTerms: String) {
    fun providerTerms(source: GuideSource): String = source.domain?.let { "$terms site:$it" } ?: terms

    fun nativeSearchLink(source: GuideSource): Uri? = if (source == GuideSource.XIAOHONGSHU) {
        Uri.Builder().scheme("xhsdiscover").authority("search").appendPath("result")
            .appendQueryParameter("keyword", terms)
            .appendQueryParameter("target_search", "notes")
            .appendQueryParameter("source", "deeplink")
            .build()
    } else null

    fun browserLink(source: GuideSource): Uri = when (source) {
        GuideSource.WEB -> httpsUri("www.bing.com", "search").appendQueryParameter("q", terms).build()
        GuideSource.DOUYIN -> httpsUri("www.douyin.com", "search").appendPath(terms).build()
        GuideSource.XIAOHONGSHU -> httpsUri("www.xiaohongshu.com", "search_result")
            .appendQueryParameter("keyword", terms)
            .appendQueryParameter("source", "web_explore_feed")
            .build()
    }
}

internal object GuideSearch {
    suspend fun publicGuides(query: GuideQuery): GuideResult = withContext(Dispatchers.IO) {
        val host = "zh.wikivoyage.org"
        val endpoint = httpsUri(host, "w", "rest.php", "v1", "search", "page")
            .appendQueryParameter("q", query.wikiTerms)
            .appendQueryParameter("limit", "4")
            .build()
        parseResult("维基导游") {
            fetchJson(endpoint).getJSONArray("pages").objects().mapNotNull { page ->
                val key = page.optString("key").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val title = displayText(page.optString("title")) ?: return@mapNotNull null
                GuideLink(
                    title,
                    httpsUri(host, "wiki", key).build().toString(),
                    "维基导游",
                )
            }
        }
    }

    suspend fun webGuides(query: GuideQuery, key: String): List<GuideResult> = withContext(Dispatchers.IO) {
        GuideSource.entries.mapIndexed { index, source ->
            if (index > 0) delay(1100)
            val endpoint = httpsUri("api.search.brave.com", "res", "v1", "web", "search")
                .appendQueryParameter("q", query.providerTerms(source))
                .appendQueryParameter("search_lang", "zh")
                .appendQueryParameter("country", "ALL")
                .appendQueryParameter("count", "4")
                .appendQueryParameter("result_filter", "web")
                .build()
            parseResult("${source.title} · 公开索引") {
                val payload = fetchJson(endpoint, key)
                val results = payload.optJSONObject("web")?.optJSONArray("results") ?: JSONArray()
                results.objects().mapNotNull { hit ->
                    val url = hit.optString("url")
                    val host = httpsHost(url) ?: return@mapNotNull null
                    if (!source.accepts(host, url)) return@mapNotNull null
                    val title = displayText(hit.optString("title")) ?: return@mapNotNull null
                    GuideLink(title, url, host.removePrefix("www."))
                }.distinctBy(GuideLink::url)
            }
        }
    }

    private fun parseResult(title: String, load: () -> List<GuideLink>): GuideResult = try {
        GuideResult(title, load())
    } catch (error: HttpFailure) {
        GuideResult(title, problem = when (error.status) {
            401, 403 -> "服务暂时拒绝请求。使用 Brave 时可以检查密钥是否有效。"
            429 -> "请求触及服务限额，稍后可重试。"
            else -> "暂时取不到结果，可以直接打开平台搜索。"
        })
    } catch (_: IOException) {
        GuideResult(title, problem = "暂时连不上搜索服务，可以直接打开平台搜索。")
    } catch (_: JSONException) {
        GuideResult(title, problem = "搜索服务的响应暂时无法读取。")
    }

    private fun fetchJson(endpoint: Uri, key: String? = null): JSONObject {
        val connection = URL(endpoint.toString()).openConnection() as HttpsURLConnection
        return try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "TrySomethingDifferent/0.2 (Android; outing guide search)")
            if (key != null) connection.setRequestProperty("X-Subscription-Token", key)
            val status = connection.responseCode
            if (status != HttpsURLConnection.HTTP_OK) throw HttpFailure(status)
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                buildString {
                    while (true) {
                        val length = reader.read(buffer)
                        if (length == -1) break
                        if (this.length + length > 256_000) throw IOException("Search response too large")
                        append(buffer, 0, length)
                    }
                }
            }
            JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun displayText(value: String): String? = Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY)
        .toString().trim().take(150).takeIf(String::isNotBlank)

    private class HttpFailure(val status: Int) : IOException()
}

internal fun httpsUri(host: String, vararg path: String): Uri.Builder = Uri.Builder()
    .scheme("https").authority(host).apply { path.forEach { appendPath(it) } }

internal fun httpsHost(value: String): String? = Uri.parse(value).let { uri ->
    uri.host?.lowercase()?.takeIf { uri.scheme == "https" && uri.userInfo == null }
}

internal fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull(::optJSONObject)
