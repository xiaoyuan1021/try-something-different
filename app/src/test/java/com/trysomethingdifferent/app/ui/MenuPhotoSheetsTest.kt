package com.trysomethingdifferent.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.trysomethingdifferent.app.data.DiningDeal
import com.trysomethingdifferent.app.data.DiningPlatform
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenuPhotoSheetsTest {
    @Test
    fun cropUsesNormalizedCoordinatesAtEachDecodeResolution() {
        val rect = rect(0.125, 0.25, 0.5, 0.5)
        assertEquals(IntRect(100, 300, 500, 900), rect.pixels(800, 1200))
        assertEquals(IntRect(50, 150, 250, 450), rect.pixels(400, 600))
        assertEquals(IntRect(75, 75, 100, 100), rect(0.75, 0.75, 0.25, 0.25).pixels(100, 100))
    }

    @Test
    fun invalidCropBoundsAreRejected() {
        assertNull(MenuSheetRect.of(listOf(0.4, 0.5, 0.2)))
        assertNull(MenuSheetRect.of(listOf(Double.NaN, 0.0, 0.1, 0.1)))
        assertNull(MenuSheetRect.of(listOf(-0.1, 0.1, 0.3, 0.2)))
        assertNull(MenuSheetRect.of(listOf(0.1, 0.1, 0.0, 0.2)))
        assertNull(MenuSheetRect.of(listOf(0.7, 0.9, 0.4, 0.2)))
    }

    @Test
    fun productCropsRequireTheSameIdTitleBrandAndScene() {
        val product = MenuSheetProduct("menu_match", "珍珠奶茶", rect(0.0, 0.1, 0.2, 0.25))
        val expected = sheet("photo_one", "茶铺甲", MenuSheetScene.DRINK, listOf(product))
        val otherBrand = expected.copy(id = "photo_two", brand = "茶铺乙")
        val wrongScene = expected.copy(id = "photo_three", scene = MenuSheetScene.MEAL)
        val cutOnly = expected.copy(id = "photo_four", products = emptyList(), kind = MenuSheetKind.PRICE_LIST)
        val catalog = MenuSheetCatalog(listOf(otherBrand, wrongScene, expected, cutOnly))
        val item = RecommendationItem(
            id = "menu_match", scene = Scene.FOOD, title = "珍珠奶茶", change = "", firstStep = "",
            primaryTag = "", theme = "", novelty = Novelty.SAFE, brand = "茶铺甲", foodCategory = FoodCategory.MILK_TEA,
        )
        assertEquals(MenuSheetMatch(expected, product), catalog.match(item))
        assertNull(catalog.match(item.copy(brand = "茶铺丙")))
        assertNull(catalog.match(item.copy(id = "other_id")))
        assertNull(catalog.match(item.copy(scene = Scene.WEEKEND)))
        assertNull(catalog.match(item.copy(title = "双杯珍珠奶茶")))
        assertNull(MenuSheetCatalog(listOf(wrongScene)).match(item))
        assertEquals(listOf(otherBrand, expected, cutOnly), catalog.pages(MenuSheetScene.DRINK))
        assertEquals(listOf(wrongScene), catalog.pages(MenuSheetScene.MEAL))
    }

    @Test
    fun menuSheetsDoNotAttachToDealsOrLegacyUncategorizedItems() {
        val crop = rect(0.1, 0.1, 0.5, 0.7)
        val product = MenuSheetProduct("noodles", "飘香拌面", crop, coverRect = crop)
        val sheet = sheet("shaxian", "沙县小吃", MenuSheetScene.MEAL, listOf(product))
        val item = RecommendationItem(id = product.itemId, title = product.label, brand = sheet.brand,
            scene = Scene.FOOD, foodCategory = FoodCategory.MEAL, change = "", firstStep = "", primaryTag = "",
            theme = "", novelty = Novelty.SAFE)
        val deal = DiningDeal(DiningPlatform.MEITUAN, "参与门店", "拌面一份", "到店核销")
        val catalog = MenuSheetCatalog(listOf(sheet))

        assertEquals(MenuSheetMatch(sheet, product), catalog.coverFor(item))
        assertEquals(emptyList<MenuSheetMatch>(), catalog.sourcesFor(item.copy(deal = deal)))
        assertNull(catalog.coverFor(item.copy(deal = deal)))
        assertEquals(emptyList<MenuSheetMatch>(), catalog.sourcesFor(item.copy(foodCategory = null)))
        assertNull(catalog.coverFor(item.copy(foodCategory = null)))
        assertEquals(listOf(sheet), catalog.pages(MenuSheetScene.MEAL))
    }

    @Test
    fun feedCoverUsesOnlyOneReviewedCropForTheExactMenuTitle() {
        val crop = rect(0.1, 0.1, 0.5, 0.7)
        val product = MenuSheetProduct("molly-grape", "针王葡萄", crop, coverRect = crop)
        val sheet = sheet("molly", "茉莉奶白", MenuSheetScene.DRINK, listOf(product))
        val catalog = MenuSheetCatalog(listOf(sheet))
        val item = RecommendationItem(id = product.itemId, title = product.label, brand = sheet.brand,
            scene = Scene.FOOD, foodCategory = FoodCategory.FRUIT_TEA, change = "", firstStep = "", primaryTag = "",
            theme = "", novelty = Novelty.SAFE)
        assertEquals(MenuSheetMatch(sheet, product), catalog.coverFor(item))
        assertNull(catalog.coverFor(item.copy(title = "针王葡萄（双杯）")))
        assertNull(catalog.coverFor(item.copy(brand = "另一品牌")))
        assertNull(catalog.coverFor(item.copy(id = "molly-peach")))
        assertNull(catalog.coverFor(item.copy(foodCategory = FoodCategory.MEAL)))
        assertNull(MenuSheetCatalog(listOf(sheet.copy(products = listOf(product.copy(coverRect = null))))).coverFor(item))
        assertNull(MenuSheetCatalog(listOf(sheet, sheet.copy(id = "duplicate"))).coverFor(item))
    }

    @Test
    fun detailPrefersTheCoverSheetWhenAnOlderSheetLinksTheSameProduct() {
        val crop = rect(0.1, 0.1, 0.3, 0.4)
        val product = MenuSheetProduct("tea", "茉莉薄巧", crop)
        val other = sheet("guide", "茉莉奶白", MenuSheetScene.DRINK, listOf(product))
        val cover = other.copy(id = "photo", products = listOf(product.copy(coverRect = crop)))
        val item = RecommendationItem(id = product.itemId, title = product.label, brand = cover.brand,
            scene = Scene.FOOD, foodCategory = FoodCategory.MILK_TEA, change = "", firstStep = "",
            primaryTag = "", theme = "", novelty = Novelty.SAFE)
        assertEquals(cover, MenuSheetCatalog(listOf(other, cover)).match(item)?.sheet)
        val store = other.copy(id = "store", kind = MenuSheetKind.PRICE_LIST)
        assertEquals(store, MenuSheetCatalog(listOf(other, store)).match(item)?.sheet)
    }

    @Test
    fun storeRowsAreSecondaryToProductPhotosAndNeverUsedAsCovers() {
        val bounds = rect(0.2, 0.4, 0.3, 0.03)
        val product = MenuSheetProduct("drink", "武汉茉莉", bounds)
        val photo = sheet("cup", "爷爷不泡茶", MenuSheetScene.DRINK, listOf(product))
        val row = product.copy(menuRow = true)
        val board = photo.copy(id = "board", kind = MenuSheetKind.PRICE_LIST, products = listOf(row))
        val wrong = board.copy(id = "other-title", products = listOf(row.copy(label = "武汉茉莉双杯")))
        val item = RecommendationItem(id = product.itemId, title = product.label, brand = photo.brand,
            scene = Scene.FOOD, foodCategory = FoodCategory.MILK_TEA, change = "", firstStep = "",
            primaryTag = "", theme = "", novelty = Novelty.SAFE)
        val catalog = MenuSheetCatalog(listOf(wrong, board, photo))
        assertEquals(listOf(photo, board), catalog.sourcesFor(item).map { it.sheet })
        assertEquals("已标出武汉茉莉的价目行", row.locationCaption)
        assertNull(MenuSheetCatalog(listOf(board.copy(products = listOf(row.copy(coverRect = bounds))))).coverFor(item))
    }

    @Test
    fun focusedPriceRowFitsAcrossTheScreen() {
        val size = IntSize(400, 400)
        val (zoom, _) = menuSheetFocus(rect(0.72, 0.9, 0.25, 0.025), size, size, menuRow = true)
        assertEquals(352f, 400 * 0.25f * zoom, 0.01f)
    }

    @Test
    fun focusingNearTheEdgeKeepsTheProductInViewWithoutShowingOutsideTheImage() {
        val size = IntSize(400, 400)
        val (zoom, pan) = menuSheetFocus(rect(0.8, 0.0, 0.2, 0.2), size, size)
        assertEquals(3.25f, zoom, 0.001f)
        assertEquals(Offset(-450f, 450f), pan)
        assertEquals(1f to Offset.Zero, menuSheetFocus(rect(0.0, 0.0, 1.0, 1.0), size, size))
    }

    @Test
    fun panIsBoundedByTheZoomedImageExterior() {
        val fit = IntSize(200, 300)
        val viewport = IntSize(320, 320)
        assertEquals(Offset.Zero, menuSheetPan(Offset(200f, -200f), 1f, fit, viewport))
        assertEquals(Offset(40f, -140f), menuSheetPan(Offset(200f, -200f), 2f, fit, viewport))
        assertEquals(Offset(12f, 25f), menuSheetPan(Offset(12f, 25f), 2f, fit, viewport))
    }

    private fun rect(vararg coordinates: Double) = requireNotNull(MenuSheetRect.of(coordinates.toList()))

    private fun sheet(id: String, brand: String, scene: MenuSheetScene, products: List<MenuSheetProduct>) =
        MenuPhotoSheet(id, brand, "测试菜单", MenuSheetKind.GUIDE, "用户供图", scene, 960, 1440, products)
}
