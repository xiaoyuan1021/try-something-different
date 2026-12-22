package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.CompletedPuzzle
import com.trysomethingdifferent.app.data.Attempt
import com.trysomethingdifferent.app.data.AttemptStatus
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.Period
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalIndexTest {
    private val time = Instant.parse("2026-12-01T15:59:59Z").toEpochMilli()
    private val pending = Attempt(
        "coffee",
        RecommendationItem(
            "coffee", Scene.FOOD, "冰拿铁", "", "", "经典", "", Novelty.SAFE,
            brand = "ABC 咖啡", foodCategory = FoodCategory.COFFEE,
        ),
        SessionContext("s1", Scene.FOOD, Period.AFTERNOON), time,
    )
    private val completed = Attempt(
        "walk",
        RecommendationItem("walk", Scene.WEEKEND, "沿江散步", "", "", "步行", "", Novelty.BOLD, city = "上海", district = "虹口区"),
        SessionContext("s2", Scene.WEEKEND, Period.EVENING), time - 1000,
        completedAt = time + 2000, status = AttemptStatus.COMPLETED,
    )
    private val games = listOf(CompletedPuzzle("拼图", time + 1000), CompletedPuzzle("拼图", time + 1000))
    private val index = JournalIndex(listOf(pending, completed), games, ZoneOffset.ofHours(8))

    @Test
    fun `journal uses local completion date, keeps duplicate games and sorts across groups`() {
        val results = index.search("  ")
        assertEquals(listOf(JournalGroup.COMPLETED, JournalGroup.GAME, JournalGroup.GAME, JournalGroup.PENDING), results.map { it.group })
        assertEquals(4, results.map { it.key }.toSet().size)
        assertEquals(LocalDate.of(2026, 12, 2), results.first().time.toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 1), results.last().time.toLocalDate())
    }

    @Test
    fun `search terms may span title, brand and location but must match a single entry`() {
        assertEquals(pending, index.search(" 拿铁   abc ").single().attempt)
        assertEquals(completed, index.search("虹口 上海 散步").single().attempt)
        assertEquals(2, index.search("拼图").size)
        assertTrue(index.search("上海 咖啡").isEmpty())
        assertTrue(JournalIndex(emptyList(), emptyList()).search("").isEmpty())
    }
}
