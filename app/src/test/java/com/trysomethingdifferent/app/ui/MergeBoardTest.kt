package com.trysomethingdifferent.app.ui

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class MergeBoardTest {
    @Test fun eachTileMergesOncePerSwipe() {
        val start = MergeBoard(listOf(2, 2, 4, 0, 2, 2, 2, 2, 0, 4, 0, 4, 0, 0, 0, 0))
        val left = start.slide(Slide.LEFT)
        assertEquals(listOf(4, 4, 0, 0, 4, 4, 0, 0, 8, 0, 0, 0, 0, 0, 0, 0), left.tiles)
        assertEquals(20L, left.score)
        assertEquals(listOf(0, 0, 4, 4), start.slide(Slide.RIGHT).tiles.take(4))
    }

    @Test fun verticalMovesRespectGravityAndInvalidMovesNeverSpawn() {
        val start = MergeBoard(listOf(2,0,0,0, 2,0,0,0, 4,0,0,0, 4,0,0,0))
        assertEquals(listOf(4,8,0,0), start.slide(Slide.UP).tiles.filterIndexed { i,_ -> i % 4 == 0 })
        assertEquals(listOf(0,0,4,8), start.slide(Slide.DOWN).tiles.filterIndexed { i,_ -> i % 4 == 0 })
        assertSame(start, start.move(Slide.LEFT))
        assertEquals(3, start.move(Slide.UP, Random(7)).tiles.count { it > 0 })
        assertEquals(2, MergeBoard.fresh(Random(15)).tiles.count { it > 0 })
    }

    @Test fun fullBoardCanStillMoveIfOnePairTouches() {
        val full = MergeBoard(listOf(2,4,2,4, 4,2,4,2, 2,4,2,4, 4,2,4,2))
        assertFalse(full.canMove)
        assertTrue(full.copy(tiles = full.tiles.toMutableList().apply { set(1, 2) }).canMove)
    }
}
