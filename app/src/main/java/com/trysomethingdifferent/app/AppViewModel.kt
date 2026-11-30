package com.trysomethingdifferent.app

import android.app.Application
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
import com.trysomethingdifferent.app.data.GameProgress
import com.trysomethingdifferent.app.data.InteractionEvent
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.OutingPurpose
import com.trysomethingdifferent.app.data.Period
import com.trysomethingdifferent.app.data.PlaceType
import com.trysomethingdifferent.app.data.Puzzle
import com.trysomethingdifferent.app.data.RankedRecommendation
import com.trysomethingdifferent.app.data.RecommendationEngine
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import com.trysomethingdifferent.app.data.Settings
import com.trysomethingdifferent.app.data.SkipReason
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen { HOME, BROWSE, DETAIL, GAMES, GAME, RELAX, DEALS, HISTORY, SETTINGS }

enum class BrowseStatus { READY, EMPTY, EXHAUSTED }

data class CompletedPuzzle(val title: String, val completedAt: Long)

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
    val puzzle: Puzzle? = null,
    val submittedOptionId: String? = null,
    val notice: String? = null,
    val availableItems: List<RecommendationItem> = emptyList(),
    val trialCity: String? = null,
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
    private var game: GameProgress? = null
    private var settingsReturn = AppScreen.HOME
    private var gamesReturn = AppScreen.HOME
    private var working = false

    init { retry() }

    fun retry() = action {
        mutableState.update { it.copy(loading = true, error = null) }
        repository.initialize()
        catalog = repository.catalog.first()
        active = repository.activeCard.first()
        game = repository.gameProgress.first()
        val restoredName: String? = savedState["screen"]
        val restoredScreen = AppScreen.entries.firstOrNull { it.name == restoredName }
        val restoredSettingsReturn: String? = savedState["settingsReturn"]
        val restoredHistoryReturn: String? = savedState["historyReturn"]
        val restoredGamesReturn: String? = savedState["gamesReturn"]
        settingsReturn = AppScreen.entries.find { it.name == restoredSettingsReturn } ?: AppScreen.HOME
        historyReturn = AppScreen.entries.find { it.name == restoredHistoryReturn } ?: AppScreen.HISTORY
        gamesReturn = AppScreen.entries.find { it.name == restoredGamesReturn } ?: AppScreen.HOME
        val history: List<Attempt> = repository.attempts.first()
        val settings = repository.settings.first()
        val puzzles = completedPuzzles()
        mutableState.update {
            it.copy(
                loading = false,
                settings = settings,
                availableItems = catalog.items,
                trialCity = catalog.trialCity,
                history = history,
                completedPuzzles = puzzles,
            )
        }
        val storedHistoryId: String? = savedState["historyDetailId"]
        val historical = history.find { it.id == storedHistoryId }
        val storedGame = game
        val persistedCard = active
        if (persistedCard != null) {
            browseSession = persistedCard.context
            allowGeneric = persistedCard.allowGenericWeekend
        }
        if (restoredScreen == AppScreen.DETAIL && historical != null) {
            showHistorical(historical)
        } else if (restoredScreen == AppScreen.GAME && storedGame != null && showGame(storedGame)) {
            return@action
        } else if (restoredScreen != null && restoredScreen in listOf(
                AppScreen.HISTORY, AppScreen.SETTINGS, AppScreen.GAMES, AppScreen.RELAX, AppScreen.DEALS,
            )) {
            setScreen(restoredScreen)
        } else {
            val card = active
            if (card != null) {
                val toDetail = restoredScreen == AppScreen.DETAIL ||
                    (restoredScreen == null && card.attemptId != null && !card.exhausted)
                if (!toDetail && card.isOldFood() && restoredScreen != AppScreen.HOME) {
                    begin(Scene.FOOD)
                } else {
                    applyCard(card, if (toDetail) AppScreen.DETAIL else AppScreen.BROWSE)
                    if (restoredScreen == AppScreen.HOME) setScreen(AppScreen.HOME)
                }
            } else {
                setScreen(AppScreen.HOME)
            }
        }
    }

    fun main() = action {
        val card = active
        if (card == null || card.isOldFood()) {
            begin(Scene.FOOD)
        } else {
            applyCard(card, AppScreen.BROWSE)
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

    fun chooseScene(scene: Scene) = action {
        if (scene == Scene.GAME) {
            openGameHub()
        } else {
            begin(scene)
        }
    }

    fun chooseTime(minutes: Int) = action {
        val settings = current.settings.copy(minutes = minutes)
        saveSettings(settings)
        val lastScene = browseSession?.scene
        begin(if (lastScene == Scene.WEEKEND) Scene.WEEKEND else Scene.FOOD)
    }

    fun chooseFoodCategory(category: FoodCategory) = updateFood {
        it.copy(foodCategory = category, foodBrand = null)
    }

    fun chooseFoodBrand(brand: String?) = updateFood { it.copy(foodBrand = brand) }

    fun chooseFoodBudget(budget: Int?) = updateFood { it.copy(foodBudget = budget) }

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

    private fun updateFood(transform: (Settings) -> Settings) = action {
        val settings = transform(current.settings)
        if (settings != current.settings || browseSession?.scene != Scene.FOOD) {
            saveSettings(settings)
            begin(Scene.FOOD)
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
        budget: Int?,
        city: String?,
        district: String?,
        novelty: Novelty,
        placeType: PlaceType?,
    ) = action {
        val scene = browseSession?.scene ?: active?.context?.scene ?: Scene.FOOD
        val settings = current.settings
        val selectedCity = city.clean()
        saveSettings(settings.copy(
            minutes = minutes,
            budget = if (scene == Scene.WEEKEND) budget else settings.budget,
            foodBudget = if (scene == Scene.FOOD) budget else settings.foodBudget,
            city = if (scene == Scene.WEEKEND) selectedCity else settings.city,
            district = if (scene == Scene.WEEKEND) district.clean() else settings.district,
            novelty = novelty,
            placeType = if (scene == Scene.WEEKEND) placeType else settings.placeType,
            genericWeekend = if (scene == Scene.WEEKEND) selectedCity == null else settings.genericWeekend,
        ))
        begin(scene)
    }

    fun nextCard() = action { advance(EventAction.NEXT) }

    fun restartBrowse() = action {
        val session = browseSession ?: active?.context
        if (session != null) browse(session.copy(id = newId(), period = period()), allowGeneric)
    }

    fun useGenericWeekend() = action {
        if (current.settings.city == null) saveSettings(current.settings.copy(genericWeekend = true))
        val session = sessionFor(Scene.WEEKEND).copy(district = null)
        browse(session, generic = true)
    }

    fun openDetail() = action {
        val card = active ?: return@action
        if (card.exhausted) return@action
        logCard(card, EventAction.OPEN, key = "open")
        applyCard(card, AppScreen.DETAIL)
    }

    fun accept() = action {
        if (historyDetailId != null && current.attempt?.item?.scene == Scene.GAME) {
            resumeOrStartGame()
            return@action
        }
        if (historyDetailId != null) return@action
        val card = active ?: return@action
        if (card.exhausted) return@action
        if (card.item.scene == Scene.GAME) {
            resumeOrStartGame()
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

    fun startDeduction() = action { resumeOrStartGame() }

    fun startRelax() = action { setScreen(AppScreen.RELAX) }

    fun returnToGames() = action { setScreen(AppScreen.GAMES) }

    fun submit(optionId: String) = action {
        val progress = game ?: return@action
        val puzzle = current.puzzle ?: return@action
        if (progress.selectedOptionId != null || puzzle.options.none { it.id == optionId }) return@action
        repository.submitGame(progress, optionId, puzzle, now())
        game = repository.gameProgress.first()
        game?.let(::showGame)
        refreshHistory()
    }

    fun nextPuzzle() = action { newGame() }

    fun resetLearning() = action {
        saveSettings(current.settings.copy(learningResetAt = now()))
        val activeSession = browseSession
        if (activeSession != null) {
            browse(activeSession.copy(id = newId(), period = period()), allowGeneric, AppScreen.SETTINGS)
        }
        mutableState.update { it.copy(notice = "学习记录已清除，体验仍可在历史里查看") }
    }

    fun back() = action {
        when (current.screen) {
            AppScreen.HOME -> Unit
            AppScreen.BROWSE, AppScreen.DEALS, AppScreen.HISTORY -> setScreen(AppScreen.HOME)
            AppScreen.GAMES -> if (gamesReturn == AppScreen.BROWSE && current.session != null) {
                setScreen(AppScreen.BROWSE)
            } else {
                setScreen(AppScreen.HOME)
            }
            AppScreen.GAME, AppScreen.RELAX -> setScreen(AppScreen.GAMES)
            AppScreen.SETTINGS -> if (settingsReturn == AppScreen.BROWSE && current.session == null) {
                val scene = browseSession?.scene ?: active?.context?.scene ?: Scene.FOOD
                begin(scene)
            } else {
                setScreen(settingsReturn)
            }
            AppScreen.DETAIL -> {
                if (historyDetailId != null) {
                    clearHistoricalDetail()
                    setScreen(historyReturn)
                } else {
                    val card = active
                    when {
                        card == null -> setScreen(AppScreen.HOME)
                        card.isOldFood() -> begin(Scene.FOOD)
                        else -> applyCard(card, AppScreen.BROWSE)
                    }
                }
            }
        }
    }

    fun presented() {
        val card = active ?: return
        if (current.screen != AppScreen.BROWSE || card.exhausted || current.card?.id != card.item.id) return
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
                working = false
            }
        }
    }

    private suspend fun saveSettings(value: Settings) {
        repository.saveSettings(value)
        mutableState.update { it.copy(settings = value) }
    }

    private suspend fun begin(scene: Scene, screen: AppScreen = AppScreen.BROWSE) {
        val session = sessionFor(scene)
        val generic = scene == Scene.WEEKEND &&
            (session.city?.let { !isTrialCity(it) } ?: current.settings.genericWeekend)
        browse(session, generic, screen)
    }

    private suspend fun browse(session: SessionContext, generic: Boolean, screen: AppScreen = AppScreen.BROWSE) {
        clearHistoricalDetail()
        browseSession = session
        allowGeneric = generic
        val needsCity = session.scene == Scene.WEEKEND && session.city == null && !generic
        val ranked = if (needsCity) emptyList() else rank(session, generic)
        val first = ranked.firstOrNull()
        if (first == null) {
            repository.setActiveCard(null)
            active = null
            mutableState.update {
                it.copy(session = session, card = null, reason = null, attempt = null,
                    browseStatus = BrowseStatus.EMPTY, needsCity = needsCity)
            }
            setScreen(screen)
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
            applyCard(card, screen)
        }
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
        applyCard(newCard, AppScreen.BROWSE)
    }

    private suspend fun rerankQueue() {
        val card = active ?: return
        val ranked = rank(card.context, card.allowGenericWeekend)
        val reordered = card.copy(orderedIds = ranked.map { it.item.id })
        repository.setActiveCard(reordered)
        active = reordered
    }

    private suspend fun rank(session: SessionContext, generic: Boolean): List<RankedRecommendation> =
        RecommendationEngine.rank(
            catalog.items, session, current.settings, current.history, repository.events.first(), now(),
            allowGenericWeekend = generic,
        )

    private fun applyCard(value: ActiveCard, screen: AppScreen) {
        clearHistoricalDetail()
        active = value
        browseSession = value.context
        allowGeneric = value.allowGenericWeekend
        val attempt = current.history.find { it.id == value.attemptId }
        mutableState.update {
            it.copy(
                session = value.context,
                card = value.item.takeUnless { value.exhausted },
                reason = value.reason.takeUnless { value.exhausted },
                attempt = attempt.takeUnless { value.exhausted },
                browseStatus = if (value.exhausted) BrowseStatus.EXHAUSTED else BrowseStatus.READY,
                needsCity = false,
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
    ) = repository.logEvent(
        InteractionEvent(
            id = key?.let { "${card.context.id}:${card.item.id}:$it" } ?: newId(),
            context = card.context,
            item = card.item,
            action = action,
            at = now(),
            reason = reason,
            attemptId = card.attemptId,
        ),
    )

    private suspend fun resumeOrStartGame() {
        val stored = game
        if (stored != null && stored.selectedOptionId == null && showGame(stored)) return
        newGame()
    }

    private fun openGameHub() {
        gamesReturn = current.screen.takeIf { it == AppScreen.BROWSE } ?: AppScreen.HOME
        savedState["gamesReturn"] = gamesReturn.name
        setScreen(AppScreen.GAMES)
    }

    private suspend fun newGame() {
        val puzzle = RecommendationEngine.pickPuzzle(
            catalog.puzzles, repository.events.first(), now(), current.settings.learningResetAt,
        ) ?: return
        val progress = GameProgress(newId(), puzzle.id, sessionFor(Scene.GAME), now())
        repository.saveGame(progress, puzzle)
        game = progress
        showGame(progress)
    }

    private fun showGame(progress: GameProgress): Boolean {
        val puzzle = catalog.puzzles.find { it.id == progress.puzzleId } ?: return false
        mutableState.update { it.copy(puzzle = puzzle, submittedOptionId = progress.selectedOptionId) }
        setScreen(AppScreen.GAME)
        return true
    }

    private fun setScreen(screen: AppScreen) {
        savedState["screen"] = screen.name
        mutableState.update { it.copy(screen = screen) }
    }

    private fun sessionFor(scene: Scene): SessionContext = with(current.settings) {
        SessionContext(
            id = newId(), scene = scene, period = period(),
            minutes = minutes.takeUnless { scene == Scene.GAME },
            budget = when (scene) {
                Scene.FOOD -> foodBudget
                Scene.WEEKEND -> budget
                Scene.GAME -> null
            },
            city = city.takeIf { scene == Scene.WEEKEND },
            district = district.takeIf { scene == Scene.WEEKEND && city != null },
            novelty = novelty,
            placeType = placeType.takeIf { scene == Scene.WEEKEND },
            foodCategory = foodCategory.takeIf { scene == Scene.FOOD },
            foodBrand = foodBrand.takeIf { scene == Scene.FOOD },
            outingPurpose = outingPurpose.takeIf { scene == Scene.WEEKEND },
        )
    }

    private fun isTrialCity(city: String): Boolean =
        city.removeSuffix("市").equals(catalog.trialCity?.removeSuffix("市"), ignoreCase = true) ||
            (city.equals("Shanghai", ignoreCase = true) && catalog.trialCity == "上海")

    private fun period(): Period = when (LocalTime.now().hour) {
        in 5..10 -> Period.MORNING
        in 11..14 -> Period.LUNCH
        in 15..17 -> Period.AFTERNOON
        else -> Period.EVENING
    }

    private fun String?.clean() = this?.trim()?.takeIf(String::isNotEmpty)
    private fun ActiveCard.isOldFood() = item.scene == Scene.FOOD && item.foodCategory == null
    private fun newId(): String = UUID.randomUUID().toString()
    private fun now(): Long = System.currentTimeMillis()
}
