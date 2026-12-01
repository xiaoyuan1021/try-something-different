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

    @Test fun aTurnTracksBothParentsAndSeparatesSpawnFromMerges() {
        val start = MergeBoard(listOf(0, 2, 2, 4, 2, 2, 2, 2, 0, 0, 0, 0, 0, 0, 0, 0))
        val turn = requireNotNull(start.turn(Slide.LEFT, Random(20)))
        assertEquals(start.move(Slide.LEFT, Random(20)), turn.board)
        assertEquals(listOf(TileMerge(0, 4), TileMerge(4, 4), TileMerge(5, 4)), turn.merges)
        assertEquals(
            listOf(TileTravel(1, 0, 2), TileTravel(2, 0, 2), TileTravel(3, 1, 4)),
            turn.travel.take(3),
        )
        assertEquals(0, start.slide(Slide.LEFT).tiles[turn.spawned])
        assertTrue(turn.board.tiles[turn.spawned] in listOf(2, 4))
        assertTrue(turn.merges.none { it.index == turn.spawned })
    }

    @Test fun aNoOpHasNoTurnOrNewTile() {
        val start = MergeBoard(listOf(2, 4, 0, 0) + List(12) { 0 })
        assertNull(start.turn(Slide.LEFT, Random(11)))
        assertSame(start, start.move(Slide.LEFT, Random(11)))
    }

    @Test fun theLargestStoredTileCannotOverflowAndAStoredScoreCanSaturate() {
        val largest = 1 shl 30
        val start = MergeBoard(listOf(largest, largest, 2, 2) + List(12) { 0 }, Long.MAX_VALUE)
        val turn = requireNotNull(start.turn(Slide.LEFT, Random(40)))
        assertEquals(listOf(TileMerge(2, 4)), turn.merges)
        assertEquals(listOf(largest, largest, 4), turn.board.tiles.take(3))
        assertEquals(Long.MAX_VALUE, turn.board.score)
    }
}
