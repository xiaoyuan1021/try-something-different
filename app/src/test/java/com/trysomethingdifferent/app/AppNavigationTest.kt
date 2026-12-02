package com.trysomethingdifferent.app

import com.trysomethingdifferent.app.data.ActiveCard
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.Period
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppNavigationTest {
    private val selected = ActiveCard(
        context = SessionContext("lunch", Scene.FOOD, Period.LUNCH),
        item = RecommendationItem("rice", Scene.FOOD, "米饭", "换口味", "点单", "米饭", "午餐", Novelty.SAFE),
        seenIds = setOf("rice"),
        attemptId = "lunch:rice",
    )

    @Test fun coldStartRestoresAnAcceptedCardButReturnsUnacceptedCardsToBrowsing() {
        assertEquals(AppScreen.DETAIL, restoredDestination(null, selected, false, false))
        assertEquals(AppScreen.BROWSE, restoredDestination(null, selected.copy(attemptId = null), false, false))
        assertEquals(AppScreen.HOME, restoredDestination(null, null, false, false))
    }

    @Test fun detailNeedsADisplayableCardOrAnExistingHistoryEntry() {
        val exhausted = selected.copy(exhausted = true)
        assertEquals(AppScreen.DETAIL, restoredDestination(AppScreen.DETAIL, null, true, false))
        assertEquals(AppScreen.BROWSE, restoredDestination(AppScreen.DETAIL, exhausted, false, false))
        assertEquals(AppScreen.DETAIL, restoredDestination(AppScreen.DETAIL, exhausted, true, false))
        assertEquals(AppScreen.HOME, restoredDestination(AppScreen.DETAIL, null, false, false))
    }

    @Test fun savedTabAndEmptyBrowseTakePrecedenceOverColdStartDefaults() {
        assertEquals(AppScreen.SETTINGS, restoredDestination(AppScreen.SETTINGS, selected, false, false))
        assertEquals(AppScreen.HOME, restoredDestination(AppScreen.HOME, selected, false, false))
        assertEquals(AppScreen.BROWSE, restoredDestination(AppScreen.BROWSE, null, false, true))
        assertEquals(AppScreen.HOME, restoredDestination(AppScreen.BROWSE, null, false, false))
    }

    @Test fun savedRouteNamesStillDecodeAfterAnUpgrade() {
        assertEquals(AppScreen.GAMES, AppScreen.fromSavedName("GAME"))
        assertEquals(AppScreen.STAR_LETTERS, AppScreen.fromSavedName("STAR_LETTERS"))
        assertNull(AppScreen.fromSavedName("removed"))
    }
}
