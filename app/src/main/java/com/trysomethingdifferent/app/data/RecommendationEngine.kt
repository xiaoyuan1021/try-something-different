package com.trysomethingdifferent.app.data

import kotlin.math.abs
import kotlin.random.Random

data class RankedRecommendation(
    val item: RecommendationItem,
    val score: Double,
    val reason: String,
)

object RecommendationEngine {
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    fun rank(
        items: List<RecommendationItem>,
        context: SessionContext,
        settings: Settings,
        attempts: List<Attempt>,
        events: List<InteractionEvent>,
        now: Long,
        seenIds: Set<String> = emptySet(),
        allowGenericWeekend: Boolean = false,
    ): List<RankedRecommendation> {
        val candidates = eligible(items, context, settings, now, seenIds, allowGenericWeekend)
        if (candidates.isEmpty()) return emptyList()

        val feedbackSince = maxOf(settings.learningResetAt, now - 30 * DAY_MS)
        val eventsSince = maxOf(settings.learningResetAt, now - 7 * DAY_MS)
        val sceneAttempts = attempts.filter { it.context.scene == context.scene }
        val learnedByTag = sceneAttempts
            .filter { attempt ->
                val feltAt = attempt.feedbackAt ?: attempt.completedAt
                attempt.status == AttemptStatus.COMPLETED && feltAt != null && feltAt in feedbackSince..now
            }
            .groupBy { it.item.primaryTag }
            .mapValues { (_, experiences) ->
                experiences.sumOf { attempt ->
                    when (attempt.feedback) {
                        Feedback.AGAIN -> 0.35
                        Feedback.DISLIKE -> -0.35
                        Feedback.NEUTRAL, null -> 0.0
                    }
                }.coerceIn(-1.0, 1.0)
            }
        val sceneEvents = events.filter { it.context.scene == context.scene && it.at >= settings.learningResetAt && it.at <= now }
        val recentlyShown = sceneEvents
            .filter { it.action == EventAction.IMPRESSION && it.at >= eventsSince }
            .groupingBy { it.item.id }.eachCount()
        val rejections = sceneEvents.filter {
            it.action == EventAction.REJECT && it.reason != null && it.context.period == context.period && it.at >= eventsSince
        }.groupBy { it.reason }
        val themeSelections = sceneAttempts
            .filter { it.createdAt >= settings.learningResetAt && it.createdAt <= now }
            .groupingBy { it.item.theme }.eachCount()
        val explicitLikes = when (context.scene) {
            Scene.FOOD -> settings.foodLikes
            Scene.WEEKEND -> settings.weekendLikes
            Scene.GAME -> emptySet()
        }

        val ranked = candidates.map { item ->
            val learned = learnedByTag[item.primaryTag] ?: 0.0
            val explicit = listOf(item.primaryTag, item.theme).firstOrNull(explicitLikes::contains)
            val preference = ((learned + if (explicit != null) 0.65 else 0.0).coerceIn(-1.0, 1.0) + 1.0) / 2.0
            val situation = (situationMatch(item, context) - rejectionPenalty(item, rejections)).coerceIn(0.0, 1.0)
            val novelty = 1.0 - abs(item.novelty.ordinal - context.novelty.ordinal) / 2.0
            val repetition = ((recentlyShown[item.id] ?: 0) / 2.0).coerceAtMost(1.0)
            val variation = if (item.brand == null) 0.0 else {
                Random(context.id.hashCode() xor item.id.hashCode()).nextDouble() * 0.45
            }
            RankedRecommendation(
                item = item,
                score = 4 * preference + 3 * situation + 2 * novelty - 3 * repetition + variation,
                reason = reasonFor(item, context, explicit, learned),
            )
        }.sortedByDescending { it.score }

        val (offers, other) = ranked.partition { it.item.deal != null }
        return promoteExploration(offers, themeSelections) + promoteExploration(other, themeSelections)
    }

    // Give each eligible category one chance, irrespective of the size of its menu.
    internal fun pickSession(
        options: List<SessionContext>,
        items: List<RecommendationItem>,
        settings: Settings,
        now: Long,
        genericWeekend: Boolean,
        random: Random = Random.Default,
    ): SessionContext? = options.shuffled(random).firstOrNull { session ->
        val generic = session.scene == Scene.WEEKEND && (genericWeekend ||
            (session.city != null && items.none { it.hasVerifiedLocation && sameCity(it.city, session.city) }))
        if (session.scene == Scene.WEEKEND && session.city == null && !generic) false
        else eligible(items, if (generic) session.copy(district = null) else session, settings, now,
            allowGenericWeekend = generic).isNotEmpty()
    }

