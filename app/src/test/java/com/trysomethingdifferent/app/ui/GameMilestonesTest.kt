package com.trysomethingdifferent.app.ui

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameMilestonesTest {
    @Test
    fun teaFirstDiscoveriesCelebrateOnlyImportantNewTiers() {
        val before = MergeRound(MergeBoard(List(15) { 0 } + 2))
        for (tier in listOf(32, 256, 1024)) {
            val after = before.advance(MergeBoard(List(15) { 0 } + tier))
            assertEquals(TeaGameMoment(newTier = tier), teaGameMoment(tier / 2, before, after))
            assertNull(teaGameMoment(tier, before, after))
        }
        assertNull(teaGameMoment(32, before, before.advance(MergeBoard(List(15) { 0 } + 64))))
        assertNull(teaGameMoment(1024, before, before.advance(MergeBoard(List(15) { 0 } + 256))))
    }

    @Test
    fun eachRoundCelebratesItsOwnFirstStarCupAndPreservesTheWinThroughUndo() {
        val before = MergeRound(MergeBoard(listOf(1024, 1024) + List(14) { 0 }))
        val after = before.advance(requireNotNull(before.board.turn(Slide.LEFT, Random(12))).board)
        assertEquals(STAR_CUP_TILE, after.board.tiles.max())
        assertTrue(after.board.canMove)
        assertFalse(before.hasWon)
        assertTrue(after.hasWon)
        assertEquals(TeaEnding.STAR_CUP, teaGameMoment(1024, before, after)?.ending)
        assertEquals(TeaEnding.STAR_CUP, teaGameMoment(4096, before, after)?.ending)

        val continued = after.advance(requireNotNull(after.board.turn(Slide.RIGHT, Random(12))).board)
        assertNull(teaGameMoment(STAR_CUP_TILE, after, continued))
        val undone = requireNotNull(after.undo())
        assertEquals(before.board, undone.board)
        assertTrue(undone.hasWon)
        assertNull(teaGameMoment(STAR_CUP_TILE, undone, undone.advance(after.board)))
        assertFalse(MergeRound(MergeBoard.fresh(Random(12))).hasWon)
    }

    @Test
    fun oldRoundWithoutAWinFlagInfersVictoryFromEitherStoredBoard() {
        val small = MergeBoard(listOf(1024, 1024) + List(14) { 0 })
        val star = MergeBoard(listOf(STAR_CUP_TILE) + List(15) { 0 })
        assertFalse(MergeRound(small, small).hasWon)
        assertTrue(MergeRound(star, small).hasWon)
        assertTrue(MergeRound(small, star).hasWon)
    }

    @Test
    fun anUnseenStarCupSurvivesReloadAndContinueConsumesIt() {
        val before = MergeRound(MergeBoard(listOf(1024, 1024) + List(14) { 0 }))
        val after = before.advance(requireNotNull(before.board.turn(Slide.LEFT, Random(12))).board)
        assertEquals(TeaEnding.STAR_CUP, after.endingPending)
        val storedWithoutEnding = MergeRound(after.board, after.previous, hasWon = after.hasWon)
        assertEquals(after, storedWithoutEnding.restoreEnding(after.endingPending?.name))
        assertNull(storedWithoutEnding.restoreEnding(null).endingPending)

        val continued = after.acknowledgeEnding()
        assertEquals(after.board, continued.board)
        assertEquals(after.previous, continued.previous)
        assertNull(continued.endingPending)
        assertEquals(continued, continued.acknowledgeEnding())
        assertNull(continued.restoreEnding(continued.endingPending?.name).endingPending)
        val moved = continued.advance(requireNotNull(continued.board.turn(Slide.RIGHT, Random(12))).board)
        assertNull(moved.endingPending)
        assertNull(before.restoreEnding("STAR_CUP").endingPending)
    }

    @Test
    fun aFullBoardEndingCanAlsoContainTheFirstStarCup() {
        fun afterLastMerge(pair: Int): Pair<MergeRound, MergeRound> {
            val board = MergeBoard(listOf(pair, pair, 32, 64,
                128, 256, 512, 1024,
                256, 512, 1024, 128,
                512, 1024, 128, 256))
            val before = MergeRound(board)
            return before to before.advance(requireNotNull(board.turn(Slide.LEFT, Random(12))).board)
        }
        val (before, after) = afterLastMerge(8)
        assertTrue(before.board.canMove)
        assertFalse(after.board.canMove)
        assertEquals(TeaEnding.BOARD_FULL, teaGameMoment(1024, before, after)?.ending)
        assertNull(teaGameMoment(1024, after, after))
        assertEquals(after, MergeRound(after.board, after.previous).restoreEnding("BOARD_FULL"))
        assertNull(MergeRound(after.board, after.previous).restoreEnding(null).endingPending)

        val (starBefore, starAfter) = afterLastMerge(1024)
        assertFalse(starAfter.board.canMove)
        assertEquals(TeaEnding.STAR_CUP_AND_BOARD_FULL,
            teaGameMoment(4096, starBefore, starAfter)?.ending)
        assertEquals(starAfter, MergeRound(starAfter.board, starAfter.previous).restoreEnding("STAR_CUP_AND_BOARD_FULL"))
        val undone = requireNotNull(starAfter.undo())
        assertNull(undone.endingPending)
        assertEquals(TeaEnding.BOARD_FULL, teaGameMoment(4096, undone, undone.advance(starAfter.board))?.ending)
    }

    @Test
    fun letterMilestonesAreFirstPairHalfwayAndEightPairCompletion() {
        var round = StarLettersRound(List(STAR_LETTER_CARDS) { it / 2 })
        val events = mutableListOf<LetterGameMoment>()
        for (pair in 0 until STAR_LETTER_PAIRS) {
            val oldCount = round.pairCount
            round = round.reveal(pair * 2).reveal(pair * 2 + 1)
            letterGameMoment(oldCount, round.pairCount)?.let(events::add)
        }
        assertEquals(listOf(LetterGameMoment.FIRST_LETTER, LetterGameMoment.HALFWAY, LetterGameMoment.COMPLETE), events)
        val restored = requireNotNull(StarLettersRound.restore(round.encode()))
        assertNull(letterGameMoment(restored.pairCount, restored.pairCount))
        assertNull(letterGameMoment(restored.pairCount, 0))
    }

    @Test
    fun bubblesCelebrateAcrossAnOpenEndedCountWithoutReplayOnReadOrReset() {
        val celebrations = (1..300).mapNotNull { bubbleGameMoment(it - 1, it)?.count }
        assertEquals(listOf(10, 30, 60, 100, 200, 300), celebrations)
        assertNull(bubbleGameMoment(10, 10))
        assertNull(bubbleGameMoment(30, 0))
        assertNull(bubbleGameMoment(0, 100))
        assertEquals(10, bubbleGameMoment(9, 10)?.count)
    }
}
