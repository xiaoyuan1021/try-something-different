package com.trysomethingdifferent.app.ui

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleFieldTest {
    @Test
    fun bubblesVaryInSizeColorAndMotion() {
        val field = field()
        val bubbles = field.bubbles.toList()
        val previousPositions = bubbles.associateWith { it.x to it.y }
        assertTrue(bubbles.map { it.radius }.distinct().size > 1)
        assertTrue(bubbles.map { it.colorIndex }.distinct().size > 1)

        field.advance(0.25f)

        for (bubble in field.bubbles) {
            val (previousX, previousY) = previousPositions.getValue(bubble)
            assertNotEquals(previousX, bubble.x, 0.001f)
            assertTrue(bubble.y < previousY)
            assertTrue(bubble.x in bubble.radius..(340f - bubble.radius))
        }
    }

    @Test
    fun motionUsesElapsedTimeAcrossFrameRates() {
        val sixtyFrames = field()
        val oneStep = field()

        repeat(60) { sixtyFrames.advance(1f / 60f) }
        oneStep.advance(1f)

        assertEquals(oneStep.bubbles.last().x, sixtyFrames.bubbles.last().x, 0.001f)
        assertEquals(oneStep.bubbles.last().y, sixtyFrames.bubbles.last().y, 0.001f)
    }

    @Test
    fun tapHitsTheDrawnBubbleAndReplacementContinuesToRise() {
        val field = field()
        val oldCount = field.bubbles.size
        val tapped = field.bubbles.last()

        assertFalse(field.popAt(-1f, tapped.y))
        assertTrue(field.popAt(tapped.x, tapped.y))
        assertFalse(tapped in field.bubbles)
        assertEquals(0f, field.bursts.single().progress, 0f)
        assertEquals(oldCount, field.bubbles.size)
        val replacement = field.bubbles.first()
        assertTrue(replacement.y > 580f)

        repeat(30) { field.advance(1f / 30f) }

        assertTrue(field.bursts.isEmpty())
        assertTrue(replacement.y - replacement.radius < 580f)
        assertTrue(replacement in field.bubbles)
    }

    @Test
    fun bubblesThatLeaveTheTopReplenishAndResetClearsBursts() {
        val field = field()
        val initial = field.bubbles.toSet()

        repeat(900) { field.advance(1f / 30f) }

        assertEquals(initial.size, field.bubbles.size)
        assertFalse(field.bubbles.any(initial::contains))
        assertTrue(field.popVisible())
        assertEquals(1, field.bursts.size)

        field.reset()

        assertTrue(field.bursts.isEmpty())
        assertEquals(initial.size, field.bubbles.size)
        assertTrue(field.bubbles.all { it.y in it.radius..(580f - it.radius) })
    }

    private fun field() = BubbleField(Random(1021)).apply { resize(340f, 580f) }
}
