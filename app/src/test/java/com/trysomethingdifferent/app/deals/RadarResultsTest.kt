package com.trysomethingdifferent.app.deals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarResultsTest {
    private val conditional = resource("1")
    private val free = resource("2").copy(obtain = ObtainMode.FREE)
    private val game = resource("3").copy(category = "game", obtain = ObtainMode.FREE)
    private val items = listOf(game, conditional, free)

    @Test
    fun `each picker counts results for its own alternatives honoring the other picker`() {
        val results = RadarResults(items, "software", ObtainMode.FREE)
        assertEquals(listOf(free), results.matches)
        assertEquals(mapOf("game" to 1, "software" to 1), results.categoryCounts)
        assertEquals(mapOf(ObtainMode.CONDITIONAL to 1, ObtainMode.FREE to 1), results.modeCounts)
    }

    @Test
    fun `empty intersections still offer choices to recover and clearing filters restores original order`() {
        val results = RadarResults(items, "game", ObtainMode.CONDITIONAL)
        assertTrue(results.matches.isEmpty())
        assertEquals(mapOf("software" to 1), results.categoryCounts)
        assertEquals(mapOf(ObtainMode.FREE to 1), results.modeCounts)
        assertEquals(listOf(game, free), RadarResults(items, null, ObtainMode.FREE).matches)
        assertEquals(items, RadarResults(items, null, null).matches)
    }
}
