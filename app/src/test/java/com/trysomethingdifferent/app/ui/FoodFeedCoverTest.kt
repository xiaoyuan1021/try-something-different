package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FoodFeedCoverTest {
    @Test
    fun keepsTheAtlasSlotsInTheOrderOfTheOriginalFourByThreeImage() {
        assertEquals(
            listOf(
                "SLICED_NOODLE_SOUP", "FRIED_SLICED_NOODLES", "CHICKEN_LEG_RICE", "FRIED_RICE",
                "FRIED_NOODLES", "BURGER", "PIZZA", "HOT_POT",
                "MILK_TEA", "FRUIT_TEA", "TEA", "DUMPLINGS",
            ),
            DishPicture.entries.map { it.name },
        )
    }

    @Test
    fun usesTheOriginalIllustrationsForKnownMealPreparations() {
        val selections = mapOf(
            "红烧牛肉刀削面" to DishPicture.SLICED_NOODLE_SOUP,
            "牛肉炒刀削面" to DishPicture.FRIED_SLICED_NOODLES,
            "鸡腿肉蛋炒饭" to DishPicture.FRIED_RICE,
            "鸡腿饭" to DishPicture.CHICKEN_LEG_RICE,
            "香辣牛肉炒面" to DishPicture.FRIED_NOODLES,
            "板烧鸡腿堡" to DishPicture.BURGER,
            "四重芝士大满贯比萨（9寸）" to DishPicture.PIZZA,
            "玉米水饺" to DishPicture.DUMPLINGS,
        )
        for ((title, expected) in selections) assertEquals(title, expected, pictureFor(menu(title)))
        assertEquals(DishPicture.HOT_POT, pictureFor(menu("番茄锅底", brand = "海底捞")))
    }

    @Test
    fun usesDrinkCategoryIllustrationsRegardlessOfBrandOrProductId() {
        assertEquals(DishPicture.FRUIT_TEA, pictureFor(menu("一颗鲜橙", FoodCategory.FRUIT_TEA, "古茗")))
        assertEquals(
            DishPicture.FRUIT_TEA,
            pictureFor(menu("冰鲜柠檬水", FoodCategory.FRUIT_TEA, "蜜雪冰城").copy(id = "chain_mixue_lemonade")),
        )
        assertEquals(
            DishPicture.MILK_TEA,
            pictureFor(menu("珍珠奶茶", FoodCategory.MILK_TEA, "蜜雪冰城").copy(id = "chain_mixue_boba_milk_tea")),
        )
        assertEquals(DishPicture.TEA, pictureFor(menu("金乌龙", FoodCategory.PURE_TEA)))
    }

    @Test
    fun leavesOtherDishesAndWeekendItemsToTheirExistingFallbacks() {
        val roastDuck = menu("鸭腿饭", brand = "沙县小吃").copy(id = "chain_shaxian_duck_leg_rice")
        val filetOFish = menu("麦香鱼", brand = "麦当劳").copy(id = "chain_mcd_filet_o_fish")
        assertFalse(hasFoodFeedCover(roastDuck))
        assertFalse(hasFoodFeedCover(filetOFish))
        assertNull(pictureFor(menu("奶茶体验", FoodCategory.MILK_TEA).copy(scene = Scene.WEEKEND)))
    }

    @Test
    fun coffeeUsesTheNeutralDrinkFallbackEvenWhenTheTitleNamesTeaOrFood() {
        assertFalse(hasFoodFeedCover(menu("茉莉拿铁", FoodCategory.COFFEE)))
        assertNull(pictureFor(menu("芝士抹茶咖啡", FoodCategory.COFFEE)))
        assertNull(pictureFor(menu("汉堡双人咖啡套餐", FoodCategory.COFFEE)))
    }

    private fun menu(
        title: String,
        category: FoodCategory = FoodCategory.MEAL,
        brand: String? = null,
    ) = RecommendationItem(
        id = "test",
        scene = Scene.FOOD,
        title = title,
        change = "",
        firstStep = "",
        primaryTag = "",
        theme = "",
        novelty = Novelty.SAFE,
        foodCategory = category,
        brand = brand,
    )
}
