package com.trysomethingdifferent.app.data

enum class Scene { FOOD, WEEKEND, GAME }
enum class FoodCategory(val label: String) {
    MEAL("正餐"), FRUIT_TEA("果茶"), MILK_TEA("奶茶"), PURE_TEA("纯茶"),
}
enum class OutingPurpose(val label: String) {
    SCENIC("看景点"), PHOTO("拍照打卡"), WALK("散步"),
}
enum class Novelty { SAFE, DIFFERENT, BOLD }
enum class Period { MORNING, LUNCH, AFTERNOON, EVENING }
enum class Feedback { AGAIN, NEUTRAL, DISLIKE }
enum class SkipReason { FAR, NO_TIME, OVER_BUDGET }
enum class PlaceType { INDOOR, OUTDOOR }
enum class AttemptStatus { PENDING, COMPLETED }
enum class EventAction { IMPRESSION, OPEN, NEXT, ACCEPT, TRIED, FEEDBACK, REJECT, GAME_STARTED, GAME_COMPLETED }

data class RecommendationItem(
    val id: String,
    val scene: Scene,
    val title: String,
    val change: String,
    val firstStep: String,
    val primaryTag: String,
    val theme: String,
    val novelty: Novelty,
    val minutes: Int? = null,
    val minPrice: Int? = null,
    val maxPrice: Int? = null,
    val dietTags: Set<String> = emptySet(),
    val placeType: PlaceType? = null,
    val placeName: String? = null,
    val city: String? = null,
    val district: String? = null,
    val mapKeyword: String? = null,
    val sourceUrl: String? = null,
    val verifiedOn: String? = null,
    val distanceBand: Int? = null,
    val familiarPlaceId: String? = null,
    val brand: String? = null,
    val foodCategory: FoodCategory? = null,
    val menuLabel: String? = null,
    val outingPurposes: Set<OutingPurpose> = emptySet(),
    val menuPriceFen: Int? = null,
) {
    val hasVerifiedLocation: Boolean
        get() = listOf(placeName, city, district, mapKeyword, sourceUrl, verifiedOn)
            .none { it.isNullOrBlank() }
}

data class SessionContext(
    val id: String,
    val scene: Scene,
    val period: Period,
    val minutes: Int? = null,
    val budget: Int? = null,
    val city: String? = null,
    val district: String? = null,
    val novelty: Novelty = Novelty.DIFFERENT,
    val placeType: PlaceType? = null,
    val foodCategory: FoodCategory? = null,
    val foodBrand: String? = null,
    val outingPurpose: OutingPurpose? = null,
)

data class Attempt(
    val id: String,
    val item: RecommendationItem,
    val context: SessionContext,
    val createdAt: Long,
    val completedAt: Long? = null,
    val status: AttemptStatus = AttemptStatus.PENDING,
    val feedback: Feedback? = null,
    val feedbackAt: Long? = null,
)

data class InteractionEvent(
    val id: String,
    val context: SessionContext,
    val item: RecommendationItem,
    val action: EventAction,
    val at: Long,
    val reason: SkipReason? = null,
    val attemptId: String? = null,
)

data class Puzzle(
    val id: String,
    val title: String,
    val statements: List<String>,
    val options: List<PuzzleOption>,
    val correctOptionId: String,
    val explanation: String,
)

data class PuzzleOption(val id: String, val text: String)

fun Puzzle.asRecommendationItem() = RecommendationItem(
    id = id,
    scene = Scene.GAME,
    title = title,
    change = "换个角度读三条证词。",
    firstStep = "找出唯一与条件矛盾的选项。",
    primaryTag = "推理",
    theme = "推理",
    novelty = Novelty.DIFFERENT,
    minutes = 3,
    minPrice = 0,
    maxPrice = 0,
)

data class Settings(
    val city: String? = null,
    val district: String? = null,
    val minutes: Int? = null,
    val budget: Int? = null,
    val novelty: Novelty = Novelty.DIFFERENT,
    val placeType: PlaceType? = null,
    val dietExclusions: Set<String> = emptySet(),
    val foodLikes: Set<String> = emptySet(),
    val weekendLikes: Set<String> = emptySet(),
    val familiarPlaces: List<FamiliarPlace> = emptyList(),
    val learningResetAt: Long = 0,
    val genericWeekend: Boolean = false,
    val foodBudget: Int? = null,
    val foodBrand: String? = null,
    val foodMinutes: Int? = null,
    val drinkCategory: FoodCategory = FoodCategory.MILK_TEA,
    val drinkBrand: String? = null,
    val drinkBudget: Int? = null,
    val drinkMinutes: Int? = null,
    val outingPurpose: OutingPurpose? = null,
)

data class FamiliarPlace(val id: String, val name: String)

data class ContentCatalog(
    val version: Int = 0,
    val trialCity: String? = null,
    val items: List<RecommendationItem> = emptyList(),
    val puzzles: List<Puzzle> = emptyList(),
) {
    val outingCities: List<String> = items.asSequence()
        .filter { it.scene == Scene.WEEKEND && it.hasVerifiedLocation }
        .mapNotNull { it.city }.distinct().toList()
}

internal fun outingCityKey(value: String?): String? {
    val name = value?.trim()?.removeSuffix("市")?.takeIf(String::isNotBlank) ?: return null
    return when (name.lowercase()) {
        "shanghai" -> "上海"
        "suzhou" -> "苏州"
        "hangzhou" -> "杭州"
        "nanjing" -> "南京"
        else -> name
    }
}

data class ActiveCard(
    val context: SessionContext,
    val item: RecommendationItem,
    val seenIds: Set<String> = emptySet(),
    val attemptId: String? = null,
    val reason: String? = null,
    val allowGenericWeekend: Boolean = false,
    val exhausted: Boolean = false,
    val orderedIds: List<String> = emptyList(),
)

data class GameProgress(
    val runId: String,
    val puzzleId: String,
    val context: SessionContext,
    val startedAt: Long,
    val selectedOptionId: String? = null,
    val completedAt: Long? = null,
)
