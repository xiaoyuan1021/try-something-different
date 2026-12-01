package com.trysomethingdifferent.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {
    private val day = 86_400_000L
    private val now = 70 * day
    private val food = SessionContext("food-session", Scene.FOOD, Period.LUNCH)
    private val weekend = SessionContext("weekend-session", Scene.WEEKEND, Period.AFTERNOON, city = "上海市")

    @Test
    fun latestExperienceAffectsItsOwnSceneWithoutLearningFromBrowseEvents() {
        val mild = item("mild", tag = "清鲜")
        val sour = item("sour", tag = "酸香")
        val items = listOf(mild, sour)
        val initial = rank(items)
        val viewed = event("open", sour, action = EventAction.OPEN)
        val skipped = event("next", sour, action = EventAction.NEXT)
        assertEquals(initial, rank(items, events = listOf(viewed, skipped)))

        val tried = experience(sour, feedback = null)
        assertEquals(initial, rank(items, attempts = listOf(tried)))
        val liked = tried.copy(feedback = Feedback.AGAIN, feedbackAt = now)
        assertEquals(sour.id, rank(items, attempts = listOf(liked)).first().item.id)
        val edited = liked.copy(feedback = Feedback.DISLIKE)
        assertEquals(mild.id, rank(items, attempts = listOf(edited)).first().item.id)
        val markedNeutral = liked.copy(feedback = Feedback.NEUTRAL)
        assertEquals(initial, rank(items, attempts = listOf(markedNeutral)))

        assertEquals(initial, rank(items, attempts = listOf(liked.copy(context = weekend))))
        assertEquals(initial, rank(items, attempts = listOf(liked.copy(feedbackAt = now - 31 * day))))
        assertEquals(
            initial,
            rank(items, settings = Settings(learningResetAt = now - 2), attempts = listOf(liked.copy(feedbackAt = now - 5))),
        )
    }

    @Test
    fun samePeriodDistanceRejectionDownranksKnownDistanceBandForSevenDays() {
        val far = place("far", distanceBand = 3)
        val otherFar = place("other-far", distanceBand = 3)
        val near = place("near", distanceBand = 1)
        val items = listOf(far, otherFar, near)
        val rejection = event("too-far", far, weekend, EventAction.REJECT, SkipReason.FAR)

        assertEquals(far.id, rank(items, weekend).first().item.id)
        val ranked = rank(items, weekend, events = listOf(rejection))
        assertEquals(near.id, ranked.first().item.id)
        val scores = ranked.associate { it.item.id to it.score }
        assertTrue(scores.getValue(far.id) < scores.getValue(otherFar.id))
        assertEquals(far.id, rank(items, weekend.copy(period = Period.MORNING), events = listOf(rejection)).first().item.id)
        assertEquals(far.id, rank(items, weekend, events = listOf(rejection.copy(at = now - 8 * day))).first().item.id)
    }

    @Test
    fun explorationRespectsEveryHardConditionAndOffersAnUnfamiliarTheme() {
        val initial = item("first", theme = "A")
        val familiarTheme = item("familiar", theme = "B")
        val lessFamiliarTheme = item("less-familiar", theme = "C")
        val newTheme = item("new", theme = "D")
        val tooExpensive = item("expensive", theme = "E").copy(maxPrice = 61)
        val priceUnknown = item("unknown", theme = "F").copy(maxPrice = null)
        val tooSlow = item("slow", theme = "G").copy(minutes = 55)
        val excluded = item("excluded", theme = "H").copy(dietTags = setOf("含海鲜"))
        val eligible = listOf(initial, familiarTheme, lessFamiliarTheme, newTheme)
        val context = food.copy(minutes = 25, budget = 60)
        val ranked = rank(
            items = eligible + listOf(tooExpensive, priceUnknown, tooSlow, excluded),
            context = context,
            settings = Settings(dietExclusions = setOf("含海鲜")),
            attempts = listOf(experience(familiarTheme, null), experience(lessFamiliarTheme, null)),
        )

        assertEquals(eligible.toSet(), ranked.map { it.item }.toSet())
        assertEquals(listOf("first", "familiar", "new"), ranked.take(3).map { it.item.id })
        assertTrue(rank(eligible, context, seenIds = eligible.map { it.id }.toSet()).isEmpty())
    }

    @Test
    fun strictDistrictRequiresVerifiedLocationAndGenericCanBeChosenWithoutDistrict() {
        val matching = place("matching", 2).copy(district = "黄浦区")
        val otherDistrict = place("other", 2).copy(district = "静安区")
        val unverified = matching.copy(id = "unverified", sourceUrl = null)
        val generic = item("generic").copy(scene = Scene.WEEKEND, placeType = PlaceType.INDOOR)
        val items = listOf(matching, otherDistrict, unverified, generic)
        val strict = weekend.copy(district = "黄浦", placeType = PlaceType.INDOOR)

        assertEquals(listOf("matching"), rank(items, strict).map { it.item.id })
        assertTrue(rank(items, strict, allowGenericWeekend = true).isEmpty())
        assertEquals(listOf("generic"), rank(items, strict.copy(district = null), allowGenericWeekend = true).map { it.item.id })
        assertEquals(listOf("generic"), rank(items, strict.copy(city = "南京", district = null)).map { it.item.id })
    }

    @Test
    fun curatedCitiesMatchTheirAliasesWithoutMixingPlaces() {
        val locations = listOf("上海", "苏州", "杭州", "南京").map { city -> place(city, 1).copy(city = city) }
        val generic = item("generic").copy(scene = Scene.WEEKEND)
        val catalog = ContentCatalog(items = locations + generic)
        assertEquals(listOf("上海", "苏州", "杭州", "南京"), catalog.outingCities)

        val aliases = listOf("Shanghai", "苏州市", "Hangzhou", " Nanjing ")
        for ((place, alias) in locations.zip(aliases)) {
            assertEquals(listOf(place), rank(catalog.items, weekend.copy(city = alias)).map { it.item })
        }
        assertEquals(listOf(generic), rank(catalog.items, weekend.copy(city = "无锡")).map { it.item })
    }

    @Test
    fun puzzlePickerFocusesOnUnplayedPuzzlesAndRotatesAfterAllHaveBeenPlayed() {
        val first = puzzle("first")
        val second = puzzle("second")
        val games = listOf(first, second)
        val game = SessionContext("game-session", Scene.GAME, Period.AFTERNOON)
        val firstPlay = event("started-first", first.asRecommendationItem(), game, EventAction.GAME_STARTED).copy(at = now - day)
        val secondPlay = event("completed-second", second.asRecommendationItem(), game, EventAction.GAME_COMPLETED)
        assertEquals(first, RecommendationEngine.pickPuzzle(games, emptyList(), now))
        assertEquals(second, RecommendationEngine.pickPuzzle(games, listOf(firstPlay), now))
        assertEquals(first, RecommendationEngine.pickPuzzle(games, listOf(firstPlay, secondPlay), now))
    }

    @Test
    fun explicitFamiliarPlaceOnlyAppearsWhenItsUnknownConditionsAreAllowed() {
        val defaultItems = listOf(item("normal"))
        val settings = Settings(familiarPlaces = listOf(FamiliarPlace("shop", "常去面馆")))
        assertFalse(rank(defaultItems).any { it.item.familiarPlaceId != null })
        assertTrue(rank(defaultItems, settings = settings).any { it.item.placeName == "常去面馆" })
        assertFalse(rank(defaultItems, context = food.copy(budget = 60), settings = settings)
            .any { it.item.familiarPlaceId != null })
    }

    @Test
    fun brandCategoryAndBudgetConstrainEveryRandomizedSuggestion() {
        val fruit = item("fruit").copy(brand = "古茗", foodCategory = FoodCategory.FRUIT_TEA)
        val eligible = listOf(fruit, fruit.copy(id = "second"), fruit.copy(id = "third"))
        val items = eligible + listOf(
            fruit.copy(id = "other-brand", brand = "茶百道"),
            fruit.copy(id = "milk", foodCategory = FoodCategory.MILK_TEA),
            fruit.copy(id = "over-budget", maxPrice = 21),
            fruit.copy(id = "unknown-price", maxPrice = null),
        )
        val context = food.copy(foodCategory = FoodCategory.FRUIT_TEA, foodBrand = "古茗", budget = 20)
        val first = rank(items, context)
        assertEquals(eligible.toSet(), first.map { it.item }.toSet())
        assertEquals(first, rank(items, context))
        val heads = (1..24).map { rank(items, context.copy(id = "session-$it")).first().item.id }.toSet()
        assertTrue(heads.size > 1)
    }

    @Test
    fun decimalMenuPriceRespectsTheWholeYuanBudget() {
        val noodles = item("noodles").copy(minPrice = 19, maxPrice = 20, menuPriceFen = 1999)
        assertTrue(rank(listOf(noodles), food.copy(budget = 19)).isEmpty())
        assertEquals(listOf(noodles), rank(listOf(noodles), food.copy(budget = 20)).map { it.item })
    }

    @Test
    fun outingPurposeIntersectsWithLocationAndBudget() {
        val walk = place("walk", 1).copy(outingPurposes = setOf(OutingPurpose.WALK, OutingPurpose.PHOTO))
        val scenic = place("museum", 1).copy(outingPurposes = setOf(OutingPurpose.SCENIC))
        val generic = item("generic").copy(scene = Scene.WEEKEND, outingPurposes = setOf(OutingPurpose.WALK))
        val results = listOf(walk, scenic, generic, walk.copy(id = "expensive", maxPrice = 40))
        val context = weekend.copy(outingPurpose = OutingPurpose.WALK, budget = 20)
        assertEquals(listOf(walk), rank(results, context).map { it.item })
        assertEquals(listOf(generic), rank(results, context, allowGenericWeekend = true).map { it.item })
    }

    private fun rank(
        items: List<RecommendationItem>,
        context: SessionContext = food,
        settings: Settings = Settings(),
        attempts: List<Attempt> = emptyList(),
        events: List<InteractionEvent> = emptyList(),
        seenIds: Set<String> = emptySet(),
        allowGenericWeekend: Boolean = false,
    ) = RecommendationEngine.rank(items, context, settings, attempts, events, now, seenIds, allowGenericWeekend)

    private fun item(id: String, tag: String = "清鲜", theme: String = "面食") = RecommendationItem(
        id = id,
        scene = Scene.FOOD,
        title = id,
        change = "换个口味",
        firstStep = "看菜单",
        primaryTag = tag,
        theme = theme,
        novelty = Novelty.DIFFERENT,
        minutes = 20,
        minPrice = 10,
        maxPrice = 20,
    )

    private fun place(id: String, distanceBand: Int) = item(id).copy(
        scene = Scene.WEEKEND,
        placeName = id,
        city = "上海",
        district = "静安区",
        mapKeyword = "上海 " + id,
        sourceUrl = "https://example.com/",
        verifiedOn = "2026-11-30",
        distanceBand = distanceBand,
        placeType = PlaceType.INDOOR,
    )

    private fun experience(item: RecommendationItem, feedback: Feedback?) = Attempt(
        id = item.id,
        item = item,
        context = food,
        createdAt = now - 60,
        completedAt = now - 30,
        status = AttemptStatus.COMPLETED,
        feedback = feedback,
        feedbackAt = feedback?.let { now - 20 },
    )

    private fun event(
        id: String,
        item: RecommendationItem,
        context: SessionContext = food,
        action: EventAction,
        reason: SkipReason? = null,
    ) = InteractionEvent(id, context, item, action, now, reason)

    private fun puzzle(id: String) = Puzzle(
        id,
        id,
        listOf("one", "two", "three"),
        listOf(PuzzleOption("a", "A"), PuzzleOption("b", "B"), PuzzleOption("c", "C")),
        "a",
        "answer",
    )
}
