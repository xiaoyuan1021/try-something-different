package com.trysomethingdifferent.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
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
    fun productCropsRequireTheSameIdBrandAndScene() {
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
        assertNull(MenuSheetCatalog(listOf(wrongScene)).match(item))
        assertEquals(listOf(otherBrand, expected, cutOnly), catalog.pages(MenuSheetScene.DRINK))
        assertEquals(listOf(wrongScene), catalog.pages(MenuSheetScene.MEAL))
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
