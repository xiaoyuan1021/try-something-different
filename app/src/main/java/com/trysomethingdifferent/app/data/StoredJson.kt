package com.trysomethingdifferent.app.data

import org.json.JSONArray
import org.json.JSONObject

internal object StoredJson {
    // Menu revision 1 shipped with the original content-only catalog.
    fun catalogVersion(content: Int, menu: Int, deals: Int): Int {
        require(content > 0 && menu > 0 && deals > 0)
        return Math.addExact(Math.addExact(content, menu - 1), deals)
    }

    fun readCatalog(raw: String, chainMenu: String, diningDeals: String): ContentCatalog {
        val root = JSONObject(raw)
        val menu = JSONObject(chainMenu)
        val contentVersion = root.getInt("version")
        val menuVersion = menu.getInt("version")
        val deals = JSONObject(diningDeals)
        val dealItems = deals.objects("items").map { item(it, Scene.FOOD) }
        check(deals.getInt("version") > 0 && dealItems.all { it.deal != null })
        val chainItems = menu.objects("items").map { item(it, Scene.FOOD) } + dealItems
        check(contentVersion > 0 && menuVersion > 0 && chainItems.isNotEmpty())
        check(chainItems.all { !it.brand.isNullOrBlank() && it.foodCategory != null && !it.mapKeyword.isNullOrBlank() })
        val items = root.objects("items").map { item(it) }.filterNot { it.scene == Scene.FOOD } + chainItems
        val version = catalogVersion(contentVersion, menuVersion, deals.getInt("version"))
        val trialCity = root.stringOrNull("trialCity")
        check(items.distinctBy { it.id }.size == items.size)
        for (item in items) {
            check(listOf(item.id, item.title, item.change, item.firstStep, item.primaryTag, item.theme).none { it.isBlank() })
            check(item.minutes == null || item.minutes > 0)
            check(item.minPrice == null || item.minPrice >= 0)
            check(item.maxPrice == null || item.maxPrice >= (item.minPrice ?: 0))
            item.menuPriceFen?.let { fen ->
                val budgetYuan = (fen.toLong() + 99) / 100
                check(item.scene == Scene.FOOD && fen > 0 && item.minPrice == fen / 100 && item.maxPrice?.toLong() == budgetYuan)
            }
            item.deal?.let { deal ->
                check(item.menuPriceFen != null && item.sourceUrl?.startsWith("https://") == true)
                val date = java.time.LocalDate.parse(item.verifiedOn)
                check(deal.validUntil == null || !deal.validUntil.isBefore(deal.validFrom ?: date))
                check(listOf(deal.contents, deal.scope, deal.restrictions).all(String::isNotBlank))
            }
            check(item.distanceBand == null || item.distanceBand in 1..3)
            if (item.scene == Scene.WEEKEND && (item.city != null || item.placeName != null)) {
                check(item.hasVerifiedLocation)
            }
        }
        return ContentCatalog(version, trialCity, items)
    }

    fun item(raw: String): RecommendationItem = item(JSONObject(raw))

    fun item(value: RecommendationItem): String = itemObject(value).toString()