    internal fun eligible(
        items: List<RecommendationItem>,
        context: SessionContext,
        settings: Settings,
        now: Long,
        seenIds: Set<String> = emptySet(),
        allowGenericWeekend: Boolean = false,
    ): List<RecommendationItem> {
        val sceneItems = items.filter { it.scene == context.scene }
        val cityHasLocations = sceneItems.any { it.hasVerifiedLocation && sameCity(it.city, context.city) }
        val today = chinaDate(now)
        return (sceneItems + familiarCards(context, settings))
            .filter { item ->
                item.id !in seenIds &&
                    !item.menuArchived && item.hasCurrentOffer(today) && item.redeemableAt(now) &&
                    matchesConstraints(item, context, settings) &&
                    matchesLocation(item, context, cityHasLocations, allowGenericWeekend)
            }
    }

    private fun matchesConstraints(item: RecommendationItem, context: SessionContext, settings: Settings): Boolean {
        if (context.minutes != null && (item.minutes == null || item.minutes > context.minutes)) return false
        if (!item.fitsBudget(context.spendingLimitFen)) return false
        if (item.scene == Scene.FOOD) {
            item.deal?.let { offer ->
                if (offer.requiresMembership && !settings.includeMemberOffers) return false
                if (offer.periods.isNotEmpty() && context.period !in offer.periods) return false
            }
            if (item.dietTags.any(settings.dietExclusions::contains)) return false
            if (context.foodCategory != null && item.foodCategory != context.foodCategory) return false
            if (context.foodBrand != null && item.brand != context.foodBrand) return false
        }
        if (item.scene == Scene.WEEKEND) {
            if (context.placeType != null && item.placeType != context.placeType) return false
            if (context.outingPurpose != null && context.outingPurpose !in item.outingPurposes) return false
        }
        return true
    }

    private fun matchesLocation(
        item: RecommendationItem,
        context: SessionContext,
        cityHasLocations: Boolean,
        genericOnly: Boolean,
    ): Boolean {
        if (item.scene != Scene.WEEKEND) return true
        val generic = item.city.isNullOrBlank() && item.placeName.isNullOrBlank()
        if (generic) return context.district.isNullOrBlank() && (genericOnly || !cityHasLocations)
        return !genericOnly && item.hasVerifiedLocation && sameCity(item.city, context.city) &&
            (context.district.isNullOrBlank() || sameDistrict(item.district, context.district))
    }

    private fun sameCity(first: String?, second: String?): Boolean =
        outingCityKey(first)?.let { it == outingCityKey(second) } == true

    private fun sameDistrict(first: String?, second: String?): Boolean =
        first != null && second != null && first.trim().removeSuffix("区") == second.trim().removeSuffix("区")

    private fun situationMatch(item: RecommendationItem, context: SessionContext): Double {
        val timeFit = when {
            item.minutes == null -> 0.5
            context.minutes != null -> 1.0 - item.minutes.toDouble() / context.minutes.coerceAtLeast(1) * 0.25
            context.period == Period.LUNCH && item.scene == Scene.FOOD -> if (item.minutes <= 25) 1.0 else 0.55
            else -> 0.7
        }
        val limit = context.spendingLimitFen
        val price = item.budgetUpperBoundFen
        val priceFit = when {
            limit == null || price == null -> 0.7
            limit == 0 -> 1.0
            else -> 1.0 - price.toDouble() / limit * 0.25
        }
        return (timeFit + priceFit) / 2.0
    }

    private fun rejectionPenalty(
        item: RecommendationItem,
        rejections: Map<SkipReason?, List<InteractionEvent>>,
    ): Double {
        val tooFar = rejections[SkipReason.FAR].orEmpty()
        val distancePenalty = when {
            tooFar.any { samePlace(it.item, item) } -> 0.6
            item.distanceBand != null && tooFar.any { it.item.distanceBand == item.distanceBand } -> 0.45
            else -> 0.0
        }
        val noTime = rejections[SkipReason.NO_TIME].orEmpty().any {
            item.minutes != null && it.item.minutes?.let(::durationBand) == durationBand(item.minutes)
        }
        val overBudget = rejections[SkipReason.OVER_BUDGET].orEmpty().any {
            item.maxPrice != null && it.item.maxPrice?.let(::priceBand) == priceBand(item.maxPrice)
        }
        return distancePenalty + (if (noTime) 0.4 else 0.0) + (if (overBudget) 0.4 else 0.0)
    }

