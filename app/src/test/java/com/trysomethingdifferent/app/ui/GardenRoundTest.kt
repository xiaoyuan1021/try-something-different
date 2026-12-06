package com.trysomethingdifferent.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenRoundTest {
    @Test fun everyBundledBoardHasOneWinningSolutionAndSurvivesRestore() {
        assertEquals(gardenPuzzles.size, gardenPuzzles.distinctBy { it.id }.size)
        for (puzzle in gardenPuzzles) {
            val size = puzzle.size
            assertEquals(size * size, puzzle.regions.length)
            assertEquals((0 until size).map { 'A' + it }.toSet(), puzzle.regions.toSet())
            val solutions = puzzle.solutions(limit = 2)
            assertEquals("community level ${puzzle.id}", 1, solutions.size)
            val won = solutions.single().fold(GardenRound.fresh(puzzle)) { round, cell -> round.tap(cell).tap(cell) }
            assertTrue(won.solved)
            assertTrue(won.clashes.isEmpty())
            assertNull(won.hintCell())
            assertEquals(won, won.tap(0))
            assertEquals(won, GardenRound.restore(won.encode()))
        }
    }

    @Test fun marksCycleAndRestoreWithTheOriginalLevel() {
        val fresh = GardenRound.fresh(gardenPuzzles[1])
        val crossed = fresh.tap(3)
        assertEquals(GardenMark.CROSS, crossed.cells[3])
        val crowned = crossed.tap(3)
        assertEquals(GardenMark.CROWN, crowned.cells[3])
        assertEquals(fresh, crowned.tap(3))
        assertEquals(crowned.tap(5), GardenRound.restore(crowned.tap(5).encode()))
        assertNull(GardenRound.restore(null))
        assertNull(GardenRound.restore("unknown"))
        assertNull(GardenRound.restore("10000:" + ".".repeat(36)))
        assertNull(GardenRound.restore("${fresh.puzzle.id}:Q"))
        assertNull(GardenRound.restore("${fresh.puzzle.id}:" + "?".repeat(36)))
    }

    @Test fun identifiesBothCrownsInEveryKindOfConflict() {
        val puzzle = gardenPuzzles.first { it.id == 15 }
        fun clashes(first: Int, second: Int) =
            GardenRound.fresh(puzzle).tap(first).tap(first).tap(second).tap(second).clashes
        assertEquals(setOf(0, 5), clashes(0, 5))     // Same row, different regions.
        assertEquals(setOf(0, 24), clashes(0, 24))   // Same column, different regions.
        assertEquals(setOf(5, 30), clashes(5, 30))   // Same region, far apart.
        assertEquals(setOf(0, 7), clashes(0, 7))     // Adjacent diagonally.
        assertTrue(clashes(0, 14).isEmpty())        // Distant diagonal is legal.
        assertTrue(clashes(5, 6).isEmpty())         // End of one row must not wrap to the next.
    }

    @Test fun hintRepairsMisplacedCrownsBeforeSuggestingTheNextPlacement() {
        val fresh = GardenRound.fresh(gardenPuzzles.first { it.id == 15 })
        val wrong = fresh.tap(0).tap(0)
        assertEquals(0, wrong.hintCell())
        val expected = listOf(2, 10, 12, 21, 25, 35)
        assertEquals(expected, fresh.puzzle.solution)
        val first = expected.first()
        val crossed = fresh.tap(first)
        assertFalse(crossed.solved)
        assertEquals(first, crossed.hintCell())
        assertEquals(expected[1], crossed.tap(first).hintCell())
    }
}
