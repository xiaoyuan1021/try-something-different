package com.trysomethingdifferent.app

import android.app.Application
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.trysomethingdifferent.app.data.ActiveCard
import com.trysomethingdifferent.app.data.AppRepository
import com.trysomethingdifferent.app.data.Attempt
import com.trysomethingdifferent.app.data.ContentCatalog
import com.trysomethingdifferent.app.data.EventAction
import com.trysomethingdifferent.app.data.Feedback
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.InteractionEvent
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.OutingPurpose
import com.trysomethingdifferent.app.data.Period
import com.trysomethingdifferent.app.data.PlaceType
import com.trysomethingdifferent.app.data.RankedRecommendation
import com.trysomethingdifferent.app.data.RecommendationEngine
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import com.trysomethingdifferent.app.data.Settings
import com.trysomethingdifferent.app.data.SkipReason
import com.trysomethingdifferent.app.data.StoredJson
import com.trysomethingdifferent.app.data.chinaDate
import com.trysomethingdifferent.app.data.focusOn
import com.trysomethingdifferent.app.data.hasCurrentOffer
import com.trysomethingdifferent.app.data.redeemableAt
import com.trysomethingdifferent.app.data.restoreFeedOrder
import com.trysomethingdifferent.app.data.outingCityKey
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen { HOME, BROWSE, DETAIL, GAMES, RELAX, MERGE, STAR_LETTERS, DEALS, HISTORY, SETTINGS }

enum class BrowseStatus { READY, EMPTY, EXHAUSTED }

data class CompletedPuzzle(val title: String, val completedAt: Long)

private enum class FeedOperation { SELECT, OPEN, ACCEPT, REJECT, BACK }

private data class FeedWork(
    val operation: FeedOperation,
    val sessionId: String? = null,
    val itemId: String? = null,
    val reason: SkipReason? = null,
)

data class AppState(
    val loading: Boolean = true,
    val error: String? = null,
    val screen: AppScreen = AppScreen.HOME,
    val settings: Settings = Settings(),
    val session: SessionContext? = null,
    val card: RecommendationItem? = null,
    val reason: String? = null,
    val browseStatus: BrowseStatus = BrowseStatus.READY,
    val attempt: Attempt? = null,
    val history: List<Attempt> = emptyList(),
    val notice: String? = null,
    val availableItems: List<RecommendationItem> = emptyList(),
    val outingCities: List<String> = emptyList(),
    val feedItems: List<RankedRecommendation> = emptyList(),
    val outingGallery: List<RankedRecommendation>? = null,
    val needsCity: Boolean = false,
    val completedPuzzles: List<CompletedPuzzle> = emptyList(),
)

class AppViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val mutableState = MutableStateFlow(AppState())
    val state = mutableState.asStateFlow()

    private val current get() = mutableState.value
    private var catalog = ContentCatalog()
    private var active: ActiveCard? = null
    private var browseSession: SessionContext? = null
    private var allowGeneric = false
    private var historyDetailId: String? = null
    private var historyReturn = AppScreen.HISTORY
    private var settingsReturn = AppScreen.HOME
    private var gamesReturn = AppScreen.HOME
    private var working = false
    private val pendingFeedWork = ArrayDeque<FeedWork>()
    private var runningFeedWork: FeedWork? = null

    init { retry() }

    fun retry() = action {
        mutableState.update { it.copy(loading = true, error = null) }
        repository.initialize()
        catalog = repository.catalog.first()
        active = repository.activeCard.first()
        val restoredName: String? = savedState["screen"]
        val restoredScreen = if (restoredName == "GAME") AppScreen.GAMES else AppScreen.entries.firstOrNull { it.name == restoredName }
        val restoredSettingsReturn: String? = savedState["settingsReturn"]
        val restoredHistoryReturn: String? = savedState["historyReturn"]
        val restoredGamesReturn: String? = savedState["gamesReturn"]
        settingsReturn = AppScreen.entries.find { it.name == restoredSettingsReturn } ?: AppScreen.HOME
        historyReturn = AppScreen.entries.find { it.name == restoredHistoryReturn } ?: AppScreen.HISTORY
        gamesReturn = AppScreen.entries.find { it.name == restoredGamesReturn } ?: AppScreen.HOME
        val history: List<Attempt> = repository.attempts.first()
        val previousSettings = repository.settings.first()
        val settings = previousSettings.copy(
            foodBrand = availableBrand(previousSettings.foodBrand, FoodCategory.MEAL),
            drinkBrand = availableBrand(previousSettings.drinkBrand, previousSettings.drinkCategory),
        )
        if (settings != previousSettings) repository.saveSettings(settings)
        val puzzles = completedPuzzles()
        mutableState.update {
            it.copy(
                loading = false,
                settings = settings,
                availableItems = catalog.items,
                outingCities = catalog.outingCities,
                history = history,
                completedPuzzles = puzzles,
            )
        }
        val storedHistoryId: String? = savedState["historyDetailId"]
        val historical = history.find { it.id == storedHistoryId }
        val persistedCard = active
        val emptyBrowse = savedState.get<Bundle>("emptyBrowse")
        browseSession = persistedCard?.context ?: emptyBrowse?.getString("session")?.let(StoredJson::session)
        allowGeneric = persistedCard?.allowGenericWeekend ?: (emptyBrowse?.getBoolean("allowGenericWeekend") == true)
        if (restoredScreen == AppScreen.DETAIL && historical != null) {
            showHistorical(historical)
        } else if (restoredScreen != null && restoredScreen in listOf(
                AppScreen.HISTORY, AppScreen.SETTINGS, AppScreen.GAMES, AppScreen.RELAX, AppScreen.MERGE, AppScreen.STAR_LETTERS, AppScreen.DEALS,
            )) {
            setScreen(restoredScreen)
        } else if (persistedCard != null) {
            val toDetail = restoredScreen == AppScreen.DETAIL ||
                (restoredScreen == null && persistedCard.attemptId != null && !persistedCard.exhausted)
            when {
                toDetail && refreshChangedFood(persistedCard) -> Unit
                toDetail -> applyCard(persistedCard, AppScreen.DETAIL)
                restoredScreen == AppScreen.HOME -> applyCard(persistedCard, AppScreen.HOME)
                else -> resumeBrowse()
            }
        } else if (restoredScreen == AppScreen.BROWSE && browseSession != null) {
            resumeBrowse()
        } else {
            setScreen(AppScreen.HOME)
        }
    }

    fun goHome() = action { setScreen(AppScreen.HOME) }

    fun openDeals() = action { setScreen(AppScreen.DEALS) }

    fun openHistory() = action {
        refreshHistory()
        setScreen(AppScreen.HISTORY)
    }

    fun openSettings() = action {
        if (current.screen != AppScreen.SETTINGS) {
            settingsReturn = current.screen
            savedState["settingsReturn"] = settingsReturn.name
        }
        setScreen(AppScreen.SETTINGS)
    }

    fun openMeals() = action { begin(Scene.FOOD, category = FoodCategory.MEAL) }

    fun openDrinks() = action { begin(Scene.FOOD, category = current.settings.drinkCategory) }

    fun openOutings() = action { begin(Scene.WEEKEND) }

    fun chooseDrinkCategory(category: FoodCategory) = updateDining(category) { settings, _ ->
        settings.copy(drinkCategory = category, drinkBrand = null)
    }

    fun chooseFoodBrand(brand: String?) = updateDining { settings, drinks ->
        if (drinks) settings.copy(drinkBrand = brand) else settings.copy(foodBrand = brand)
    }

    fun includeMemberOffers(include: Boolean) = updateDining { settings, _ -> settings.copy(includeMemberOffers = include) }

    fun chooseFoodBudget(limitFen: Int?) = updateDining { settings, drinks ->
        if (drinks) settings.copy(drinkBudgetFen = limitFen) else settings.copy(foodBudgetFen = limitFen)
    }

    fun chooseOutingCity(city: String) = action {
        val selected = outingCityKey(city) ?: return@action
        if (outingCityKey(browseSession?.city) == selected && !allowGeneric) return@action
        val settings = current.settings
        val district = settings.district.takeIf { outingCityKey(settings.city) == selected }
        saveSettings(settings.copy(city = selected, district = district, genericWeekend = false))
        begin(Scene.WEEKEND)
    }

    fun chooseOutingPurpose(purpose: OutingPurpose?) = action {
        if (purpose != current.settings.outingPurpose) {
            saveSettings(current.settings.copy(outingPurpose = purpose))
            val previous = browseSession
            if (previous?.scene == Scene.WEEKEND && allowGeneric) {
                browse(previous.copy(id = newId(), outingPurpose = purpose), generic = true)
            } else {
                begin(Scene.WEEKEND)
            }
        }
    }

    private fun updateDining(
        category: FoodCategory? = null,
        transform: (Settings, Boolean) -> Settings,
    ) = action {
        val previousCategory = browseSession?.foodCategory ?: FoodCategory.MEAL
        val settings = transform(current.settings, previousCategory != FoodCategory.MEAL)
        if (settings != current.settings || browseSession?.scene != Scene.FOOD) {
            saveSettings(settings)
            begin(Scene.FOOD, category = category ?: previousCategory)
        }
    }

    fun updateSettings(settings: Settings) = action {
        val previous = current.settings
        val updated = settings.copy(learningResetAt = previous.learningResetAt)
        if (updated != previous) {
            saveSettings(updated)
            val scene = browseSession?.scene ?: active?.context?.scene
            if (scene != null) begin(scene, AppScreen.SETTINGS)
        }
        mutableState.update { it.copy(notice = "偏好已保存") }
    }

    fun updateSession(
        minutes: Int?,
        budgetFen: Int?,
        city: String?,
        district: String?,
        novelty: Novelty,
        placeType: PlaceType?,
    ) = action {
        val scene = browseSession?.scene ?: active?.context?.scene ?: Scene.FOOD
        val drinks = browseSession?.foodCategory?.let { it != FoodCategory.MEAL } == true
        val settings = current.settings
        val selectedCity = outingCityKey(city)
        saveSettings(settings.copy(
            minutes = if (scene == Scene.WEEKEND) minutes else settings.minutes,
            foodMinutes = if (scene == Scene.FOOD && !drinks) minutes else settings.foodMinutes,
            drinkMinutes = if (scene == Scene.FOOD && drinks) minutes else settings.drinkMinutes,
            budget = if (scene == Scene.WEEKEND) budgetFen?.div(100) else settings.budget,
            foodBudgetFen = if (scene == Scene.FOOD && !drinks) budgetFen else settings.foodBudgetFen,
            diningCity = if (scene == Scene.FOOD) selectedCity else settings.diningCity,
            drinkBudgetFen = if (scene == Scene.FOOD && drinks) budgetFen else settings.drinkBudgetFen,
            city = if (scene == Scene.WEEKEND) selectedCity else settings.city,
            district = if (scene == Scene.WEEKEND) district.clean() else settings.district,
            novelty = novelty,
            placeType = if (scene == Scene.WEEKEND) placeType else settings.placeType,
            genericWeekend = if (scene == Scene.WEEKEND) selectedCity == null else settings.genericWeekend,
        ))
        begin(scene, category = browseSession?.foodCategory ?: FoodCategory.MEAL)
    }

    fun nextCard() = action { advance(EventAction.NEXT) }

    fun selectFeedItem(sessionId: String, id: String) = enqueueFeedWork(FeedWork(FeedOperation.SELECT, sessionId, id))

    fun openFeedItem(sessionId: String, id: String) = enqueueFeedWork(FeedWork(FeedOperation.OPEN, sessionId, id))

    fun acceptFeedItem(sessionId: String, id: String) = enqueueFeedWork(FeedWork(FeedOperation.ACCEPT, sessionId, id))

    fun skipFeedItem(sessionId: String, id: String, reason: SkipReason?) =
        enqueueFeedWork(FeedWork(FeedOperation.REJECT, sessionId, id, reason))

    fun backFromFeed(sessionId: String, id: String?) {
        if (current.session?.id != sessionId) return
        if (id != null) selectFeedItem(sessionId, id)
        back()
    }

    private fun feedEntry(work: FeedWork): RankedRecommendation? {
        val state = current
        if (state.screen != AppScreen.BROWSE || state.session?.id != work.sessionId) return null
        return state.feedItems.firstOrNull { it.item.id == work.itemId }
    }

    private fun enqueueFeedWork(work: FeedWork) {
        if (work.operation != FeedOperation.BACK && feedEntry(work) == null) return
        if (work.operation == FeedOperation.SELECT) {
            // Coalesce consecutive settlements without moving them past a deliberate click or back press.
            if (pendingFeedWork.lastOrNull()?.operation == FeedOperation.SELECT) pendingFeedWork.removeLast()
            if (pendingFeedWork.isEmpty() && work == runningFeedWork) return
        } else if (work == runningFeedWork || work in pendingFeedWork) {
            return
        }
        pendingFeedWork.addLast(work)
        dispatchFeedWork()
    }

    private fun dispatchFeedWork() {
        if (working) return
        val work = pendingFeedWork.removeFirstOrNull() ?: return
        runningFeedWork = work
        action {
            if (work.operation == FeedOperation.BACK) {
                navigateBack()
                return@action
            }
            val entry = feedEntry(work) ?: return@action
            val card = focusFeedItem(work, entry) ?: return@action
            when (work.operation) {
                FeedOperation.OPEN -> showCardDetail(card)
                FeedOperation.ACCEPT -> acceptCard(card)
                FeedOperation.REJECT -> advance(EventAction.REJECT, work.reason)
                FeedOperation.SELECT, FeedOperation.BACK -> Unit
            }
        }
    }

    private suspend fun focusFeedItem(work: FeedWork, entry: RankedRecommendation): ActiveCard? {
        val card = active?.takeIf { it.context.id == work.sessionId } ?: return null
        if (card.item.id == entry.item.id && !card.exhausted) return card
        val time = now()
        val periods = entry.item.deal?.periods.orEmpty()
        if (!entry.item.hasCurrentOffer(chinaDate(time)) || !entry.item.redeemableAt(time) ||
            (periods.isNotEmpty() && period() !in periods)
        ) {
            browse(card.context.copy(id = newId(), period = period()), card.allowGenericWeekend)
            return null
        }
        val next = card.focusOn(entry, current.history)
        repository.setActiveCard(next, cardEvent(card, EventAction.NEXT))
        applyCard(next, AppScreen.BROWSE)
        return next
    }

    fun restartBrowse() = action {
        val session = browseSession ?: active?.context
        if (session != null) browse(session.copy(id = newId(), period = period()), allowGeneric)
    }

    fun useGenericWeekend() = action {
        saveSettings(current.settings.copy(genericWeekend = true))
        val session = sessionFor(Scene.WEEKEND).copy(district = null)
        browse(session, generic = true)
    }

    fun openOutingGallery() = action {
        val session = browseSession ?: return@action
        if (current.screen != AppScreen.BROWSE || session.scene != Scene.WEEKEND ||
            allowGeneric || !isCuratedCity(session.city)
        ) return@action
        val options = rank(session, generic = false).filter { it.item.hasVerifiedLocation }
        mutableState.update { it.copy(outingGallery = options) }
    }

    fun closeOutingGallery() {
        mutableState.update { it.copy(outingGallery = null) }
    }

    fun openOutingFromGallery(id: String) = action {
        val previous = active ?: return@action
        val gallery = current.outingGallery ?: return@action
        val selected = gallery.firstOrNull { it.item.id == id } ?: return@action
        val card = previous.focusOn(selected, current.history)
        repository.setActiveCard(card)
        showCardDetail(card)
    }

    private suspend fun showCardDetail(card: ActiveCard) {
        logCard(card, EventAction.OPEN, key = "open")
        applyCard(card, AppScreen.DETAIL)
    }

    fun accept() = action {
        if (historyDetailId != null && current.attempt?.item?.scene == Scene.GAME) {
            openGameHub()
            return@action
        }
        if (historyDetailId != null) return@action
        val card = active ?: return@action
        acceptCard(card)
    }

    private suspend fun acceptCard(card: ActiveCard) {
        if (card.exhausted || refreshChangedFood(card)) return
        if (card.item.scene == Scene.GAME) {
            openGameHub()
        } else {
            val attempt = repository.accept(card, now())
            refreshHistory()
            val accepted = card.copy(attemptId = attempt.id)
            applyCard(accepted, AppScreen.DETAIL)
        }
    }

    fun tried() = action {
        val attempt = current.attempt ?: return@action
        repository.markTried(attempt.id, now())
        synchronizeAttempt(attempt.id)
    }

    fun feedback(value: Feedback) = action {
        val attempt = current.attempt ?: return@action
        repository.setFeedback(attempt.id, value, now())
        synchronizeAttempt(attempt.id)
        rerankQueue()
    }

    fun skip(reason: SkipReason?) = action {
        if (historyDetailId == null) advance(EventAction.REJECT, reason)
    }

    fun openAttempt(id: String) = action {
        historyReturn = current.screen.takeIf { it == AppScreen.HOME } ?: AppScreen.HISTORY
        savedState["historyReturn"] = historyReturn.name
        current.history.find { it.id == id }?.let(::showHistorical)
    }

    fun startGame() = action { openGameHub() }

    fun startStarLetters() = action { setScreen(AppScreen.STAR_LETTERS) }
    fun startMerge() = action { setScreen(AppScreen.MERGE) }

    fun startRelax() = action { setScreen(AppScreen.RELAX) }

    fun resetLearning() = action {
        saveSettings(current.settings.copy(learningResetAt = now()))
        val activeSession = browseSession
        if (activeSession != null) {
            browse(activeSession.copy(id = newId(), period = period()), allowGeneric, AppScreen.SETTINGS)
        }
        mutableState.update { it.copy(notice = "学习记录已清除，体验仍可在历史里查看") }
    }

    fun back() {
        if (runningFeedWork != null || pendingFeedWork.isNotEmpty()) enqueueFeedWork(FeedWork(FeedOperation.BACK))
        else action { navigateBack() }
    }

    private suspend fun navigateBack() {
        when (current.screen) {
            AppScreen.HOME -> Unit
            AppScreen.BROWSE, AppScreen.DEALS, AppScreen.HISTORY -> setScreen(AppScreen.HOME)
            AppScreen.GAMES -> if (gamesReturn == AppScreen.BROWSE && browseSession != null) {
                resumeBrowse()
            } else {
                setScreen(AppScreen.HOME)
            }
            AppScreen.RELAX, AppScreen.MERGE, AppScreen.STAR_LETTERS -> setScreen(AppScreen.GAMES)
            AppScreen.SETTINGS -> if (settingsReturn == AppScreen.BROWSE) {
                resumeBrowse()
            } else {
                setScreen(settingsReturn)
            }
            AppScreen.DETAIL -> {
                if (historyDetailId != null) {
                    clearHistoricalDetail()
                    setScreen(historyReturn)
                } else {
                    if (active == null) setScreen(AppScreen.HOME) else resumeBrowse()
                }
            }
        }
    }

    fun presented(sessionId: String, itemId: String) {
        val card = active ?: return
        if (current.screen != AppScreen.BROWSE || card.exhausted || card.context.id != sessionId ||
            card.item.id != itemId || current.card?.id != itemId
        ) return
        viewModelScope.launch {
            try {
                logCard(card, EventAction.IMPRESSION, key = "visible")
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                Log.w("TrySomethingDifferent", "Unable to record card impression", failure)
            }
        }
    }

    fun clearNotice() { mutableState.update { it.copy(notice = null) } }

    private fun action(operation: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch {
            try {
                operation()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                Log.e("TrySomethingDifferent", "Unable to update app state", failure)
                mutableState.update { it.copy(loading = false, error = "暂时未能读取或保存数据，请重试。") }
            } finally {
                runningFeedWork = null
                working = false
                dispatchFeedWork()
            }
        }
    }

    private suspend fun saveSettings(value: Settings) {
        repository.saveSettings(value)
        mutableState.update { it.copy(settings = value) }
    }

    private suspend fun begin(
        scene: Scene,
        screen: AppScreen = AppScreen.BROWSE,
        category: FoodCategory = browseSession?.foodCategory ?: FoodCategory.MEAL,
    ) {
        val session = sessionFor(scene, category)
        val generic = scene == Scene.WEEKEND &&
            (current.settings.genericWeekend || session.city?.let { !isCuratedCity(it) } == true)
        browse(session, generic, screen)
    }

    private suspend fun browse(context: SessionContext, generic: Boolean, screen: AppScreen = AppScreen.BROWSE) {
        val session = if (generic && context.scene == Scene.WEEKEND) context.copy(district = null) else context
        val ranked = if (session.needsWeekendCity(generic)) emptyList() else rank(session, generic)
        val first = ranked.firstOrNull()
        if (first == null) {
            repository.setActiveCard(null)
            savedState["emptyBrowse"] = Bundle().apply {
                putString("session", StoredJson.session(session))
                putBoolean("allowGenericWeekend", generic)
            }
            applyEmptyBrowse(session, generic, screen)
        } else {
            val card = ActiveCard(
                context = session,
                item = first.item,
                seenIds = setOf(first.item.id),
                reason = first.reason,
                allowGenericWeekend = generic,
                orderedIds = ranked.map { it.item.id },
            )
            repository.setActiveCard(card)
            applyCard(card, screen, ranked)
        }
    }

    private suspend fun refreshChangedFood(card: ActiveCard): Boolean {
        if (card.item.scene != Scene.FOOD || card.attemptId != null) return false
        val context = card.context.copy(
            period = period(),
            foodBrand = availableBrand(card.context.foodBrand, card.context.foodCategory),
        )
        val currentItem = rank(context, false).firstOrNull { it.item.id == card.item.id }?.item
        if (currentItem == card.item) return false
        browse(context.copy(id = newId()), generic = false)
        mutableState.update { it.copy(notice = "菜单或团购条件已变，已按当前报价重新推荐") }
        return true
    }

    private suspend fun resumeBrowse() {
        val card = active
        val session = browseSession
        when {
            session?.scene == Scene.FOOD && availableBrand(session.foodBrand, session.foodCategory) != session.foodBrand ->
                begin(Scene.FOOD, category = session.foodCategory ?: FoodCategory.MEAL)
            card?.isOldFood() == true -> begin(Scene.FOOD)
            card != null && refreshChangedFood(card) -> Unit
            session?.scene == Scene.WEEKEND && allowGeneric && !current.settings.genericWeekend && isCuratedCity(session.city) ->
                browse(session.copy(id = newId(), city = outingCityKey(session.city)), generic = false)
            session?.scene == Scene.WEEKEND && allowGeneric && session.district != null ->
                browse(session.copy(id = newId()), generic = true)
            card != null && card.attemptId == null && catalog.items.any { it.id == card.item.id && it != card.item } ->
                browse(card.context.copy(id = newId()), card.allowGenericWeekend)
            card != null -> {
                val feed = restoreFeedOrder(rank(card.context, card.allowGenericWeekend), card.orderedIds)
                val selected = feed.firstOrNull { it.item.id == card.item.id }
                if (selected == null) {
                    browse(card.context.copy(id = newId()), card.allowGenericWeekend)
                } else {
                    val ids = feed.map { it.item.id }
                    val restored = card.copy(item = selected.item, reason = selected.reason, orderedIds = ids)
                    if (restored != card) repository.setActiveCard(restored)
                    applyCard(restored, AppScreen.BROWSE, feed)
                }
            }
            session != null -> applyEmptyBrowse(session, allowGeneric, AppScreen.BROWSE)
            else -> begin(Scene.FOOD)
        }
    }

    private fun availableBrand(brand: String?, category: FoodCategory?): String? = brand?.takeIf { name ->
        catalog.items.any { it.brand == name && it.foodCategory == category }
    }

    private fun isCuratedCity(city: String?): Boolean = outingCityKey(city) in catalog.outingCities

    private fun applyEmptyBrowse(session: SessionContext, generic: Boolean, screen: AppScreen) {
        clearHistoricalDetail()
        active = null
        browseSession = session
        allowGeneric = generic
        mutableState.update {
            it.copy(
                session = session,
                card = null,
                feedItems = emptyList(),
                reason = null,
                attempt = null,
                browseStatus = BrowseStatus.EMPTY,
                needsCity = session.needsWeekendCity(generic),
                outingGallery = null,
            )
        }
        setScreen(screen)
    }

    private suspend fun advance(event: EventAction, rejection: SkipReason? = null) {
        val previous = active ?: return
        if (previous.exhausted) return
        logCard(previous, event, reason = rejection)

        val ranked = rank(previous.context, previous.allowGenericWeekend)
        val rankedById = ranked.associateBy { it.item.id }
        val queue = if (rejection != null || previous.orderedIds.isEmpty()) {
            ranked.map { it.item.id }
        } else {
            (previous.orderedIds + ranked.map { it.item.id }).distinct()
        }
        val next = queue.asSequence().filterNot(previous.seenIds::contains)
            .mapNotNull(rankedById::get).firstOrNull()
        val newCard = if (next == null) previous.copy(exhausted = true) else previous.copy(
            item = next.item,
            seenIds = previous.seenIds + next.item.id,
            attemptId = null,
            reason = next.reason,
            orderedIds = queue,
        )
        repository.setActiveCard(newCard)
        applyCard(newCard, AppScreen.BROWSE, restoreFeedOrder(ranked, queue))
    }

    private suspend fun rerankQueue() {
        val card = active ?: return
        val ranked = rank(card.context, card.allowGenericWeekend)
        val reordered = card.copy(orderedIds = ranked.map { it.item.id })
        repository.setActiveCard(reordered)
        active = reordered
        mutableState.update { it.copy(feedItems = ranked) }
    }

    private suspend fun rank(session: SessionContext, generic: Boolean): List<RankedRecommendation> {
        val events = repository.events.first()
        val state = current
        val items = catalog.items
        val context = if (session.scene == Scene.FOOD) session.copy(period = period()) else session
        return withContext(Dispatchers.Default) {
            RecommendationEngine.rank(items, context, state.settings, state.history, events, now(), allowGenericWeekend = generic)
        }
    }

    private fun applyCard(value: ActiveCard, screen: AppScreen, feed: List<RankedRecommendation> = current.feedItems) {
        clearHistoricalDetail()
        savedState.remove<Bundle>("emptyBrowse")
        active = value
        browseSession = value.context
        allowGeneric = value.allowGenericWeekend
        val attempt = current.history.find { it.id == value.attemptId }
        mutableState.update {
            it.copy(
                session = value.context,
                card = value.item.takeUnless { value.exhausted },
                feedItems = feed,
                reason = value.reason.takeUnless { value.exhausted },
                attempt = attempt.takeUnless { value.exhausted },
                browseStatus = if (value.exhausted) BrowseStatus.EXHAUSTED else BrowseStatus.READY,
                needsCity = false,
                outingGallery = null,
            )
        }
        setScreen(screen)
    }

    private fun showHistorical(attempt: Attempt) {
        historyDetailId = attempt.id
        savedState["historyDetailId"] = attempt.id
        mutableState.update {
            it.copy(session = attempt.context, card = attempt.item, attempt = attempt, reason = null,
                browseStatus = BrowseStatus.READY, needsCity = false)
        }
        setScreen(AppScreen.DETAIL)
    }

    private fun clearHistoricalDetail() {
        historyDetailId = null
        savedState["historyDetailId"] = null as String?
    }

    private suspend fun synchronizeAttempt(id: String) {
        refreshHistory()
        mutableState.update { it.copy(attempt = it.history.find { attempt -> attempt.id == id }) }
    }

    private suspend fun refreshHistory() {
        val history = repository.attempts.first()
        val puzzles = completedPuzzles()
        mutableState.update { it.copy(history = history, completedPuzzles = puzzles) }
    }

    private suspend fun completedPuzzles(): List<CompletedPuzzle> = repository.events.first()
        .filter { it.action == EventAction.GAME_COMPLETED }
        .sortedByDescending(InteractionEvent::at)
        .map { CompletedPuzzle(it.item.title, it.at) }

    private suspend fun logCard(
        card: ActiveCard,
        action: EventAction,
        reason: SkipReason? = null,
        key: String? = null,
    ) = repository.logEvent(cardEvent(card, action, reason, key))

    private fun cardEvent(card: ActiveCard, action: EventAction, reason: SkipReason? = null, key: String? = null) =
        InteractionEvent(
            id = key?.let { "${card.context.id}:${card.item.id}:$it" } ?: newId(),
            context = card.context,
            item = card.item,
            action = action,
            at = now(),
            reason = reason,
            attemptId = card.attemptId,
        )

    private fun openGameHub() {
        gamesReturn = current.screen.takeIf { it == AppScreen.BROWSE } ?: AppScreen.HOME
        savedState["gamesReturn"] = gamesReturn.name
        setScreen(AppScreen.GAMES)
    }

    private fun setScreen(screen: AppScreen) {
        savedState["screen"] = screen.name
        mutableState.update { it.copy(screen = screen) }
    }

    private fun sessionFor(scene: Scene, category: FoodCategory = FoodCategory.MEAL): SessionContext = with(current.settings) {
        val weekendCity = outingCityKey(city) ?: catalog.trialCity.takeUnless { genericWeekend }
        val drinks = category != FoodCategory.MEAL
        SessionContext(
            id = newId(), scene = scene, period = period(),
            minutes = when (scene) {
                Scene.FOOD -> if (drinks) drinkMinutes else foodMinutes
                Scene.WEEKEND -> minutes
                Scene.GAME -> null
            },
            budget = budget.takeIf { scene == Scene.WEEKEND },
            budgetFen = (if (drinks) drinkBudgetFen else foodBudgetFen).takeIf { scene == Scene.FOOD },
            city = when (scene) {
                Scene.FOOD -> diningCity
                Scene.WEEKEND -> weekendCity
                Scene.GAME -> null
            },
            district = district.takeIf { scene == Scene.WEEKEND && city != null },
            novelty = novelty,
            placeType = placeType.takeIf { scene == Scene.WEEKEND },
            foodCategory = category.takeIf { scene == Scene.FOOD },
            foodBrand = (if (drinks) drinkBrand else foodBrand).takeIf { scene == Scene.FOOD },
            outingPurpose = outingPurpose.takeIf { scene == Scene.WEEKEND },
        )
    }

    private fun period(): Period = when (LocalTime.now().hour) {
        in 5..10 -> Period.MORNING
        in 11..14 -> Period.LUNCH
        in 15..17 -> Period.AFTERNOON
        else -> Period.EVENING
    }

    private fun String?.clean() = this?.trim()?.takeIf(String::isNotEmpty)
    private fun SessionContext.needsWeekendCity(generic: Boolean) = scene == Scene.WEEKEND && city == null && !generic
    private fun ActiveCard.isOldFood() = item.scene == Scene.FOOD && item.foodCategory == null
    private fun newId(): String = UUID.randomUUID().toString()
    private fun now(): Long = System.currentTimeMillis()
}
