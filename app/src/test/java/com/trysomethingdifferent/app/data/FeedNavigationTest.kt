package com.trysomethingdifferent.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedNavigationTest {
    private val session = SessionContext("dinner", Scene.FOOD, Period.EVENING)
    private fun entry(id: String) = RankedRecommendation(
        RecommendationItem(id, Scene.FOOD, id, "换道菜", "点单", "咸香", "正餐", Novelty.SAFE), 1.0, id,
    )
    private val first = entry("fried_noodles")
    private val second = entry("chicken_rice")

    @Test fun restoreKeepsSwipeOrderAndDropsUnavailableItemsBeforeAppendingNewOnes() {
        val new = entry("sliced_noodles")
        assertEquals(listOf(second, first, new),
            restoreFeedOrder(listOf(new, first, second), listOf("withdrawn", second.item.id, second.item.id, first.item.id)))
        assertEquals(listOf(new, first, second), restoreFeedOrder(listOf(new, first, second), emptyList()))
    }

    @Test fun backAndForwardKeepTheSameDishAndOnlyRecoverThisSessionsAcceptance() {
        val original = ActiveCard(session, first.item, setOf(first.item.id), attemptId = "saved",
            orderedIds = listOf(first.item.id, second.item.id))
        val history = listOf(Attempt("saved", first.item, session, 10),
            Attempt("other", second.item, session.copy(id = "yesterday"), 5))
        val next = original.focusOn(second, history)
        assertNull(next.attemptId)
        val back = next.focusOn(first, history)
        assertEquals("saved", back.attemptId)
        assertEquals(first.item, back.item)
        assertEquals(original.orderedIds, back.orderedIds)
        assertEquals(setOf(first.item.id, second.item.id), back.seenIds)
        assertEquals(next, back.focusOn(second, history))
    }
}
