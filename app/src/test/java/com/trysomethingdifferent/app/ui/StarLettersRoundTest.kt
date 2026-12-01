package com.trysomethingdifferent.app.ui

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StarLettersRoundTest {
    @Test
    fun dealsSixteenCardsWithExactlyTwoOfEachConstellation() {
        val first = StarLettersRound.fresh(Random(17))
        val second = StarLettersRound.fresh(Random(29))
        assertEquals(STAR_LETTER_CARDS, first.cards.size)
        assertEquals((0 until STAR_LETTER_PAIRS).associateWith { 2 }, first.cards.groupingBy { it }.eachCount())
        assertEquals(0, first.pairCount)
        assertFalse(first.complete)
        assertNotEquals(first.cards, second.cards)
        assertEquals(first, StarLettersRound.restore(first.encode()))
    }

    @Test
    fun sameCardCannotMatchItselfAndMatchedCardsKeepTheirLetter() {
        val first = orderedRound().reveal(0)
        assertTrue(first.faceUp(0))
        assertFalse(first.faceUp(8))
        assertSame(first, first.reveal(0))
        assertSame(first, first.reveal(-1))
        assertSame(first, first.reveal(STAR_LETTER_CARDS))
        val matched = first.reveal(8)
        assertEquals(1, matched.pairCount)
        assertTrue(matched.isLit(0))
        assertTrue(matched.isLit(8))
        assertEquals(0, matched.latestLetter)
        assertNull(matched.first)
        assertSame(matched, matched.reveal(8))
        assertEquals(matched, StarLettersRound.restore(matched.encode()))
    }

    @Test
    fun aThirdTapImmediatelyContinuesAfterTwoDifferentCards() {
        val unmatched = orderedRound().reveal(0).reveal(1)
        assertTrue(unmatched.faceUp(0))
        assertTrue(unmatched.faceUp(1))
        assertEquals(0, unmatched.pairCount)
        assertNull(unmatched.latestLetter)
        assertEquals(orderedRound(), unmatched.closeUnpaired())
        val continueWithThird = unmatched.reveal(2)
        assertFalse(continueWithThird.faceUp(0))
        assertFalse(continueWithThird.faceUp(1))
        assertTrue(continueWithThird.faceUp(2))
        assertEquals(2, continueWithThird.reveal(10).latestLetter)
    }

    @Test
    fun aRoundRestoresAllPairsAndOneRevealedCard() {
        val continuing = orderedRound().reveal(0).reveal(8).reveal(1)
        val restored = requireNotNull(StarLettersRound.restore(continuing.encode()))
        assertEquals(continuing, restored)
        val afterReturn = restored.reveal(9)
        assertEquals(2, afterReturn.pairCount)
        assertEquals(1, afterReturn.latestLetter)
    }

    @Test
    fun reopeningDuringAMissKeepsPairsAndClosesOnlyTheUnpairedCards() {
        val round = orderedRound().reveal(0).reveal(8).reveal(1).reveal(2)
        val restored = requireNotNull(StarLettersRound.restore(round.encode()))
        assertEquals(1, restored.pairCount)
        assertEquals(0, restored.latestLetter)
        assertFalse(restored.faceUp(1))
        assertFalse(restored.faceUp(2))
        assertTrue(restored.faceUp(0))
        assertTrue(restored.faceUp(8))
    }

    @Test
    fun allEightLettersCanBeMatchedAndTheFinishedRoundSurvivesRestore() {
        var round = StarLettersRound.fresh(Random(319))
        for (constellation in 0 until STAR_LETTER_PAIRS) {
            val positions = round.cards.indices.filter { round.cards[it] == constellation }
            round = round.reveal(positions[0]).reveal(positions[1])
            assertEquals(constellation + 1, round.pairCount)
        }
        assertTrue(round.complete)
        assertTrue(round.cards.indices.all(round::faceUp))
        assertEquals(round, StarLettersRound.restore(round.encode()))
    }

    @Test
    fun interruptedFinalPairKeepsItsEndingUntilAcknowledged() {
        val next = (0 until STAR_LETTER_PAIRS).fold(orderedRound()) { round, constellation ->
            round.reveal(constellation).reveal(constellation + STAR_LETTER_PAIRS)
        }
        assertTrue(next.endingPending)
        val reopened = requireNotNull(StarLettersRound.restore(next.encode()))
        assertTrue(reopened.endingPending)
        assertEquals(8, reopened.pairCount)

        val acknowledged = reopened.acknowledgeEnding()
        val afterRestart = requireNotNull(StarLettersRound.restore(acknowledged.encode()))
        assertFalse(afterRestart.endingPending)
        assertTrue(afterRestart.complete)
        assertEquals(next.latestLetter, afterRestart.latestLetter)
        assertSame(afterRestart, afterRestart.acknowledgeEnding())
        assertFalse(StarLettersRound.fresh(Random(8)).endingPending)
    }

    @Test
    fun oldCompletedSaveStaysReadableWithoutCreatingAnEnding() {
        val cards = orderedRound().cards.joinToString("")
        val legacy = requireNotNull(StarLettersRound.restore("1|$cards|255|-1|7"))
        assertTrue(legacy.complete)
        assertFalse(legacy.endingPending)
        assertEquals(7, legacy.latestLetter)
        assertNull(StarLettersRound.restore("2|$cards|0|-1|-1|1"))
    }

    @Test
    fun invalidSavedDecksAndInconsistentLetterChoicesCanBeReplaced() {
        val cards = orderedRound().cards.joinToString("")
        assertNull(StarLettersRound.restore(null))
        assertNull(StarLettersRound.restore("2|$cards|0|-1|-1"))
        assertNull(StarLettersRound.restore("1|${"0".repeat(16)}|0|-1|-1"))
        assertNull(StarLettersRound.restore("1|$cards|256|-1|1"))
        assertNull(StarLettersRound.restore("1|$cards|1|0|0"))
        assertNull(StarLettersRound.restore("1|$cards|0|16|-1"))
        assertNull(StarLettersRound.restore("1|$cards|1|-1|2"))
    }

    private fun orderedRound() = StarLettersRound(List(STAR_LETTER_CARDS) { it % STAR_LETTER_PAIRS })
}
