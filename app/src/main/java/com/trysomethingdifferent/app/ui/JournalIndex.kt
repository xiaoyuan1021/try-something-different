package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.CompletedPuzzle
import com.trysomethingdifferent.app.data.Attempt
import com.trysomethingdifferent.app.data.AttemptStatus
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

internal enum class JournalGroup(val label: String) {
    ALL("全部"), PENDING("想尝试"), COMPLETED("试过了"), GAME("游戏"),
}

internal data class JournalEntry(
    val key: String,
    val title: String,
    val time: LocalDateTime,
    val attempt: Attempt? = null,
) {
    val group = when (attempt?.status) {
        AttemptStatus.PENDING -> JournalGroup.PENDING
        AttemptStatus.COMPLETED -> JournalGroup.COMPLETED
        null -> JournalGroup.GAME
    }

    private val searchable = buildList {
        add(title)
        attempt?.item?.let { item ->
            addAll(listOfNotNull(item.brand, item.city, item.district, item.placeName, item.foodCategory?.label, item.primaryTag))
        }
    }.joinToString(" ")

    fun matches(terms: List<String>): Boolean = terms.all { searchable.contains(it, ignoreCase = true) }
}

internal class JournalIndex(
    attempts: List<Attempt>,
    games: List<CompletedPuzzle>,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private fun localTime(millis: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)

    private val entries = buildList {
        attempts.forEach { attempt ->
            add(JournalEntry("attempt:${attempt.id}", attempt.item.title, localTime(attempt.completedAt ?: attempt.createdAt), attempt))
        }
        games.forEachIndexed { index, game ->
            // Earlier game completions have no persistent identifier and can share a timestamp.
            add(JournalEntry("game:${game.completedAt}:$index", game.title, localTime(game.completedAt)))
        }
    }.sortedByDescending(JournalEntry::time)

    fun search(query: String): List<JournalEntry> {
        if (query.isBlank()) return entries
        val terms = query.trim().split(Regex("\\s+"))
        return entries.filter { it.matches(terms) }
    }
}
