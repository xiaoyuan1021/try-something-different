package com.trysomethingdifferent.shared

import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class OutingCatalogTest {
    private val assets = System.getProperty("menu.assets.dir")?.let(::File)
        ?: listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }

    @Test
    fun bundledCityGalleriesMatchContentGuideCreditsAndImageFiles() {
        val content = assets.resolve("content.json").readText()
        val guides = assets.resolve("outing-guides.json").readText()
        val catalog = parseOutingCatalog(content, guides)
        val guideRows = Json.parseToJsonElement(guides).jsonObject
        val places = Json.parseToJsonElement(content).jsonObject.getValue("items").jsonArray
            .map { it.jsonObject }.filter { it.field("scene") == "WEEKEND" && "city" in it }
        assertEquals(48, places.size)
        assertEquals(places.map { it.field("id") }, catalog.places.map { it.id })
        assertEquals(listOf("上海", "苏州", "杭州", "南京"), catalog.cities)
        for (city in catalog.cities) {
            val expected = places.filter { it.field("city") == city }.map { it.field("id") }
            assertEquals(expected, catalog.places(city).map { it.id })
        }
        assertTrue(catalog.places("无锡").isEmpty())

        for ((row, place) in places.zip(catalog.places)) {
            assertEquals(row.field("placeName"), place.title)
            assertEquals(row.field("district"), place.district)
            val guide = guideRows.getValue(place.id).jsonObject
            val extraPhotos = (guide["photos"] as? JsonArray).orEmpty().map { it.jsonObject }
            val credits = listOfNotNull(guide["photo"]?.jsonObject) + extraPhotos
            val paths = credits.map { "outing-photos/" + it.field("asset") }
            assertEquals(paths, place.photos.map { it.asset }, place.id)
            for ((credit, image) in credits.zip(place.photos)) {
                assertEquals(credit.field("caption"), image.caption)
                assertEquals(credit.field("author"), image.author)
                assertEquals(credit.field("originalTitle"), image.originalTitle)
                assertEquals(credit.field("license"), image.license)
                assertEquals(credit.field("licenseUrl"), image.licenseUrl)
                assertEquals(credit.field("source"), image.sourceUrl)
                assertNotNull(ImageIO.read(assets.resolve(image.asset)), image.asset)
            }
        }
        val photoAssets = catalog.places.flatMap { place -> place.photos.map { it.asset } }
        assertEquals(82, photoAssets.size)
        val files = assets.resolve("outing-photos").listFiles().orEmpty().map { it.relativeTo(assets).invariantSeparatorsPath }
        assertEquals(files.sorted(), photoAssets.sorted())
    }

    private fun JsonObject.field(key: String) = getValue(key).jsonPrimitive.content
}