    private fun itemObject(value: RecommendationItem): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("scene", value.scene.name)
        put("title", value.title)
        put("change", value.change)
        put("firstStep", value.firstStep)
        put("primaryTag", value.primaryTag)
        put("theme", value.theme)
        put("novelty", value.novelty.name)
        put("minutes", value.minutes)
        put("minPrice", value.minPrice)
        put("maxPrice", value.maxPrice)
        put("dietTags", JSONArray(value.dietTags))
        put("placeType", value.placeType?.name)
        put("placeName", value.placeName)
        put("city", value.city)
        put("district", value.district)
        put("mapKeyword", value.mapKeyword)
        put("sourceUrl", value.sourceUrl)
        put("verifiedOn", value.verifiedOn)
        put("distanceBand", value.distanceBand)
        put("familiarPlaceId", value.familiarPlaceId)
        put("brand", value.brand)
        put("category", value.foodCategory?.name)
        put("menuLabel", value.menuLabel)
        put("menuPriceFen", value.menuPriceFen)
        if (value.priceHistorical) put("priceHistorical", true)
        if (value.menuArchived) put("menuArchived", true)
        value.deal?.let { deal ->
            put("deal", JSONObject().apply {
                put("platform", deal.platform.name)
                put("scope", deal.scope)
                put("contents", deal.contents)
                put("restrictions", deal.restrictions)
                put("validFrom", deal.validFrom?.toString())
                put("validUntil", deal.validUntil?.toString())
                put("cities", JSONArray(deal.cities))
                put("requiresMembership", deal.requiresMembership)
                put("periods", JSONArray(deal.periods.map { it.name }))
                put("redeemBefore", deal.redeemBefore?.toString())
            })
        }
        put("purposes", JSONArray(value.outingPurposes.map { it.name }))
    }

    private fun item(json: JSONObject, scene: Scene = Scene.valueOf(json.getString("scene"))): RecommendationItem = RecommendationItem(
        id = json.getString("id"),
        scene = scene,
        title = json.getString("title"),
        change = json.getString("change"),
        firstStep = json.getString("firstStep"),
        primaryTag = json.getString("primaryTag"),
        theme = json.getString("theme"),
        novelty = Novelty.valueOf(json.getString("novelty")),
        minutes = json.intOrNull("minutes"),
        minPrice = json.intOrNull("minPrice"),
        maxPrice = json.intOrNull("maxPrice"),
        dietTags = json.strings("dietTags").toSet(),
        placeType = json.stringOrNull("placeType")?.let(PlaceType::valueOf),
        placeName = json.stringOrNull("placeName"),
        city = json.stringOrNull("city"),
        district = json.stringOrNull("district"),
        mapKeyword = json.stringOrNull("mapKeyword"),
        sourceUrl = json.stringOrNull("sourceUrl"),
        verifiedOn = json.stringOrNull("verifiedOn"),
        distanceBand = json.intOrNull("distanceBand"),
        familiarPlaceId = json.stringOrNull("familiarPlaceId"),
        brand = json.stringOrNull("brand"),
        foodCategory = json.stringOrNull("category")?.let(FoodCategory::valueOf),
        menuLabel = json.stringOrNull("menuLabel"),
        outingPurposes = json.strings("purposes").map(OutingPurpose::valueOf).toSet(),
        menuPriceFen = json.intOrNull("menuPriceFen"),
        priceHistorical = json.optBoolean("priceHistorical"),
        menuArchived = json.optBoolean("menuArchived"),
        deal = json.optJSONObject("deal")?.let { offer ->
            DiningDeal(
                platform = DiningPlatform.valueOf(offer.getString("platform")),
                scope = offer.getString("scope"),
                contents = offer.getString("contents"),
                restrictions = offer.getString("restrictions"),
                validFrom = offer.stringOrNull("validFrom")?.let(java.time.LocalDate::parse),
                validUntil = offer.stringOrNull("validUntil")?.let(java.time.LocalDate::parse),
                cities = offer.strings("cities").toSet(),
                requiresMembership = offer.optBoolean("requiresMembership"),
                periods = offer.strings("periods").map(Period::valueOf).toSet(),
                redeemBefore = offer.stringOrNull("redeemBefore")?.let(java.time.LocalTime::parse),
            )
        },
    )

    fun session(raw: String): SessionContext = session(JSONObject(raw))

    fun session(value: SessionContext): String = sessionObject(value).toString()

    private fun sessionObject(value: SessionContext): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("scene", value.scene.name)
        put("period", value.period.name)
        put("budgetFen", value.budgetFen)
        put("minutes", value.minutes)
        put("budget", value.budget)
        put("city", value.city)
        put("district", value.district)
        put("novelty", value.novelty.name)
        put("placeType", value.placeType?.name)
        put("foodCategory", value.foodCategory?.name)
        put("foodBrand", value.foodBrand)
        put("outingPurpose", value.outingPurpose?.name)
    }

    private fun session(json: JSONObject): SessionContext = SessionContext(
        id = json.getString("id"),
        scene = Scene.valueOf(json.getString("scene")),
        period = Period.valueOf(json.getString("period")),
        budgetFen = json.intOrNull("budgetFen"),
        minutes = json.intOrNull("minutes"),
        budget = json.intOrNull("budget"),
        city = json.stringOrNull("city"),
        district = json.stringOrNull("district"),
        novelty = json.stringOrNull("novelty")?.let(Novelty::valueOf) ?: Novelty.DIFFERENT,
        placeType = json.stringOrNull("placeType")?.let(PlaceType::valueOf),
        foodCategory = json.stringOrNull("foodCategory")?.let(FoodCategory::valueOf),
        foodBrand = json.stringOrNull("foodBrand"),
        outingPurpose = json.stringOrNull("outingPurpose")?.let(OutingPurpose::valueOf),
    )

    fun settings(value: Settings): String = JSONObject().apply {
        put("city", value.city)
        put("district", value.district)
        put("minutes", value.minutes)
        put("budget", value.budget)
        put("novelty", value.novelty.name)
        put("placeType", value.placeType?.name)
        put("dietExclusions", JSONArray(value.dietExclusions))
        put("foodLikes", JSONArray(value.foodLikes))
        put("weekendLikes", JSONArray(value.weekendLikes))
        put("familiarPlaces", JSONArray(value.familiarPlaces.map { place ->
            JSONObject().put("id", place.id).put("name", place.name)
        }))
        put("learningResetAt", value.learningResetAt)
        put("genericWeekend", value.genericWeekend)
        put("foodBudgetFen", value.foodBudgetFen)
        put("diningCity", value.diningCity)
        put("includeMemberOffers", value.includeMemberOffers)
        put("foodBrand", value.foodBrand)
        put("foodMinutes", value.foodMinutes)
        put("drinkCategory", value.drinkCategory.name)
        put("drinkBrand", value.drinkBrand)
        put("drinkBudgetFen", value.drinkBudgetFen)
        put("drinkMinutes", value.drinkMinutes)
        put("outingPurpose", value.outingPurpose?.name)
    }.toString()

    fun settings(raw: String): Settings {
        val json = JSONObject(raw)
        val legacyCategory = json.stringOrNull("foodCategory")?.let(FoodCategory::valueOf) ?: FoodCategory.MEAL
        val separateDining = json.has("drinkCategory")
        val legacyDrink = !separateDining && legacyCategory != FoodCategory.MEAL
        val oldBudget = when {
            json.has("foodBudget") -> json.intOrNull("foodBudget")
            !separateDining && !json.has("foodCategory") -> json.intOrNull("budget")
            else -> null
        }
        val oldBrand = json.stringOrNull("foodBrand")
        val oldMinutes = json.intOrNull("minutes")
        return Settings(
            city = json.stringOrNull("city"),
            district = json.stringOrNull("district"),
            minutes = oldMinutes,
            budget = json.intOrNull("budget"),
            novelty = json.stringOrNull("novelty")?.let(Novelty::valueOf) ?: Novelty.DIFFERENT,
            placeType = json.stringOrNull("placeType")?.let(PlaceType::valueOf),
            dietExclusions = json.strings("dietExclusions").toSet(),
            foodLikes = json.strings("foodLikes").toSet(),
            weekendLikes = json.strings("weekendLikes").toSet(),
            familiarPlaces = json.objects("familiarPlaces").map {
                FamiliarPlace(it.getString("id"), it.getString("name"))
            },
            learningResetAt = json.optLong("learningResetAt"),
            genericWeekend = json.optBoolean("genericWeekend"),
            foodBudgetFen = json.intOrNull("foodBudgetFen") ?: oldBudget.takeUnless { legacyDrink }?.times(100),
            diningCity = json.stringOrNull("diningCity"),
            includeMemberOffers = json.optBoolean("includeMemberOffers"),
            foodBrand = oldBrand.takeUnless { legacyDrink },
            foodMinutes = if (separateDining) json.intOrNull("foodMinutes") else oldMinutes.takeUnless { legacyDrink },
            drinkCategory = json.stringOrNull("drinkCategory")?.let(FoodCategory::valueOf)
                ?: legacyCategory.takeIf { legacyDrink } ?: FoodCategory.MILK_TEA,
            drinkBrand = if (legacyDrink) oldBrand else json.stringOrNull("drinkBrand"),
            drinkBudgetFen = json.intOrNull("drinkBudgetFen") ?: (if (legacyDrink) oldBudget else json.intOrNull("drinkBudget"))?.times(100),
            drinkMinutes = if (legacyDrink) oldMinutes else json.intOrNull("drinkMinutes"),
            outingPurpose = json.stringOrNull("outingPurpose")?.let(OutingPurpose::valueOf),
        )
    }

    fun activeCard(value: ActiveCard): String = JSONObject().apply {
        put("context", sessionObject(value.context))
        put("item", itemObject(value.item))
        put("seenIds", JSONArray(value.seenIds))
        put("attemptId", value.attemptId)
        put("reason", value.reason)
        put("allowGenericWeekend", value.allowGenericWeekend)
        put("exhausted", value.exhausted)
        put("orderedIds", JSONArray(value.orderedIds))
    }.toString()

    fun activeCard(raw: String): ActiveCard {
        val json = JSONObject(raw)
        return ActiveCard(
            context = session(json.getJSONObject("context")),
            item = item(json.getJSONObject("item")),
            seenIds = json.strings("seenIds").toSet(),
            attemptId = json.stringOrNull("attemptId"),
            reason = json.stringOrNull("reason"),
            allowGenericWeekend = json.optBoolean("allowGenericWeekend"),
            exhausted = json.optBoolean("exhausted"),
            orderedIds = json.strings("orderedIds"),
        )
    }

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key)) null else getInt(key)

    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)

    private fun JSONObject.strings(key: String): List<String> = optJSONArray(key)?.let { values ->
        List(values.length(), values::getString)
    }.orEmpty()

    private fun JSONObject.objects(key: String): List<JSONObject> = optJSONArray(key)?.let { values ->
        List(values.length(), values::getJSONObject)
    }.orEmpty()
}
