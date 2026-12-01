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

internal data class DealCollection(val saved: Set<String> = emptySet(), val readFailed: Boolean = false)

private val Context.dealsDataStore by preferencesDataStore("deals")
private val favoriteIdsKey = stringPreferencesKey("favorite_ids")
// Only verification results are stored in v3. A v2 response is never a source of catalog rows.
private val benefitChecksKey = stringPreferencesKey("official_benefit_checks_v3")
private val lastBenefitAttemptKey = longPreferencesKey("last_offer_attempt_v3")
private val benefitRefreshMutex = Mutex()
private const val automaticRefreshIntervalMs = 12L * 60 * 60 * 1000

internal data class BenefitRefreshResult(val deals: List<Deal>, val checked: Int, val total: Int, val unconfirmed: Int)

internal class DealStore(private val context: Context) {
    val collection = context.dealsDataStore.data.map {
        DealCollection(saved = JSONArray(it[favoriteIdsKey] ?: "[]").strings().toSet())
    }.catch { failure ->
        if (failure is IOException || failure is JSONException) emit(DealCollection(readFailed = true)) else throw failure
    }

    suspend fun bundled(): List<Deal> = withContext(Dispatchers.IO) {
        val rows = readBundledDeals()
        val checks = try {
            readBenefitChecks(context.dealsDataStore.data.first()[benefitChecksKey])
        } catch (_: IOException) {
            emptyMap()
        }
        rows.map { it.applyBenefitCheck(checks[it.id]) }
    }

    suspend fun refreshBenefits(manual: Boolean): BenefitRefreshResult? = withContext(Dispatchers.IO) {
        benefitRefreshMutex.withLock {
            val store = context.dealsDataStore
            val start = System.currentTimeMillis()
            val prefs = store.data.first()
            val elapsed = prefs[lastBenefitAttemptKey]?.let { start - it }
            if (!manual && elapsed != null && elapsed in 0 until automaticRefreshIntervalMs) return@withLock null
            store.edit { it[lastBenefitAttemptKey] = start }

            val today = LocalDate.now(chinaBenefitZone)
            val rows = readBundledDeals()
            val toCheck = rows.filterNot { it.schedule.expired(today) }
            val bySource = toCheck.groupBy { requireNotNull(it.category) to requireNotNull(it.sourceUrl) }
            val checks = coroutineScope {
                val slots = Semaphore(4)
                bySource.map { (source, deals) ->
                    async {
                        slots.withPermit {
                            try {
                                val html = fetchBenefitDocument(source.first, source.second)
                                deals.mapNotNull { deal -> verifyBenefitSource(deal, html, today)?.let { deal.id to it } }.toMap()
                            } catch (_: IOException) {
                                emptyMap()
                            }
                        }
                    }
                }.awaitAll()
            }
            val updated = checks.fold(readBenefitChecks(prefs[benefitChecksKey])) { previous, checked -> previous + checked }
                .filterKeys { id -> toCheck.any { it.id == id } }
            if (checks.any { it.isNotEmpty() }) store.edit { it[benefitChecksKey] = updated.toStoredJson() }
            BenefitRefreshResult(rows.map { it.applyBenefitCheck(updated[it.id]) }, checks.count { it.isNotEmpty() },
                bySource.size, checks.sumOf { group -> group.values.count { !it.confirmed } })
        }
    }

    private fun readBundledDeals(): List<Deal> = context.assets.open("deals.json").bufferedReader()
        .use { JSONArray(it.readText()).readOfficialDeals() }

    suspend fun toggleSaved(id: String) {
        context.dealsDataStore.edit { values ->
            val saved = JSONArray(values[favoriteIdsKey] ?: "[]").strings().toSet()
            values[favoriteIdsKey] = JSONArray(if (id in saved) saved - id else saved + id).toString()
        }
    }
}

private fun JSONArray.strings(): List<String> = (0 until length()).map(::getString)

private inline fun <reified T : Enum<T>> JSONObject.enumOrNull(field: String): T? =
    enumValues<T>().firstOrNull { it.name == optString(field) }

internal fun JSONArray.readOfficialDeals(): List<Deal> = (0 until length()).mapNotNull { index ->
    val item = optJSONObject(index) ?: return@mapNotNull null
    val category = item.enumOrNull<DealCategory>("category") ?: return@mapNotNull null
    val evidence = item.enumOrNull<DealEvidence>("evidence") ?: return@mapNotNull null
    val schedule = item.optJSONObject("schedule") ?: return@mapNotNull null
    val rhythm = schedule.enumOrNull<DealRhythm>("rhythm") ?: return@mapNotNull null
    val weekDays = schedule.optJSONArray("weekDays")
    Deal(
        id = item.optString("id"),
        brand = item.optString("brand"),
        title = item.optString("title"),
        details = item.optString("details"),
        schedule = DealSchedule(
            rhythm = rhythm,
            weekDays = weekDays?.let { (0 until it.length()).mapTo(linkedSetOf(), it::optInt) }.orEmpty(),
            start = dateOrNull(schedule.optString("start")),
            end = dateOrNull(schedule.optString("end")),
            dailyStartsAt = timeOrNull(schedule.optString("dailyStartsAt")),
            lastDayEndsAt = timeOrNull(schedule.optString("lastDayEndsAt")),
        ),
        evidence = evidence,
        sourceUrl = dealHttpsUrl(item.optString("sourceUrl")),
        channelUrl = dealHttpsUrl(item.optString("channelUrl")),
        checkedOn = dateOrNull(item.optString("checkedOn")),
        benefit = item.optString("benefit"),
        eligibility = item.optString("eligibility"),
        steps = item.optJSONArray("steps")?.strings().orEmpty(),
        kind = item.enumOrNull<DealKind>("kind") ?: DealKind.OTHER,
        status = item.enumOrNull<DealStatus>("status"),
        scope = item.optString("scope"),
        sourceLabel = item.optString("sourceLabel"),
        claimChannel = item.optString("claimChannel"),
        category = category,
        debitCardEligible = item.optBoolean("debitCardEligible"),
        trialDays = item.optInt("trialDays").takeIf { it > 0 },
        sourceChecks = item.optJSONArray("sourceChecks")?.strings().orEmpty(),
    ).takeIf(Deal::showInPublicCatalog)
}.distinctBy(Deal::id)

internal fun readBenefitChecks(raw: String?): Map<String, BenefitCheck> = try {
    val rows = JSONObject(raw ?: "{}")
    buildMap {
        rows.keys().forEach { id ->
            val row = rows.optJSONObject(id) ?: return@forEach
            val day = dateOrNull(row.optString("checkedOn")) ?: return@forEach
            val revision = row.optString("revision").takeIf(String::isNotBlank) ?: return@forEach
            if (row.has("confirmed")) put(id, BenefitCheck(revision, day, row.optBoolean("confirmed")))
        }
    }
} catch (_: JSONException) {
    emptyMap()
}

private fun Map<String, BenefitCheck>.toStoredJson(): String = JSONObject().apply {
    forEach { (id, check) -> put(id, JSONObject().put("revision", check.revision)
        .put("checkedOn", check.checkedOn.toString()).put("confirmed", check.confirmed)) }
}.toString()
