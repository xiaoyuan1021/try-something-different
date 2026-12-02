package com.trysomethingdifferent.shared

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

data class SheetRect(val x: Double, val y: Double, val w: Double, val h: Double)

data class FoodSheet(
    val id: String,
    val brand: String,
    val title: String,
    val kind: String,
    val credit: String,
    val scene: String,
    val width: Int,
    val height: Int,
) {
    val asset: String get() = "menu-sheets/$id.jpg"
}

data class FoodSheetMatch(
    val sheet: FoodSheet,
    val itemId: String,
    val label: String,
    val rect: SheetRect,
    val coverRect: SheetRect?,
    val menuRow: Boolean,
) {
    val caption: String get() = if (menuRow) "已标出${label}的价目行" else "图中已标出$label"
}

internal data class IndexedSheet(val sheet: FoodSheet, val matches: List<FoodSheetMatch>)

private val sheetId = Regex("[a-zA-Z0-9_-]{1,80}")
private val sheetKinds = setOf("图鉴", "门店价目表", "口味与热量参考")

internal fun readFoodSheets(raw: String): List<IndexedSheet> {
    val rows = Json.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
    return rows.filterIsInstance<JsonObject>().mapNotNull { row ->
        val sheet = FoodSheet(
            row.text("id")?.takeIf(sheetId::matches) ?: return@mapNotNull null,
            row.text("brand") ?: return@mapNotNull null,
            row.text("title") ?: return@mapNotNull null,
            row.text("kind")?.takeIf { it in sheetKinds } ?: return@mapNotNull null,
            row.text("credit") ?: return@mapNotNull null,
            row.text("scene")?.takeIf { it == "meal" || it == "drink" } ?: return@mapNotNull null,
            row.number("width")?.takeIf { it in 1..12000 } ?: return@mapNotNull null,
            row.number("height")?.takeIf { it in 1..12000 } ?: return@mapNotNull null,
        )
        val products = (row["products"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .mapNotNull { it.match(sheet) }.distinctBy { it.itemId }
        IndexedSheet(sheet, products)
    }.distinctBy { it.sheet.id }
}

private fun JsonObject.match(sheet: FoodSheet): FoodSheetMatch? {
    val id = text("itemId") ?: return null
    val label = text("label") ?: return null
    val rect = rectangle("rect") ?: return null
    val menuRow = when {
        "target" !in this -> false
        text("target") == "menuRow" && sheet.kind == "门店价目表" && !flag("cover") && "coverRect" !in this -> true
        else -> return null
    }
    val coverRect = when {
        !flag("cover") -> null
        "coverRect" in this -> rectangle("coverRect")
        else -> rect
    }
    if ("coverServing" in this && (coverRect == null || text("coverServing") == null)) return null
    return FoodSheetMatch(sheet, id, label, rect, coverRect, menuRow)
}

private fun JsonObject.rectangle(key: String): SheetRect? {
    val values = this[key] as? JsonArray ?: return null
    if (values.size != 4) return null
    val (x, y, w, h) = values.map { (it as? JsonPrimitive)?.doubleOrNull?.takeIf(Double::isFinite) ?: return null }
    if (x < 0 || x >= 1 || y < 0 || y >= 1 || w <= 0 || h <= 0 ||
        x + w > 1.000001 || y + h > 1.000001) return null
    return SheetRect(x, y, w, h)
}
