package com.trysomethingdifferent.shared

import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

enum class FoodCategory(val label: String) {
    MEAL("正餐"), FRUIT_TEA("果茶"), MILK_TEA("奶茶"), PURE_TEA("纯茶"), COFFEE("咖啡")
}

data class FoodPhoto(
    val asset: String,
    val displayServing: String,
    val serving: String,
    val photoTitle: String,
    val author: String,
    val changes: String,
    val license: String,
    val licenseUrl: String,
    val sourceUrl: String,
)

data class FoodItem(
    val id: String,
    val title: String,
    val brand: String,
    val category: FoodCategory,
    val change: String,
    val firstStep: String,
    val priceLabel: String,
    val archived: Boolean,
    val photo: FoodPhoto?,
    val sheets: List<FoodSheetMatch>,
)

class FoodCatalog internal constructor(val items: List<FoodItem>, val sheets: List<FoodSheet>) {
    private val byId = items.associateBy { it.id }

    fun find(id: String): FoodItem? = byId[id]
    fun items(category: FoodCategory): List<FoodItem> = items.filter { it.category == category }
    fun deck(category: FoodCategory, random: Random = Random.Default): List<FoodItem> =
        items(category).filterNot { it.archived }.shuffled(random)
}

/** Join the separate indexes only when both names and the stable product ID agree. */
fun parseFoodCatalog(menuJson: String, photosJson: String, sheetsJson: String): FoodCatalog {
    val menu = Json.parseToJsonElement(menuJson).jsonObject
    require((menu.number("version") ?: 0) > 0) { "无效的菜单版本" }
    val photos = readPhotos(photosJson)
    val pages = readFoodSheets(sheetsJson)
    val sources = pages.flatMap { it.matches }.groupBy { it.itemId }
    val items = (menu["items"] as? JsonArray ?: error("菜单缺少商品")).map { entry ->
        val row = entry.jsonObject
        val id = row.required("id")
        val title = row.required("title")
        val brand = row.required("brand")
        val category = FoodCategory.valueOf(row.required("category"))
        val scene = if (category == FoodCategory.MEAL) "meal" else "drink"
        val matches = sources[id].orEmpty().filter { it.label == title && it.sheet.brand == brand && it.sheet.scene == scene }
        val cover = matches.singleOrNull { it.coverRect != null && !it.menuRow }
        val ordered = matches.sortedWith(compareBy({ it != cover }, { it.menuRow }, { it.sheet.kind != "门店价目表" }))
        FoodItem(id, title, brand, category, row.required("change"), row.required("firstStep"),
            row.priceLabel(), row.flag("menuArchived"),
            photos[id]?.takeIf { it.title == title && it.brand == brand }?.photo, ordered)
    }
    require(items.isNotEmpty() && items.distinctBy { it.id }.size == items.size) { "菜单为空或商品 ID 重复" }
    return FoodCatalog(items, pages.map { it.sheet })
}

private data class IndexedPhoto(val title: String, val brand: String, val photo: FoodPhoto)

private val photoPath = Regex("verified-food-photos/[a-zA-Z0-9_-]+\\.jpg")

private fun readPhotos(raw: String): Map<String, IndexedPhoto> {
    val rows = Json.parseToJsonElement(raw).jsonObject["photos"] as? JsonArray ?: return emptyMap()
    return rows.filterIsInstance<JsonObject>().groupBy { it.text("itemId") }.mapNotNull { (id, candidates) ->
        if (id == null) return@mapNotNull null
        val row = candidates.singleOrNull() ?: return@mapNotNull null
        val asset = row.text("asset")?.takeIf(photoPath::matches) ?: return@mapNotNull null
        val title = row.text("title") ?: return@mapNotNull null
        val brand = row.text("brand") ?: return@mapNotNull null
        val photo = FoodPhoto(
            asset = asset,
            displayServing = row.text("displayServing") ?: return@mapNotNull null,
            serving = row.text("serving") ?: return@mapNotNull null,
            photoTitle = row.text("photoTitle") ?: return@mapNotNull null,
            author = row.text("author") ?: return@mapNotNull null,
            changes = row.text("changes") ?: return@mapNotNull null,
            license = row.text("license") ?: return@mapNotNull null,
            licenseUrl = row.text("licenseUrl") ?: return@mapNotNull null,
            sourceUrl = row.text("sourceUrl") ?: return@mapNotNull null,
        )
        id to IndexedPhoto(title, brand, photo)
    }.toMap()
}

internal fun JsonObject.text(key: String): String? =
    (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

private fun JsonObject.required(key: String) = requireNotNull(text(key)) { "菜单缺少字段 $key" }
internal fun JsonObject.number(key: String): Int? = (get(key) as? JsonPrimitive)?.intOrNull
internal fun JsonObject.flag(key: String) = (get(key) as? JsonPrimitive)?.booleanOrNull == true

private fun JsonObject.priceLabel(): String {
    if (flag("menuArchived")) return "往期商品"
    val fen = number("menuPriceFen")
    val min = number("minPrice")
    val max = number("maxPrice")
    val value = when {
        fen != null -> {
            val fraction = (fen % 100).toString().padStart(2, '0').trimEnd('0')
            "¥" + (fen / 100) + if (fraction.isEmpty()) "" else ".$fraction"
        }
        min == 0 && max == 0 -> "免费"
        min != null && min == max -> "约 ¥$min"
        min != null && max != null -> "¥$min–$max"
        max != null -> "预计 ¥$max 以内"
        min != null -> "¥$min 起"
        else -> return "价格待核对"
    }
    val kind = when {
        flag("priceHistorical") -> "历史"
        fen != null -> "参考"
        else -> "估算"
    }
    return "$kind $value"
}

/** Re-selecting an item moves it to the front of the recent choices. */
fun recordChoice(history: List<String>, id: String): List<String> =
    if (id.isBlank()) history else listOf(id) + history.filterNot { it == id }

fun encodeChoiceHistory(ids: List<String>): String = JsonArray(ids.map { JsonPrimitive(it) }).toString()

fun decodeChoiceHistory(json: String?): List<String> {
    if (json.isNullOrBlank()) return emptyList()
    val values = try {
        Json.parseToJsonElement(json) as? JsonArray
    } catch (_: IllegalArgumentException) {
        null
    }
    return values.orEmpty().filterIsInstance<JsonPrimitive>().filter { it.isString && it.content.isNotBlank() }
        .map { it.content }.distinct()
}
