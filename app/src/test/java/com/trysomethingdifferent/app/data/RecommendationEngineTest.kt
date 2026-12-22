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

    @Test fun surpriseSkipsEmptyCategoriesWithoutRelaxingLimits() {
        val meal = food.copy(foodCategory = FoodCategory.MEAL, budgetFen = 1300)
        val drink = food.copy(foodCategory = FoodCategory.MILK_TEA, foodBrand = "茶店")
        val settings = Settings(dietExclusions = setOf("含蛋奶"))
        val items = listOf(
            item("noodles").copy(foodCategory = FoodCategory.MEAL, menuPriceFen = 1301),
            item("tea").copy(foodCategory = FoodCategory.MILK_TEA, brand = "茶店", dietTags = setOf("含蛋奶")),
            item("another").copy(foodCategory = FoodCategory.MILK_TEA, brand = "别家"),
            place("garden", 1),
        )
        val options = listOf(meal, drink, weekend)
        assertEquals(weekend, RecommendationEngine.pickSession(options, items, settings, now, false))
        assertEquals(null, RecommendationEngine.pickSession(options, items.dropLast(1), settings, now, false))
        assertEquals(null, RecommendationEngine.pickSession(options, items, settings, now, true))
    }

    @Test fun surpriseOnlyUsesGenericActivitiesWhenCityIsOptionalOrUnsupported() {
        val generic = item("walk").copy(scene = Scene.WEEKEND)
        val emptyCity = weekend.copy(city = null)
        val otherCity = weekend.copy(city = "成都", district = "武侯区")
        val items = listOf(generic, place("garden", 1))
        fun pick(context: SessionContext, allowGeneric: Boolean) =
            RecommendationEngine.pickSession(listOf(context), items, Settings(), now, allowGeneric)
        assertEquals(null, pick(emptyCity, false))
        assertEquals(emptyCity, pick(emptyCity, true))
        assertEquals(otherCity, pick(otherCity, false))
    }

    @Test
    fun exactBudgetAndEligibleBundlesPrecedeOrdinaryRecommendations() {
        val date = chinaDate(now)
        val offer = DiningDeal(DiningPlatform.MEITUAN, "上海", "双杯", "仅到店", cities = setOf("上海"))
        val bundle = item("bundle").copy(menuPriceFen = 1990, maxPrice = 20, deal = offer, verifiedOn = date.toString())
        val cheaper = item("ordinary").copy(menuPriceFen = 1200)
        val expired = bundle.copy(id = "old", verifiedOn = date.minusDays(31).toString())
        val future = bundle.copy(id = "future", deal = offer.copy(validFrom = date.plusDays(1)))
        val items = listOf(cheaper, expired, future, bundle, bundle.copy(id = "above", menuPriceFen = 1991))
        assertEquals(listOf("bundle", "ordinary"), rank(items, food.copy(budgetFen = 1990, city = "上海市")).map { it.item.id })
        assertEquals(listOf("ordinary"), rank(items, food.copy(budgetFen = 1989)).map { it.item.id })
        assertEquals(listOf("bundle", "ordinary"), rank(items, food.copy(budgetFen = 1990, city = "杭州")).map { it.item.id })
        assertTrue(rank(items, food.copy(budgetFen = 995)).isEmpty())
        assertEquals(1990, yuanToFen("19.90"))
        assertEquals(null, yuanToFen("19.901"))
        assertEquals(null, yuanToFen("-1"))
    }

    @Test
    fun mealAndDrinkOffersKeepTheirScopesWithWeekendAndLegacyDiningLocations() {
        val date = chinaDate(now).toString()
        val shanghai = DiningDeal(DiningPlatform.MEITUAN, "上海参与门店", "到店套餐", "核销", cities = setOf("上海"))
        val unknown = shanghai.copy(scope = "限参与门店，名单待核对", cities = emptySet())
        val preferences = Settings(city = "杭州", district = "西湖区")
        for (category in listOf(FoodCategory.MEAL, FoodCategory.MILK_TEA)) {
            val regional = item("regional").copy(
                brand = "同一品牌", foodCategory = category, deal = shanghai, verifiedOn = date, menuPriceFen = 899,
            )
            val unlisted = regional.copy(id = "unlisted", deal = unknown)
            val items = listOf(regional, unlisted)
            val newSession = food.copy(foodCategory = category)
            val legacySession = newSession.copy(city = "南京", district = "鼓楼区")

            assertEquals(items.toSet(), rank(items, newSession, preferences).map { it.item }.toSet())
            assertEquals(items.toSet(), rank(items, legacySession, preferences).map { it.item }.toSet())
            assertEquals(newSession, legacySession.withoutLegacyDiningLocation())
        }

        val outing = weekend.copy(district = "黄浦区")
        assertEquals(outing, outing.withoutLegacyDiningLocation())
    }

    @Test
    fun membershipBreakfastAndHistoricalPricesNeverLeakIntoOrdinaryBudgetMatches() {
        val date = java.time.LocalDate.of(2026, 12, 1)
        val cutoff = java.time.LocalTime.of(10, 30)
        val offer = DiningDeal(DiningPlatform.MEITUAN, "参与餐厅", "早餐两件套", "上午核销",
            validUntil = date.plusDays(28), redeemBefore = cutoff, periods = setOf(Period.MORNING))
        val breakfast = item("breakfast").copy(menuPriceFen = 990, deal = offer, verifiedOn = date.toString())
        val member = breakfast.copy(id = "member", deal = offer.copy(requiresMembership = true))
        val current = item("ordinary").copy(menuPriceFen = 999)
        val history = current.copy(id = "archived-price", priceHistorical = true)
        val ended = current.copy(id = "ended", menuArchived = true)
        val all = listOf(breakfast, member, current, history, ended)
        fun choices(time: String, includeMember: Boolean = false) = RecommendationEngine.rank(
            all, food.copy(period = Period.MORNING, budgetFen = 999), Settings(includeMemberOffers = includeMember),
            emptyList(), emptyList(), java.time.OffsetDateTime.parse("2026-12-01T${time}+08:00").toInstant().toEpochMilli()
        ).map { it.item.id }
        assertEquals(listOf("breakfast", "ordinary"), choices("10:29:59"))
        assertEquals(setOf("breakfast", "member", "ordinary"), choices("10:29:59", true).toSet())
        assertEquals(listOf("ordinary"), choices("10:30:00", true))
        assertFalse(breakfast.hasCurrentOffer(date.plusDays(8)))
        val milk = breakfast.copy(dietTags = setOf("含蛋奶"), deal = offer.copy(periods = emptySet(), redeemBefore = null))
        assertTrue(RecommendationEngine.rank(listOf(milk), food, Settings(dietExclusions = setOf("含蛋奶")),
            emptyList(), emptyList(), date.atStartOfDay(java.time.ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()).isEmpty())
    }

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
    fun coffeeAndGrandpasMilkTeaStayInTheirOwnRecommendations() {
        val luckin = item("luckin").copy(
            brand = "瑞幸咖啡", foodCategory = FoodCategory.COFFEE, minPrice = null, maxPrice = null,
        )
        val cotti = luckin.copy(id = "cotti", brand = "库迪咖啡")
        val luckyCup = luckin.copy(id = "luckycup", brand = "幸运咖")
        val starbucks = luckin.copy(id = "starbucks", title = "馥芮白", brand = "星巴克", dietTags = setOf("含蛋奶"))
        val grandpa = item("grandpa").copy(title = "塞外玫瑰烤奶", brand = "爷爷不泡茶", foodCategory = FoodCategory.MILK_TEA)
        val fruitTea = item("fruit").copy(foodCategory = FoodCategory.FRUIT_TEA)
        val items = listOf(luckin, cotti, luckyCup, starbucks, grandpa, fruitTea)
        val coffee = food.copy(foodCategory = FoodCategory.COFFEE)

        assertEquals(setOf(luckin, cotti, luckyCup, starbucks), rank(items, coffee).map { it.item }.toSet())
        assertEquals(listOf(cotti), rank(items, coffee.copy(foodBrand = "库迪咖啡")).map { it.item })
        assertEquals(listOf(starbucks), rank(items, coffee.copy(foodBrand = "星巴克")).map { it.item })
        assertTrue(rank(items, coffee.copy(foodBrand = "星巴克"),
            settings = Settings(dietExclusions = setOf("含蛋奶"))).isEmpty())
        assertTrue(rank(items, coffee.copy(budgetFen = 1500)).isEmpty())
        assertEquals(listOf(grandpa), rank(items, food.copy(
            foodCategory = FoodCategory.MILK_TEA, foodBrand = "爷爷不泡茶",
        )).map { it.item })
        assertEquals(listOf(fruitTea), rank(items, food.copy(foodCategory = FoodCategory.FRUIT_TEA)).map { it.item })
    }

    @Test
    fun decimalMenuPriceRespectsTheWholeYuanBudget() {
        val noodles = item("noodles").copy(minPrice = 19, maxPrice = 20, menuPriceFen = 1999)
        assertTrue(rank(listOf(noodles), food.copy(budget = 19)).isEmpty())
        assertEquals(listOf(noodles), rank(listOf(noodles), food.copy(budget = 20)).map { it.item })
    }

    @Test
    fun zeroBudgetStillIncludesFreeOutingsWithLegacyYuanPrices() {
        val free = place("free", 1).copy(minPrice = 0, maxPrice = 0)
        val paid = free.copy(id = "paid", maxPrice = 10)
        val unknown = free.copy(id = "unknown", maxPrice = null)
        assertEquals(listOf(free), rank(listOf(paid, unknown, free), weekend.copy(budget = 0)).map { it.item })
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

}
