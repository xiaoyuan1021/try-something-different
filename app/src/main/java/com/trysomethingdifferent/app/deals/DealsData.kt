package com.trysomethingdifferent.app.deals

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class DealCollection(
    val saved: Set<String> = emptySet(),
    val personal: List<Deal> = emptyList(),
    val readFailed: Boolean = false,
)

private val Context.dealsDataStore by preferencesDataStore("deals")
private val favoriteIdsKey = stringPreferencesKey("favorite_ids")
private val personalDealsKey = stringPreferencesKey("personal_deals")
private val benefitOffersKey = stringPreferencesKey("benefit_offers_v2")
private val lastBenefitAttemptKey = longPreferencesKey("last_offer_attempt_v2")
private val benefitRefreshMutex = Mutex()
private const val automaticRefreshIntervalMs = 12L * 60 * 60 * 1000

internal data class BenefitRefreshResult(val deals: List<Deal>, val checked: Int, val total: Int, val added: Int)

internal class DealStore(private val context: Context) {
    val collection = context.dealsDataStore.data.map {
        DealCollection(
            saved = JSONArray(it[favoriteIdsKey] ?: "[]").stringValues(),
            personal = JSONArray(it[personalDealsKey] ?: "[]").readDeals(DealEvidence.PERSONAL),
        )
    }.catch { failure ->
        if (failure is IOException || failure is JSONException) emit(DealCollection(readFailed = true)) else throw failure
    }

    suspend fun bundled(): List<Deal> = withContext(Dispatchers.IO) {
        val items = readBundledDeals()
        val cached = try {
            readBenefitCache(context.dealsDataStore.data.first()[benefitOffersKey])
        } catch (_: IOException) {
            emptyList()
        }
        mergeBenefitCatalog(items, cached)
    }

    suspend fun refreshBenefits(items: List<Deal>, manual: Boolean): BenefitRefreshResult? = withContext(Dispatchers.IO) {
        benefitRefreshMutex.withLock {
            val store = context.dealsDataStore
            val start = System.currentTimeMillis()
            val prefs = store.data.first()
            val elapsed = prefs[lastBenefitAttemptKey]?.let { start - it }
            if (!manual && elapsed != null && elapsed in 0 until automaticRefreshIntervalMs) return@withLock null
            store.edit { it[lastBenefitAttemptKey] = start }
            val today = LocalDate.now(chinaBenefitZone)
            val (sources, bankOffers, communityOffers) = coroutineScope {
                val slots = Semaphore(4)
                val feeds = benefitFeeds.map { url ->
                    async {
                        try { parseBenefitFeed(fetchBenefitDocument(url), today) }
                        catch (_: IOException) { null }
                    }
                }
                val bank = async {
                    try { readSpdbTeaOffers(fetchBenefitDocument(spdbTeaUrl), today) }
                    catch (_: IOException) { null }
                }
                val received = feeds.awaitAll().filterNotNull()
                val community = received.flatten().distinctBy(BenefitCandidate::id).map { candidate ->
                    async {
                        slots.withPermit {
                            try { readCommunityOffer(candidate, fetchBenefitDocument(candidate.sourceUrl), today) }
                            catch (_: IOException) { null }
                        }
                    }
                }.awaitAll().filterNotNull()
                val bankItems = bank.await()
                Triple(received.size + if (bankItems == null) 0 else 1, bankItems.orEmpty(), community)
            }
            val total = benefitFeeds.size + 1
            val fetched = bankOffers + communityOffers
            if (fetched.isEmpty()) return@withLock BenefitRefreshResult(items, sources, total, 0)
            val saved = JSONArray(prefs[favoriteIdsKey] ?: "[]").stringValues()
            val cached = readBenefitCache(prefs[benefitOffersKey])
            val next = mergeBenefitCatalog(cached, fetched).filter { deal ->
                deal.id in saved || deal.schedule.end?.isBefore(today.minusDays(30)) != true
            }
            val latest = mergeBenefitCatalog(readBundledDeals(), next)
            store.edit { it[benefitOffersKey] = next.toStoredJson() }
            BenefitRefreshResult(latest, sources, total, (latest.map(Deal::id).toSet() - items.map(Deal::id).toSet()).size)
        }
    }

    private fun readBundledDeals(): List<Deal> = context.assets.open("deals.json").bufferedReader()
        .use { JSONArray(it.readText()).readDeals() }

    suspend fun toggleSaved(id: String) {
        context.dealsDataStore.edit { values ->
            val saved = JSONArray(values[favoriteIdsKey] ?: "[]").stringValues()
            val personal = JSONArray(values[personalDealsKey] ?: "[]").readDeals(DealEvidence.PERSONAL)
            if (id.startsWith(PERSONAL_PREFIX) && personal.none { it.id == id }) return@edit
            values[favoriteIdsKey] = JSONArray(if (id in saved) saved - id else saved + id).toString()
        }
    }

