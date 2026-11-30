package com.trysomethingdifferent.app.deals

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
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
        context.assets.open("deals.json").bufferedReader().use { JSONArray(it.readText()).readDeals() }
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

private fun JSONArray.readDeals(evidence: DealEvidence? = null): List<Deal> = (0 until length()).map { index ->
    val item = getJSONObject(index)
    val schedule = item.getJSONObject("schedule")
    val weekDays = schedule.optJSONArray("weekDays")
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
        ),
        evidence = evidence ?: DealEvidence.valueOf(item.getString("evidence")),
        sourceUrl = dealHttpsUrl(item.optString("sourceUrl")),
        channelUrl = dealHttpsUrl(item.optString("channelUrl")),
        checkedOn = dateOrNull(item.optString("checkedOn")),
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
