package com.trysomethingdifferent.shared

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

data class OutingImage(
    val asset: String,
    val caption: String,
    val author: String,
    val license: String,
    val licenseUrl: String,
    val sourceUrl: String,
    val originalTitle: String,
)

data class OutingPlace(
    val id: String,
    val title: String,
    val city: String,
    val district: String,
    val photos: List<OutingImage>,
)

class OutingCatalog internal constructor(val places: List<OutingPlace>) {
    private val byCity = places.groupBy { it.city }
    val cities = byCity.keys.toList()

    fun places(city: String): List<OutingPlace> = byCity[city].orEmpty()
}

fun parseOutingCatalog(contentJson: String, guidesJson: String): OutingCatalog {
    val items = Json.parseToJsonElement(contentJson).jsonObject["items"] as? JsonArray
        ?: error("内容目录缺少推荐项目")
    val guides = Json.parseToJsonElement(guidesJson).jsonObject
    val places = items.filterIsInstance<JsonObject>().mapNotNull { item ->
        if (item.text("scene") != "WEEKEND") return@mapNotNull null
        // Android's verified location requires all six fields. Generic weekend ideas have no city.
        val title = item.text("placeName") ?: return@mapNotNull null
        val city = item.text("city") ?: return@mapNotNull null
        val district = item.text("district") ?: return@mapNotNull null
        if (item.text("mapKeyword") == null || item.text("sourceUrl") == null || item.text("verifiedOn") == null) {
            return@mapNotNull null
        }
        val id = requireNotNull(item.text("id")) { "地点缺少 ID" }
        val guide = guides[id] as? JsonObject
        OutingPlace(id, title, city, district, guide?.outingImages().orEmpty())
    }
    require(places.distinctBy { it.id }.size == places.size) { "地点 ID 重复" }
    return OutingCatalog(places)
}

private fun JsonObject.outingImages(): List<OutingImage> {
    val cover = this["photo"] as? JsonObject
    val additional = (this["photos"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
    return (listOfNotNull(cover) + additional).mapNotNull { it.outingImage() }.distinctBy { it.asset }
}

private val outingPhotoName = Regex("[a-z_]+\\.jpg")
private val outingCreditUrl = Regex("""https://[A-Za-z0-9.-]+(?::[0-9]+)?(?:[/?#][^\s]*)?""")

private fun JsonObject.outingImage(): OutingImage? {
    val name = text("asset")?.takeIf(outingPhotoName::matches) ?: return null
    return OutingImage(
        asset = "outing-photos/$name",
        caption = text("caption") ?: return null,
        author = text("author") ?: return null,
        license = text("license") ?: return null,
        licenseUrl = text("licenseUrl")?.takeIf(outingCreditUrl::matches) ?: return null,
        sourceUrl = text("source")?.takeIf(outingCreditUrl::matches) ?: return null,
        originalTitle = text("originalTitle") ?: return null,
    )
}