    suspend fun save(deal: Deal) {
        context.dealsDataStore.edit { values ->
            val personal = JSONArray(values[personalDealsKey] ?: "[]").readDeals(DealEvidence.PERSONAL)
            val updated = if (personal.any { it.id == deal.id }) {
                personal.map { if (it.id == deal.id) deal else it }
            } else {
                listOf(deal) + personal
            }
            values[personalDealsKey] = updated.toStoredJson()
        }
    }

    suspend fun delete(id: String) {
        context.dealsDataStore.edit { values ->
            val personal = JSONArray(values[personalDealsKey] ?: "[]").readDeals(DealEvidence.PERSONAL)
            val saved = JSONArray(values[favoriteIdsKey] ?: "[]").stringValues()
            values[personalDealsKey] = personal.filterNot { it.id == id }.toStoredJson()
            values[favoriteIdsKey] = JSONArray(saved - id).toString()
        }
    }
}

internal const val PERSONAL_PREFIX = "personal:"

private fun JSONArray.stringValues(): Set<String> = (0 until length()).mapTo(linkedSetOf(), ::getString)

private fun readBenefitCache(raw: String?): List<Deal> = try {
    JSONArray(raw ?: "[]").readDeals()
} catch (_: JSONException) {
    emptyList()
}

private inline fun <reified T : Enum<T>> JSONObject.enumOrNull(field: String): T? =
    enumValues<T>().firstOrNull { it.name == optString(field) }

private fun JSONArray.readDeals(evidence: DealEvidence? = null): List<Deal> = (0 until length()).map { index ->
    val item = getJSONObject(index)
    val schedule = item.getJSONObject("schedule")
    val weekDays = schedule.optJSONArray("weekDays")
    val monthDays = schedule.optJSONArray("monthDays")
    Deal(
        id = item.getString("id"),
        brand = item.getString("brand"),
        title = item.getString("title"),
        details = item.optString("details"),
        schedule = DealSchedule(
            rhythm = DealRhythm.valueOf(schedule.getString("rhythm")),
            weekDays = weekDays?.let { (0 until it.length()).mapTo(linkedSetOf(), it::getInt) }.orEmpty(),
            monthDay = schedule.optInt("monthDay").takeIf { it in 1..31 },
            start = dateOrNull(schedule.optString("start")),
            end = dateOrNull(schedule.optString("end")),
            monthDays = monthDays?.let { (0 until it.length()).mapTo(linkedSetOf(), it::getInt) }.orEmpty(),
            dailyStartsAt = timeOrNull(schedule.optString("dailyStartsAt")),
            lastDayEndsAt = timeOrNull(schedule.optString("lastDayEndsAt")),
        ),
        evidence = evidence ?: DealEvidence.valueOf(item.getString("evidence")),
        sourceUrl = dealHttpsUrl(item.optString("sourceUrl")),
        channelUrl = dealHttpsUrl(item.optString("channelUrl")),
        checkedOn = dateOrNull(item.optString("checkedOn")),
        benefit = item.optString("benefit"),
        eligibility = item.optString("eligibility"),
        steps = item.optJSONArray("steps")?.stringValues()?.toList().orEmpty(),
        kind = item.enumOrNull<DealKind>("kind") ?: DealKind.OTHER,
        status = item.enumOrNull<DealStatus>("status"),
        scope = item.optString("scope"),
        sourceLabel = item.optString("sourceLabel"),
        claimChannel = item.optString("claimChannel"),
        collector = item.optString("collector").ifBlank { null },
        campaignKey = item.optString("campaignKey").ifBlank { null },
    )
}

private fun List<Deal>.toStoredJson(): String = JSONArray(map { deal ->
    JSONObject()
        .put("id", deal.id)
        .put("brand", deal.brand)
        .put("title", deal.title)
        .put("details", deal.details)
        .put("evidence", deal.evidence.name)
        .put("sourceUrl", deal.sourceUrl)
        .put("channelUrl", deal.channelUrl)
        .put("checkedOn", deal.checkedOn?.toString())
        .put("benefit", deal.benefit)
        .put("eligibility", deal.eligibility)
        .put("steps", JSONArray(deal.steps))
        .put("kind", deal.kind.name)
        .put("status", deal.status?.name)
        .put("scope", deal.scope)
        .put("sourceLabel", deal.sourceLabel)
        .put("claimChannel", deal.claimChannel)
        .put("collector", deal.collector)
        .put("campaignKey", deal.campaignKey)
        .put("schedule", JSONObject()
            .put("rhythm", deal.schedule.rhythm.name)
            .put("weekDays", JSONArray(deal.schedule.weekDays))
            .put("monthDays", JSONArray(deal.schedule.monthDays))
            .put("monthDay", deal.schedule.monthDay)
            .put("start", deal.schedule.start?.toString())
            .put("end", deal.schedule.end?.toString())
            .put("dailyStartsAt", deal.schedule.dailyStartsAt?.toString())
            .put("lastDayEndsAt", deal.schedule.lastDayEndsAt?.toString()))
}).toString()
