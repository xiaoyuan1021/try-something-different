package com.trysomethingdifferent.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FoodSearchTest {
    private val lemon = FoodItem(
        id = "lemon", title = "柠檬鲜茶", brand = "CoCo", category = FoodCategory.FRUIT_TEA,
        change = "", firstStep = "", priceLabel = "参考 ¥12", archived = false,
        photo = null, sheets = emptyList(),
    )
    private val coffee = lemon.copy(id = "coffee", title = "柠檬冷萃", category = FoodCategory.COFFEE)
    private val otherBrand = lemon.copy(id = "other", brand = "另一品牌")
    private val archived = lemon.copy(id = "past", title = "柠檬冰沙", priceLabel = "往期商品", archived = true)
    private val items = listOf(coffee, otherBrand, archived, lemon)

    @Test
    fun matchesAllTermsAcrossBrandAndTitleIgnoringCaseAndWordOrder() {
        val expected = listOf(coffee, archived, lemon)
        assertEquals(expected, searchFoodItems(items, "  柠檬　cOcO  ", null))
        assertEquals(expected, searchFoodItems(items, "COCO 柠檬", null))
    }

    @Test
    fun categoryNarrowsMatchesAndKeepsArchivedItemsInCatalogOrder() {
        assertEquals(listOf(archived, lemon), searchFoodItems(items, "coco 柠檬", FoodCategory.FRUIT_TEA))
        assertEquals(listOf(coffee), searchFoodItems(items, "", FoodCategory.COFFEE))
    }

    @Test
    fun clearingQueryAndCategoryRestoresOriginalCatalogAfterEmptyResults() {
        assertTrue(searchFoodItems(items, "冷萃", FoodCategory.FRUIT_TEA).isEmpty())
        assertTrue(searchFoodItems(items, "柠檬 芒果", null).isEmpty())
        assertEquals(items, searchFoodItems(items, " 　", null))
    }
}
