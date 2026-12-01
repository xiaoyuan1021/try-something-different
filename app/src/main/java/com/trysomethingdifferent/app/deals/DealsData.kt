package com.trysomethingdifferent.app.deals

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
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
private val benefitChecksKey = stringPreferencesKey("benefit_checks")
private val lastBenefitAttemptKey = longPreferencesKey("last_benefit_attempt")
private val benefitRefreshMutex = Mutex()
private const val automaticRefreshIntervalMs = 12L * 60 * 60 * 1000

internal data class BenefitRefreshResult(val deals: List<Deal>, val checked: Int, val total: Int)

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
        val items = context.assets.open("deals.json").bufferedReader().use { JSONArray(it.readText()).readDeals() }
        val checks = try {
            readBenefitCache(context.dealsDataStore.data.first()[benefitChecksKey])
        } catch (_: IOException) {
            emptyMap()
        }
        applyBenefitChecks(items, checks)
    }

    suspend fun refreshBenefits(items: List<Deal>, manual: Boolean): BenefitRefreshResult? = withContext(Dispatchers.IO) {
        benefitRefreshMutex.withLock {
            val candidates = items.filter { it.probe?.allowed() == true }
            if (candidates.isEmpty()) return@withLock null
            val store = context.dealsDataStore
            val start = System.currentTimeMillis()
            val prefs = store.data.first()
            val elapsed = prefs[lastBenefitAttemptKey]?.let { start - it }
            if (!manual && elapsed != null && elapsed in 0 until automaticRefreshIntervalMs) return@withLock null
            store.edit { it[lastBenefitAttemptKey] = start }
            val today = LocalDate.now(ZoneId.of("Asia/Shanghai"))
            val checks = coroutineScope {
                val slots = Semaphore(4)
                candidates.map { item ->
                    async {
                        slots.withPermit {
                            val probe = checkNotNull(item.probe)
                            val verified = try {
                                verifyBenefitDocument(probe, fetchBenefitDocument(probe), today)
                            } catch (_: IOException) {
                                null
                            } catch (_: JSONException) {
                                null
                            }
                            verified?.let { item.id to it }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            val allChecks = readBenefitCache(prefs[benefitChecksKey]) + checks
            if (checks.isNotEmpty()) store.edit { it[benefitChecksKey] = writeBenefitCache(allChecks) }
            BenefitRefreshResult(applyBenefitChecks(items, allChecks), checks.size, candidates.size)
        }
    }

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

private fun readBenefitCache(raw: String?): Map<String, BenefitVerification> = try {
    val root = JSONObject(raw ?: "{}")
    root.keys().asSequence().mapNotNull { id ->
        val item = root.optJSONObject(id) ?: return@mapNotNull null
        val date = dateOrNull(item.optString("checkedOn")) ?: return@mapNotNull null
        id to BenefitVerification(item.getString("key"), date, item.optString("releaseTag").ifBlank { null })
    }.toMap()
} catch (_: JSONException) {
    emptyMap()
}

private fun writeBenefitCache(checks: Map<String, BenefitVerification>): String = JSONObject().apply {
    checks.forEach { (id, result) ->
        put(id, JSONObject().put("key", result.key).put("checkedOn", result.checkedOn.toString())
            .put("releaseTag", result.releaseTag))
    }
}.toString()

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
        ),
        evidence = evidence ?: DealEvidence.valueOf(item.getString("evidence")),
        sourceUrl = dealHttpsUrl(item.optString("sourceUrl")),
        channelUrl = dealHttpsUrl(item.optString("channelUrl")),
        checkedOn = dateOrNull(item.optString("checkedOn")),
        benefit = item.optString("benefit"),
        eligibility = item.optString("eligibility"),
        steps = item.optJSONArray("steps")?.stringValues()?.toList().orEmpty(),
        digital = item.optBoolean("digital"),
        probe = item.optJSONObject("probe")?.let { probe ->
            BenefitProbe(probe.optString("url"), probe.optJSONArray("markers")?.stringValues()?.toList().orEmpty(),
                probe.optBoolean("release")).takeIf(BenefitProbe::allowed)
        },
        latestVersion = item.optString("latestVersion").ifBlank { null },
    )
}

private fun List<Deal>.toStoredJson(): String = JSONArray(map { deal ->
    JSONObject()
        .put("id", deal.id)
        .put("brand", deal.brand)
        .put("title", deal.title)
        .put("details", deal.details)
        .put("evidence", deal.evidence.name)
        .put("channelUrl", deal.channelUrl)
        .put("schedule", JSONObject()
            .put("rhythm", deal.schedule.rhythm.name)
            .put("weekDays", JSONArray(deal.schedule.weekDays))
            .put("monthDay", deal.schedule.monthDay)
            .put("start", deal.schedule.start?.toString())
            .put("end", deal.schedule.end?.toString()))
}).toString()
