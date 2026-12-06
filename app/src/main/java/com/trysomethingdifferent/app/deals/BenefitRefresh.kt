package com.trysomethingdifferent.app.deals

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.time.Instant
import java.time.format.DateTimeParseException
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val radarInstance = "https://radar.zichuanlan.top"
internal const val RADAR_FEED = "$radarInstance/api/items?preset=all&kind=freebie&unexpired=1&maxAgeDays=7&merge=0"
private const val pageSize = 200
private const val maxPageBytes = 2_000_000

private fun JSONObject.text(key: String): String = (opt(key) as? String)?.trim().orEmpty()

internal fun radarInstant(value: String): Instant? {
    if (value.isEmpty()) return null
    // Some collectors return a UTC SQLite timestamp instead of ISO 8601.
    val iso = if (value.getOrNull(10) == ' ') value.replaceFirst(' ', 'T') + "Z" else value
    return try { Instant.parse(iso) } catch (_: DateTimeParseException) { null }
}

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

private fun JSONObject.readRadarDirectory(): RadarDirectory {
    val sources = getJSONArray("sources").objects().associate { it.getString("id") to it.getString("name") }
    val categories = getJSONArray("categories").objects().map {
        RadarCategory(it.getString("key"), it.getString("label"), it.text("desc"))
    }
    val groups = getJSONArray("groups").objects().map {
        val keys = it.getJSONArray("categories")
        CategoryGroup(it.getString("label"), (0 until keys.length()).map(keys::getString))
    }
    return RadarDirectory(sources, categories.associateBy(RadarCategory::key), groups)
}

private fun JSONObject.readRadarDeal(): Deal? {
    if (text("kind") != "freebie" || text("status") != "active") return null
    val mode = ObtainMode.entries.find { it.key == text("obtain") } ?: ObtainMode.UNKNOWN
    val source = text("source_id")
    val external = text("external_id")
    val title = text("title")
    val category = text("category")
    if (source.isEmpty() || external.isEmpty() || title.isEmpty() || category.isEmpty()) return null
    val published = radarInstant(text("published_at")) ?: radarInstant(text("first_seen_at")) ?: return null
    val expires = if (isNull("expires_at")) null else radarInstant(text("expires_at")) ?: return null
    val url = dealHttpsUrl(text("url")) ?: return null
    val codes = optJSONArray("codes")
    return Deal(
        sourceId = source, externalId = external, title = title, url = url, category = category, obtain = mode,
        summary = optJSONObject("ai")?.text("reason").orEmpty().ifEmpty { text("summary").take(300) },
        publishedAt = published, expiresAt = expires,
        codes = if (codes == null) emptyList() else (0 until codes.length()).mapNotNull {
            (codes.opt(it) as? String)?.trim()?.takeIf(String::isNotEmpty)
        },
    )
}

private fun JSONArray.readDeals(): List<Deal> =
    (0 until length()).mapNotNull { optJSONObject(it)?.readRadarDeal() }

internal fun JSONArray.readStoredDeals(): List<Deal> {
    val deals = readDeals().distinctBy(Deal::id)
    if (deals.size != length()) throw JSONException("福利快照含有无效条目")
    return deals
}

internal fun Collection<Deal>.toRadarJson(): JSONArray = JSONArray().also { array ->
    forEach { deal ->
        array.put(JSONObject().apply {
            put("source_id", deal.sourceId)
            put("external_id", deal.externalId)
            put("title", deal.title)
            put("url", deal.url)
            put("kind", "freebie")
            put("status", "active")
            put("category", deal.category)
            put("obtain", deal.obtain.key)
            put("summary", deal.summary)
            put("codes", JSONArray(deal.codes))
            put("published_at", deal.publishedAt.toString())
            deal.expiresAt?.let { put("expires_at", it.toString()) }
        })
    }
}

internal fun JSONObject.readRadarSnapshot(bundled: Boolean = false): RadarSnapshot {
    if (text("feed") != RADAR_FEED) throw JSONException("福利快照来源不匹配")
    val fetchedAt = radarInstant(text("fetchedAt")) ?: throw JSONException("福利快照缺少时间")
    return RadarSnapshot(fetchedAt, getJSONArray("items").readStoredDeals(), bundled, readRadarDirectory())
}

internal fun RadarSnapshot.toRadarJson(): JSONObject = JSONObject().apply {
    put("feed", RADAR_FEED)
    put("fetchedAt", fetchedAt.toString())
    put("items", items.toRadarJson())
    put("sources", JSONArray(directory.sources.map { (key, name) -> JSONObject().put("id", key).put("name", name) }))
    put("categories", JSONArray(directory.categories.values.map {
        JSONObject().put("key", it.key).put("label", it.label).put("desc", it.description)
    }))
    put("groups", JSONArray(directory.groups.map {
        JSONObject().put("label", it.label).put("categories", JSONArray(it.categories))
    }))
}

internal data class RadarPage(val offset: Int, val total: Int, val count: Int, val items: List<Deal>)

private fun fetchJson(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 20_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "TrySomethingDifferent/FreebieRadar")
        connection.setRequestProperty("Accept", "application/json")
        if (connection.responseCode != HttpsURLConnection.HTTP_OK) throw IOException("资源雷达暂时不可达")
        return connection.inputStream.use { stream ->
            val buffer = ByteArray(8192)
            val bytes = ByteArrayOutputStream()
            while (true) {
                val n = stream.read(buffer)
                if (n == -1) break
                if (bytes.size() + n > maxPageBytes) throw IOException("资源雷达单页超过读取范围")
                bytes.write(buffer, 0, n)
            }
            JSONObject(bytes.toString(Charsets.UTF_8.name()))
        }
    } finally {
        connection.disconnect()
    }
}

internal fun fetchRadarDirectory(): RadarDirectory {
    val taxonomy = fetchJson("$radarInstance/api/taxonomy")
    val sources = fetchJson("$radarInstance/api/sources").getJSONArray("sources")
    return taxonomy.put("sources", sources).readRadarDirectory()
}

private fun fetchRadarPage(offset: Int): RadarPage {
    val body = fetchJson("$RADAR_FEED&limit=$pageSize&offset=$offset")
    val rows = body.getJSONArray("items")
    return RadarPage(body.getInt("offset"), body.getInt("total"), rows.length(), rows.readDeals())
}

internal suspend fun loadRadarFeed(readPage: (Int) -> RadarPage = ::fetchRadarPage): RadarSnapshot {
    val items = linkedMapOf<String, Deal>()
    var offset = 0
    var total = Int.MAX_VALUE
    do {
        currentCoroutineContext().ensureActive()
        val page = readPage(offset)
        // Bound a refresh to the initial result set even if new posts arrive between pages.
        total = minOf(total, page.total)
        if (page.offset != offset || page.total < page.count || page.count !in 0..pageSize ||
            (page.count == 0 && offset < total) || (page.count > 0 && page.items.isEmpty())) {
            throw IOException("资源雷达分页数据异常")
        }
        page.items.forEach { items.putIfAbsent(it.id, it) }
        offset += page.count
    } while (offset < total)
    return RadarSnapshot(Instant.now(), items.values.toList())
}
