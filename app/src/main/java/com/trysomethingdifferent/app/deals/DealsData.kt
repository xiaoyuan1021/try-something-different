package com.trysomethingdifferent.app.deals

import android.content.Context
import android.util.AtomicFile
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class DealCollection(val saved: Map<String, Deal> = emptyMap(), val readFailed: Boolean = false)

private val Context.dealsDataStore by preferencesDataStore("deals")
private val favoritesKey = stringPreferencesKey("freebie_radar_favorites_v1")
private val radarMutex = Mutex()

private fun readFavorites(raw: String?): Map<String, Deal> =
    JSONArray(raw ?: "[]").readStoredDeals().associateBy(Deal::id)

internal class DealStore(private val context: Context) {
    private val cache = AtomicFile(File(context.filesDir, "freebie-radar-v1.json"))
    private val bundle by lazy {
        try {
            context.assets.open("deals.json").bufferedReader().use { JSONObject(it.readText()).readRadarSnapshot(bundled = true) }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }

    val collection = context.dealsDataStore.data.map { DealCollection(readFavorites(it[favoritesKey])) }
        .catch { failure ->
            if (failure is IOException || failure is JSONException) emit(DealCollection(readFailed = true)) else throw failure
        }

    private fun latestLocal(): RadarSnapshot? {
        val stored = try {
            cache.openRead().bufferedReader().use { JSONObject(it.readText()).readRadarSnapshot() }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
        val bundled = bundle
        return if (stored != null && (bundled == null || stored.fetchedAt >= bundled.fetchedAt)) stored else bundled
    }

    suspend fun local(): RadarSnapshot? = withContext(Dispatchers.IO) {
        radarMutex.withLock { latestLocal() }
    }

    suspend fun refresh(manual: Boolean): RadarSnapshot = withContext(Dispatchers.IO) {
        radarMutex.withLock {
            val previous = latestLocal()
            if (!manual && previous != null && !previous.needsRefresh(Instant.now())) return@withLock previous
            val labels = async {
                try {
                    fetchRadarDirectory()
                } catch (_: IOException) {
                    previous?.directory ?: RadarDirectory()
                } catch (_: JSONException) {
                    previous?.directory ?: RadarDirectory()
                }
            }
            val fresh = loadRadarFeed().copy(directory = labels.await())
            currentCoroutineContext().ensureActive()
            val bytes = fresh.toRadarJson().toString().toByteArray(Charsets.UTF_8)
            val stream = cache.startWrite()
            try {
                stream.write(bytes)
                cache.finishWrite(stream)
            } catch (failure: IOException) {
                cache.failWrite(stream)
                throw failure
            }
            fresh
        }
    }

    suspend fun toggleSaved(deal: Deal) {
        context.dealsDataStore.edit { prefs ->
            val saved = readFavorites(prefs[favoritesKey]).toMutableMap()
            if (saved.remove(deal.id) == null) saved[deal.id] = deal
            prefs[favoritesKey] = saved.values.toRadarJson().toString()
        }
    }
}
