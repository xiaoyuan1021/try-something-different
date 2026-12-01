package com.trysomethingdifferent.app.data

import android.content.Context
import android.util.JsonReader
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.room.withTransaction
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.preferenceStore by preferencesDataStore("user_preferences")
private val settingsKey = stringPreferencesKey("settings")

class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = openDatabase(appContext)
    private val dao = database.appDao()

    val settings: Flow<Settings> = appContext.preferenceStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { preferences -> preferences[settingsKey]?.let(StoredJson::settings) ?: Settings() }

    val catalog: Flow<ContentCatalog> = dao.observeCatalog()
        .map { it?.toDomain() ?: ContentCatalog() }
        .flowOn(Dispatchers.Default)
    val attempts: Flow<List<Attempt>> = dao.observeAttempts()
        .map { rows -> rows.map(AttemptRow::toDomain) }
        .flowOn(Dispatchers.Default)
    val events: Flow<List<InteractionEvent>> = dao.observeEvents()
        .map { rows -> rows.map(EventRow::toDomain) }
        .flowOn(Dispatchers.Default)
    val activeCard: Flow<ActiveCard?> = dao.observeState(ACTIVE_CARD)
        .map { it?.snapshot?.let(StoredJson::activeCard) }

    suspend fun initialize() {
        val packagedVersion = withContext(Dispatchers.IO) {
            StoredJson.catalogVersion(assetVersion("content.json"), assetVersion("chain-menu.json"), assetVersion("dining-deals.json"))
        }
        if ((dao.catalogVersion() ?: 0) >= packagedVersion) return
        val bundled = withContext(Dispatchers.IO) {
            StoredJson.readCatalog(readAsset("content.json"), readAsset("chain-menu.json"), readAsset("dining-deals.json"))
        }
        database.withTransaction {
            val storedVersion = dao.catalogVersion() ?: 0
            if (bundled.version <= storedVersion) return@withTransaction

            dao.clearItems()
            dao.clearPuzzles()
            dao.upsertCatalog(CatalogRow(version = bundled.version, trialCity = bundled.trialCity))
            dao.insertItems(bundled.items.mapIndexed { index, item ->
                ItemRow(id = item.id, ordinal = index, snapshot = StoredJson.item(item))
            })
        }
    }

    private fun assetVersion(name: String): Int = appContext.assets.open(name).bufferedReader(Charsets.UTF_8).use { input ->
        val header = JsonReader(input)
        header.beginObject()
        while (header.hasNext()) {
            if (header.nextName() == "version") return@use header.nextInt()
            header.skipValue()
        }
        error("Missing catalog version in $name")
    }

    private fun readAsset(name: String): String = appContext.assets.open(name)
        .bufferedReader(Charsets.UTF_8).use { it.readText() }

    suspend fun saveSettings(value: Settings) = updateSettings { value }

    suspend fun updateSettings(transform: (Settings) -> Settings) {
        appContext.preferenceStore.edit { preferences ->
            val previous = preferences[settingsKey]?.let(StoredJson::settings) ?: Settings()
            preferences[settingsKey] = StoredJson.settings(transform(previous))
        }
    }

    suspend fun setActiveCard(value: ActiveCard?, event: InteractionEvent? = null) {
        database.withTransaction {
            if (event != null) dao.insertEvent(event.toRow())
            if (value == null) {
                dao.removeState(ACTIVE_CARD)
            } else {
                val current = currentCard()
                val withExistingAttempt = if (current != null && current.belongsToSameCardAs(value) && value.attemptId == null) {
                    value.copy(attemptId = current.attemptId)
                } else {
                    value
                }
                dao.upsertState(StateRow(ACTIVE_CARD, StoredJson.activeCard(withExistingAttempt)))
            }
        }
    }

    suspend fun logEvent(event: InteractionEvent) = dao.insertEvent(event.toRow())

    suspend fun accept(card: ActiveCard, now: Long): Attempt = database.withTransaction {
        val attemptId = card.context.id + ":" + card.item.id
        val saved = dao.getAttempt(attemptId)?.toDomain()
        val attempt = saved ?: Attempt(
            id = attemptId,
            item = card.item,
            context = card.context,
            createdAt = now,
        ).also { created ->
            dao.insertAttempt(created.toRow())
            writeAttemptEvent(created, EventAction.ACCEPT, now, "accept:" + created.id)
        }
        val current = currentCard()
        if (current != null && current.belongsToSameCardAs(card) && current.attemptId != attemptId) {
            dao.upsertState(StateRow(ACTIVE_CARD, StoredJson.activeCard(current.copy(attemptId = attemptId))))
        }
        attempt
    }

    suspend fun markTried(attemptId: String, now: Long, feedback: Feedback? = null) {
        database.withTransaction {
            val previous = dao.getAttempt(attemptId)?.toDomain() ?: return@withTransaction
            val completed = if (previous.status == AttemptStatus.PENDING) {
                previous.copy(status = AttemptStatus.COMPLETED, completedAt = now).also { attempt ->
                    dao.updateAttempt(attempt.toRow())
                    writeAttemptEvent(attempt, EventAction.TRIED, now, "tried:" + attempt.id)
                }
            } else {
                previous
            }
            if (feedback != null) applyFeedback(completed, feedback, now)
        }
    }

    suspend fun setFeedback(attemptId: String, feedback: Feedback, now: Long) {
        database.withTransaction {
            val attempt = dao.getAttempt(attemptId)?.toDomain() ?: return@withTransaction
            applyFeedback(attempt, feedback, now)
        }
    }

    private suspend fun currentCard(): ActiveCard? = dao.getState(ACTIVE_CARD)?.snapshot?.let(StoredJson::activeCard)

    private fun ActiveCard.belongsToSameCardAs(other: ActiveCard): Boolean =
        context.id == other.context.id && item.id == other.item.id

    private suspend fun applyFeedback(attempt: Attempt, feedback: Feedback, now: Long) {
        if (attempt.status != AttemptStatus.COMPLETED || attempt.feedback == feedback) return
        if ((attempt.feedbackAt ?: attempt.completedAt ?: 0) > now) return
        dao.updateAttempt(attempt.copy(feedback = feedback, feedbackAt = now).toRow())
        writeAttemptEvent(attempt, EventAction.FEEDBACK, now, "feedback:" + UUID.randomUUID())
    }

    private suspend fun writeAttemptEvent(attempt: Attempt, action: EventAction, now: Long, eventId: String) {
        logEvent(InteractionEvent(
            id = eventId,
            context = attempt.context,
            item = attempt.item,
            action = action,
            at = now,
            attemptId = attempt.id,
        ))
    }

    private companion object {
        private const val ACTIVE_CARD = "active_card"

        @Volatile private var instance: AppDatabase? = null

        fun openDatabase(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, AppDatabase::class.java, "try_something_different.db")
                .build()
                .also { instance = it }
        }
    }
}
