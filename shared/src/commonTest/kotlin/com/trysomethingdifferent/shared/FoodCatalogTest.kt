package com.trysomethingdifferent.shared

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FoodCatalogTest {
    private val drink = """{"id":"tea","title":"冰鲜柠檬水","brand":"蜜雪冰城","change":"喝杯果茶","firstStep":"到店点单","category":"FRUIT_TEA","menuPriceFen":650}"""
    private val photo = """{"itemId":"tea","title":"冰鲜柠檬水","brand":"蜜雪冰城","asset":"verified-food-photos/lemon.jpg","displayServing":"单杯","serving":"门店单杯","photoTitle":"柠檬水","author":"摄影者","changes":"缩放","license":"CC BY","licenseUrl":"https://example.org/license","sourceUrl":"https://example.org/photo"}"""
    private val product = """{"itemId":"tea","label":"冰鲜柠檬水","rect":[0.1,0.2,0.3,0.4],"cover":true}"""
    private val page = """{"id":"mixue-1","title":"门店饮品","brand":"蜜雪冰城","scene":"drink","kind":"图鉴","width":600,"height":900,"credit":"门店提供","products":[$product]}"""

    private fun catalog(items: String = drink, photos: String = photo, pages: String = page) =
        parseFoodCatalog("""{"version":1,"items":[$items]}""", """{"photos":[$photos]}""", "[$pages]")

    @Test
    fun foodPhotoAndMenuSheetMatchByIdentityAndRetainCredits() {
        val result = catalog()
        val item = assertNotNull(result.find("tea"))
        assertEquals("参考 ¥6.5", item.priceLabel)
        assertEquals("摄影者", item.photo?.author)
        val match = item.sheets.single()
        assertEquals("menu-sheets/mixue-1.jpg", match.sheet.asset)
        assertEquals("门店提供", match.sheet.credit)
        assertEquals(SheetRect(0.1, 0.2, 0.3, 0.4), match.coverRect)
        assertEquals(result.sheets.single(), match.sheet)
    }

    @Test
    fun mismatchedOrAmbiguousPhotosNeverIllustrateAnItem() {
        val variants = listOf(photo.replace("蜜雪冰城", "另一品牌"), photo.replace("冰鲜柠檬水", "其他规格"),
            photo.replace("\"tea\"", "\"other-id\""), "$photo,$photo", photo.replace("lemon.jpg", "../other.jpg"))
        variants.forEach { assertNull(catalog(photos = it).find("tea")?.photo) }
    }

    @Test
    fun invalidOrMismatchedSheetMarkersDoNotPreventWholePageBrowsing() {
        val variants = listOf(page.replace("蜜雪冰城", "同名商品的另一品牌"), page.replace("冰鲜柠檬水", "其他规格"),
            page.replace("\"drink\"", "\"meal\""), page.replace("0.3,0.4", "1.0,0.4"),
            page.replace("\"tea\"", "\"other-id\""))
        for (variant in variants) {
            val result = catalog(pages = variant)
            assertTrue(result.find("tea")!!.sheets.isEmpty())
            assertEquals(1, result.sheets.size)
        }
    }

    @Test
    fun priceListRowLinksToItsPageButDoesNotBecomeTheCover() {
        val priceList = page.replace("mixue-1", "mixue-price").replace("图鉴", "门店价目表")
            .replace("\"cover\":true", "\"target\":\"menuRow\"")
        val matches = catalog(pages = "$priceList,$page").find("tea")!!.sheets
        assertEquals(listOf("mixue-1", "mixue-price"), matches.map { it.sheet.id })
        assertNull(matches.last().coverRect)
        assertTrue(matches.last().menuRow)
    }

    @Test
    fun deckContainsEveryCurrentItemOfSelectedCategoryOnce() {
        fun variant(id: String, fields: String) = drink.replace("\"tea\"", "\"$id\"").replace("\"menuPriceFen\":650", fields)
        val archived = variant("old", "\"menuArchived\":true")
        val historical = variant("past", "\"priceHistorical\":true,\"menuPriceFen\":610")
        val meal = variant("meal", "\"minPrice\":10,\"maxPrice\":20").replace("FRUIT_TEA", "MEAL")
        val unknown = variant("unknown", "\"minutes\":10")
        val result = catalog("$drink,$archived,$historical,$meal,$unknown")
        assertEquals("往期商品", result.find("old")!!.priceLabel)
        assertEquals("历史 ¥6.1", result.find("past")!!.priceLabel)
        assertEquals("估算 ¥10–20", result.find("meal")!!.priceLabel)
        assertEquals("价格待核对", result.find("unknown")!!.priceLabel)
        val ids = result.deck(FoodCategory.FRUIT_TEA, Random(1)).map { it.id }
        assertEquals(listOf("past", "tea", "unknown"), ids.sorted())
        assertFailsWith<IllegalArgumentException> { catalog("$drink,$drink") }
    }

    @Test
    fun savedChoicesRoundTripAndReselectionMovesToFront() {
        val records = recordChoice(listOf("one", "two"), "two")
        assertEquals(listOf("two", "one"), decodeChoiceHistory(encodeChoiceHistory(records)))
        assertEquals(listOf("one"), decodeChoiceHistory("""["one",null,12,"","one"]"""))
        assertEquals(emptyList(), decodeChoiceHistory("{broken"))
        assertEquals(emptyList(), decodeChoiceHistory(null))
    }
}
