package com.trysomethingdifferent.app

import com.trysomethingdifferent.app.data.Settings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test

class RecommendationActionQueueTest {
    private val errors = mutableListOf<Exception>()
    private val queue = RecommendationActionQueue(CoroutineScope(Dispatchers.Unconfined)) { errors.add(it) }

    @Test
    fun swipesCoalesceWithoutCrossingAClickAndBackFollowsAcceptJustOnce() {
        val firstSave = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        fun select(item: String) = queue.submit(FeedWork(FeedOperation.SELECT, "s", item)) { events += item }
        fun accept() = queue.submit(FeedWork(FeedOperation.ACCEPT, "s", "c")) {
            events += "accept c"
            queue.screenChanged(AppScreen.DETAIL)
        }
        fun back() = queue.submit(FeedWork(FeedOperation.BACK, "s")) {
            events += "back"
            queue.screenChanged(AppScreen.BROWSE)
        }
        queue.submit(FeedWork(FeedOperation.SELECT, "s", "a")) { firstSave.await(); events += "a" }
        select("b")
        select("c")
        accept()
        accept()
        select("d")
        back()
        back()
        firstSave.complete(Unit)
        assertEquals(listOf("a", "c", "accept c", "back"), events)
    }

    @Test
    fun consecutiveFiltersApplyToLatestSettingsAndSurviveFeedWork() {
        val firstSave = CompletableDeferred<Unit>()
        var settings = Settings()
        val observations = mutableListOf<Int?>()
        queue.submit { firstSave.await() }
        queue.submit { settings = settings.copy(drinkBudgetFen = 1500) }
        queue.submit(FeedWork(FeedOperation.SELECT, "s", "tea")) { observations += settings.drinkBudgetFen }
        queue.submit { settings = settings.copy(drinkBudgetFen = 2000) }
        queue.submit { settings = settings.copy(drinkBrand = "茶") }
        firstSave.complete(Unit)
        assertEquals(listOf(1500), observations)
        assertEquals(Settings(drinkBudgetFen = 2000, drinkBrand = "茶"), settings)
    }

    @Test
    fun queuedToggleClicksEachFlipTheCurrentMemberFlagAndPreferenceTag() {
        val save = CompletableDeferred<Unit>()
        val original = Settings(foodLikes = setOf("清淡"), weekendLikes = setOf("散步"), learningResetAt = 9)
        var settings = original
        val afterFirstClicks = mutableListOf<Settings>()
        fun edit(change: (Settings) -> Settings) = queue.submit { settings = change(settings) }
        queue.submit { save.await() }
        repeat(2) { index ->
            edit { it.toggleMemberOffers() }
            edit { it.toggleDietExclusion("辣") }
            edit { it.toggleFoodLike("清淡") }
            edit { it.toggleWeekendLike("拍照") }
            if (index == 0) queue.submit { afterFirstClicks += settings }
        }
        save.complete(Unit)
        assertEquals(listOf(original.copy(includeMemberOffers = true, dietExclusions = setOf("辣"),
            foodLikes = emptySet(), weekendLikes = setOf("散步", "拍照"))), afterFirstClicks)
        assertEquals(original, settings)
    }

    @Test
    fun aNewPageDiscardsOldInputsIncludingBackFromAnotherSession() {
        val save = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        queue.submit(FeedWork(FeedOperation.OPEN, "new", "coffee")) {
            save.await()
            queue.screenChanged(AppScreen.DETAIL)
        }
        queue.submit { events += "old filter" }
        queue.submit(FeedWork(FeedOperation.BACK, "old")) { events += "back" }
        save.complete(Unit)
        queue.submit { events += "detail input" }
        assertEquals(listOf("detail input"), events)
    }

    @Test
    fun aFailedSaveDiscardsDependentInputsAndAllowsRetry() {
        val save = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        queue.submit { save.await(); error("write failed") }
        queue.submit { events += "accept" }
        save.complete(Unit)
        queue.submit { events += "retry" }
        assertEquals(listOf("write failed"), errors.map { it.message })
        assertEquals(listOf("retry"), events)
    }
}
