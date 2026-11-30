package com.trysomethingdifferent.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "catalog")
internal data class CatalogRow(
    @PrimaryKey val id: Int = 1,
    val version: Int,
    val trialCity: String?,
)

@Entity(tableName = "recommendation_items", indices = [Index("catalogId")])
internal data class ItemRow(
    @PrimaryKey val id: String,
    val catalogId: Int = 1,
    val ordinal: Int,
    val snapshot: String,
)

@Entity(tableName = "puzzles", indices = [Index("catalogId")])
internal data class PuzzleRow(
    @PrimaryKey val id: String,
    val catalogId: Int = 1,
    val ordinal: Int,
    val snapshot: String,
)

internal data class CatalogWithContent(
    @Embedded val catalog: CatalogRow,
    @Relation(parentColumn = "id", entityColumn = "catalogId") val items: List<ItemRow>,
    @Relation(parentColumn = "id", entityColumn = "catalogId") val puzzles: List<PuzzleRow>,
) {
    fun toDomain() = ContentCatalog(
        version = catalog.version,
        trialCity = catalog.trialCity,
        items = items.sortedBy { it.ordinal }.map { StoredJson.item(it.snapshot) },
        puzzles = puzzles.sortedBy { it.ordinal }.map { StoredJson.puzzle(it.snapshot) },
    )
}

@Entity(tableName = "attempts", indices = [Index("createdAt")])
internal data class AttemptRow(
    @PrimaryKey val id: String,
    val itemId: String,
    val sessionId: String,
    val itemSnapshot: String,
    val sessionSnapshot: String,
    val createdAt: Long,
    val completedAt: Long?,
    val status: String,
    val feedback: String?,
    val feedbackAt: Long?,
) {
    fun toDomain() = Attempt(
        id = id,
        item = StoredJson.item(itemSnapshot),
        context = StoredJson.session(sessionSnapshot),
        createdAt = createdAt,
        completedAt = completedAt,
        status = AttemptStatus.valueOf(status),
        feedback = feedback?.let(Feedback::valueOf),
        feedbackAt = feedbackAt,
    )
}

internal fun Attempt.toRow() = AttemptRow(
    id = id,
    itemId = item.id,
    sessionId = context.id,
    itemSnapshot = StoredJson.item(item),
    sessionSnapshot = StoredJson.session(context),
    createdAt = createdAt,
    completedAt = completedAt,
    status = status.name,
    feedback = feedback?.name,
    feedbackAt = feedbackAt,
)

@Entity(tableName = "interaction_events", indices = [Index("occurredAt"), Index("sessionId"), Index("itemId")])
internal data class EventRow(
    @PrimaryKey val id: String,
    val itemId: String,
    val sessionId: String,
    val attemptId: String?,
    val itemSnapshot: String,
    val sessionSnapshot: String,
    val action: String,
    val reason: String?,
    val occurredAt: Long,
) {
    fun toDomain() = InteractionEvent(
        id = id,
        item = StoredJson.item(itemSnapshot),
        context = StoredJson.session(sessionSnapshot),
        attemptId = attemptId,
        action = EventAction.valueOf(action),
        reason = reason?.let(SkipReason::valueOf),
        at = occurredAt,
    )
}

internal fun InteractionEvent.toRow() = EventRow(
    id = id,
    itemId = item.id,
    sessionId = context.id,
    attemptId = attemptId,
    itemSnapshot = StoredJson.item(item),
    sessionSnapshot = StoredJson.session(context),
    action = action.name,
    reason = reason?.name,
    occurredAt = at,
)

@Entity(tableName = "current_state")
internal data class StateRow(@PrimaryKey val id: String, val snapshot: String)

@Dao
internal interface AppDao {
    @Transaction
    @Query("SELECT * FROM catalog WHERE id = 1")
    fun observeCatalog(): Flow<CatalogWithContent?>

    @Query("SELECT version FROM catalog WHERE id = 1")
    suspend fun catalogVersion(): Int?

    @Upsert
    suspend fun upsertCatalog(catalog: CatalogRow)

    @Insert
    suspend fun insertItems(items: List<ItemRow>)

    @Insert
    suspend fun insertPuzzles(puzzles: List<PuzzleRow>)

    @Query("DELETE FROM recommendation_items")
    suspend fun clearItems()

    @Query("DELETE FROM puzzles")
    suspend fun clearPuzzles()

    @Query("SELECT * FROM attempts ORDER BY createdAt DESC, id ASC")
    fun observeAttempts(): Flow<List<AttemptRow>>

    @Query("SELECT * FROM attempts WHERE id = :id")
    suspend fun getAttempt(id: String): AttemptRow?

    @Insert
    suspend fun insertAttempt(attempt: AttemptRow)

    @Update
    suspend fun updateAttempt(attempt: AttemptRow)

    @Query("SELECT * FROM interaction_events ORDER BY occurredAt DESC, id ASC")
    fun observeEvents(): Flow<List<EventRow>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: EventRow)

    @Query("SELECT * FROM current_state WHERE id = :id")
    fun observeState(id: String): Flow<StateRow?>

    @Query("SELECT * FROM current_state WHERE id = :id")
    suspend fun getState(id: String): StateRow?

    @Upsert
    suspend fun upsertState(state: StateRow)

    @Query("DELETE FROM current_state WHERE id = :id")
    suspend fun removeState(id: String)
}

@Database(
    entities = [CatalogRow::class, ItemRow::class, PuzzleRow::class, AttemptRow::class, EventRow::class, StateRow::class],
    version = 1,
    exportSchema = true,
)
internal abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao
}
