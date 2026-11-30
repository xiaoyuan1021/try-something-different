package com.trysomethingdifferent.app.data

import android.content.Context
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
    val gameProgress: Flow<GameProgress?> = dao.observeState(GAME)
        .map { it?.snapshot?.let(StoredJson::game) }

    suspend fun initialize() {
        val bundled = withContext(Dispatchers.IO) {
            StoredJson.readCatalog(readAsset("content.json"), readAsset("chain-menu.json"))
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
            dao.insertPuzzles(bundled.puzzles.mapIndexed { index, puzzle ->
                PuzzleRow(id = puzzle.id, ordinal = index, snapshot = StoredJson.puzzle(puzzle))
            })
        }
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

    suspend fun setActiveCard(value: ActiveCard?) {
        database.withTransaction {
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

    suspend fun saveGame(value: GameProgress?, puzzle: Puzzle? = null) {
        database.withTransaction {
            if (value == null) {
                dao.removeState(GAME)
                return@withTransaction
            }
            val current = currentGame()
            if (current != null && current.runId == value.runId && current.completedAt != null) return@withTransaction
            dao.upsertState(StateRow(GAME, StoredJson.game(value)))
            if (puzzle != null && puzzle.id == value.puzzleId) {
                logEvent(InteractionEvent(
                    id = "game-start:" + value.runId,
                    context = value.context,
                    item = puzzle.asRecommendationItem(),
                    action = EventAction.GAME_STARTED,
                    at = value.startedAt,
                ))
            }
        }
    }

    suspend fun submitGame(progress: GameProgress, optionId: String, puzzle: Puzzle, now: Long): Boolean =
        database.withTransaction {
            val current = currentGame() ?: return@withTransaction false
            if (current.runId != progress.runId || current.completedAt != null || current.puzzleId != puzzle.id) {
                return@withTransaction false
            }
            if (puzzle.options.none { it.id == optionId }) return@withTransaction false
            val completed = current.copy(selectedOptionId = optionId, completedAt = now)
            dao.upsertState(StateRow(GAME, StoredJson.game(completed)))
            logEvent(InteractionEvent(
                id = "game-done:" + completed.runId,
                context = completed.context,
                item = puzzle.asRecommendationItem(),
                action = EventAction.GAME_COMPLETED,
                at = now,
            ))
            true
        }

    private suspend fun currentCard(): ActiveCard? =
        dao.getState(ACTIVE_CARD)?.snapshot?.let(StoredJson::activeCard)

    private suspend fun currentGame(): GameProgress? =
        dao.getState(GAME)?.snapshot?.let(StoredJson::game)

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
        private const val GAME = "game"

        @Volatile private var instance: AppDatabase? = null

        fun openDatabase(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, AppDatabase::class.java, "try_something_different.db")
                .build()
                .also { instance = it }
        }
    }
}
