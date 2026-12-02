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

    @Test fun restoreReopensTheFocusedCardInTheSameSessionWithItsSavedPosition() {
        val added = entry("new_dish")
        val saved = ActiveCard(session, first.item, setOf(second.item.id, first.item.id),
            orderedIds = listOf(second.item.id, "withdrawn", first.item.id))
        val reranked = first.copy(score = 2.0, reason = "新的推荐理由")

        val restored = requireNotNull(saved.restoreFeed(listOf(added, reranked, second)))

        assertEquals(listOf(second, reranked, added), restored.items)
        assertEquals(saved.copy(reason = reranked.reason,
            orderedIds = listOf(second.item.id, first.item.id, added.item.id)), restored.card)
    }

    @Test fun changedUnacceptedCardOrMissingCandidateRequiresANewSession() {
        val saved = ActiveCard(session, first.item)
        val changed = first.copy(item = first.item.copy(title = "新套餐"))

        assertNull(saved.restoreFeed(listOf(second, changed)))
        assertNull(saved.restoreFeed(listOf(second)))
        assertNull(saved.copy(attemptId = "saved").restoreFeed(emptyList()))
    }

    @Test fun restoredAcceptedCardKeepsItsAttemptWhenTheCatalogDescriptionChanges() {
        val saved = ActiveCard(session, first.item, setOf(first.item.id), attemptId = "saved",
            orderedIds = listOf(first.item.id))
        val changed = first.copy(item = first.item.copy(change = "新介绍"))

        val restored = requireNotNull(saved.restoreFeed(listOf(changed)))

        assertEquals(saved.copy(item = changed.item, reason = changed.reason), restored.card)
    }
}
