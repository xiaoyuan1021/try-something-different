package com.trysomethingdifferent.shared

import java.io.File
import java.security.MessageDigest
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class BundledFoodCatalogTest {
    private val assets = System.getProperty("menu.assets.dir")?.let(::File)
        ?: listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private fun read(name: String) = assets.resolve(name).readText()

    @Test
    fun bundledCatalogPreservesAllItemsAndIllustrations() {
        val menu = read("chain-menu.json")
        val photos = read("verified-food-photos.json")
        val sheets = read("menu-sheets.json")
        val catalog = parseFoodCatalog(menu, photos, sheets)

        val menuIds = Json.parseToJsonElement(menu).jsonObject.getValue("items").jsonArray.map { it.jsonObject.field("id") }
        assertEquals(menuIds.sorted(), catalog.items.map { it.id }.sorted())

        val photoRows = Json.parseToJsonElement(photos).jsonObject.getValue("photos").jsonArray
        assertTrue(photoRows.isNotEmpty(), "The verified photo index is empty")
        for (entry in photoRows) {
            val row = entry.jsonObject
            val itemId = row.field("itemId")
            val photo = assertNotNull(catalog.find(itemId)?.photo, "No verified photo matched $itemId")
            assertEquals(row.field("asset"), photo.asset)
            verifyPhoto(photo.asset, row.field("sha256"))
        }

        val pages = Json.parseToJsonElement(sheets).jsonArray.map { it.jsonObject }
        assertTrue(pages.isNotEmpty(), "The menu sheet index is empty")
        assertEquals(pages.map { it.field("id") }.sorted(), catalog.sheets.map { it.id }.sorted())
        val byId = catalog.sheets.associateBy { it.id }
        for (row in pages) {
            val sheet = byId.getValue(row.field("id"))
            val dimensions = verifyPhoto(sheet.asset, row.field("sha256"))
            assertEquals(sheet.width to sheet.height, dimensions, "Wrong dimensions for ${sheet.asset}")
            for (product in row["products"]?.jsonArray.orEmpty()) {
                val itemId = product.jsonObject.field("itemId")
                val match = catalog.find(itemId)?.sheets?.singleOrNull { it.sheet.id == sheet.id }
                assertNotNull(match, "Dangling menu sheet entry ${sheet.id}/$itemId")
                assertEquals(product.jsonObject.field("label"), match.label)
                if (product.jsonObject["cover"]?.jsonPrimitive?.content == "true") {
                    assertNotNull(match.coverRect, "Missing cover crop on ${sheet.id}/$itemId")
                }
            }
        }
    }

    private fun JsonObject.field(key: String) = getValue(key).jsonPrimitive.content

    /** The index identifies a specific source image. A different JPEG can have identical dimensions. */
    private fun verifyPhoto(path: String, expectedHash: String): Pair<Int, Int> {
        val file = assets.resolve(path)
        assertTrue(file.isFile, "Missing bundled photo $path")
        val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals(expectedHash, hash, "Wrong image bytes for $path")
        ImageIO.createImageInputStream(file).use { input ->
            val readers = ImageIO.getImageReaders(input)
            assertTrue(readers.hasNext(), "Unreadable photo $path")
            val reader = readers.next()
            try {
                assertTrue(reader.formatName.equals("JPEG", ignoreCase = true), "Expected JPEG for $path")
                reader.input = input
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                assertTrue(width > 0 && height > 0, "Invalid dimensions for $path")
                return width to height
            } finally {
                reader.dispose()
            }
        }
    }
}