    private fun samePlace(first: RecommendationItem, second: RecommendationItem): Boolean =
        first.id == second.id || (
            first.placeName != null && first.placeName == second.placeName &&
                first.city == second.city && first.district == second.district
            )

    private fun durationBand(minutes: Int) = when {
        minutes <= 15 -> 1
        minutes <= 30 -> 2
        minutes <= 60 -> 3
        else -> 4
    }

    private fun priceBand(price: Int) = when {
        price == 0 -> 0
        price <= 20 -> 1
        price <= 50 -> 2
        price <= 100 -> 3
        else -> 4
    }

    private fun promoteExploration(
        ranked: List<RankedRecommendation>,
        selections: Map<String, Int>,
    ): List<RankedRecommendation> {
        if (ranked.size < 2) return ranked
        val first = ranked.first()
        val pool = ranked.drop(1).toMutableList()
        val initialThemes = setOf(first.item.theme)
        val secondChoices = pool.filter { it.item.theme !in initialThemes }.ifEmpty { pool }
        val second = if (ranked.size == 2) {
            secondChoices.minBy { selections[it.item.theme] ?: 0 }
        } else {
            secondChoices.first()
        }
        pool.remove(second)
        if (pool.isEmpty()) return listOf(first, second)
        val usedThemes = initialThemes + second.item.theme
        val thirdChoices = pool.filter { it.item.theme !in usedThemes }.ifEmpty { pool }
        val third = thirdChoices.minBy { selections[it.item.theme] ?: 0 }
        pool.remove(third)
        return listOf(first, second, third) + pool
    }

    private fun reasonFor(item: RecommendationItem, context: SessionContext, explicit: String?, learned: Double): String =
        when {
            item.deal != null -> "${item.deal.platform.label}团购 · ${item.deal.scope}"
            explicit != null -> "符合你主动设置的「" + explicit + "」偏好。"
            learned > 0 -> "你最近喜欢过类似的「" + item.primaryTag + "」尝试。"
            item.familiarPlaceId != null -> "沿用你添加的常去店铺，今天换个口味。"
            context.spendingLimitFen != null -> "符合你设定的 ${context.spendingLimitFen?.yuanText()} 元预算上限。"
            context.minutes != null -> "可以安排在你留出的 " + context.minutes + " 分钟内。"
            context.district != null && item.district != null -> "位于你选择的" + item.district + "。"
            context.placeType == PlaceType.INDOOR -> "符合你选的室内活动。"
            context.placeType == PlaceType.OUTDOOR -> "符合你选的室外活动。"
            context.outingPurpose != null -> "适合你这次想做的「${context.outingPurpose.label}」。"
            context.period == Period.LUNCH && item.scene == Scene.FOOD && (item.minutes ?: Int.MAX_VALUE) <= 25 ->
                "午休时段优先推荐 25 分钟内的选择。"
            context.novelty == Novelty.SAFE -> "按你选的「稳一点」，优先从熟悉的做法开始。"
            context.novelty == Novelty.BOLD -> "按你选的「大胆一点」，优先尝试变化更大的做法。"
            else -> "按你选的「换一点」，给今天一个具体的小变化。"
        }

    private fun familiarCards(context: SessionContext, settings: Settings): List<RecommendationItem> {
        if (context.scene != Scene.FOOD || settings.dietExclusions.isNotEmpty()) return emptyList()
        return settings.familiarPlaces.map { place ->
            RecommendationItem(
                id = "familiar:" + place.id + ":sour",
                scene = Scene.FOOD,
                title = "在" + place.name + "试试酸汤口味",
                change = "去你熟悉的店，换一种平时少点的口味。",
                firstStep = "先问店员有没有酸汤或酸香口味，再从现有菜单里选一道。",
                primaryTag = "酸香",
                theme = "熟悉的店",
                novelty = Novelty.DIFFERENT,
                placeName = place.name,
                mapKeyword = place.name,
                familiarPlaceId = place.id,
                foodCategory = FoodCategory.MEAL,
            )
        }
    }
}
