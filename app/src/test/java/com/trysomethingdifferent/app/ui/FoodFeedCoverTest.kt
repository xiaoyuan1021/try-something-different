package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.DiningDeal
import com.trysomethingdifferent.app.data.DiningPlatform
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodFeedCoverTest {
    @Test
    fun matchesNoodlesRiceAndChickenByPreparation() {
        assertEquals(FoodPicture.BEEF_NOODLES, foodPictureFor(menu("清汤牛肉面（二细）", brand = "兰州拉面")))
        assertEquals(FoodPicture.KNIFE_NOODLE_SOUP, foodPictureFor(menu("红烧牛肉刀削面", brand = "兰州拉面")))
        assertEquals(FoodPicture.FRIED_NOODLES, foodPictureFor(menu("牛肉炒刀削面", brand = "兰州拉面")))
        assertEquals(FoodPicture.FRIED_RICE, foodPictureFor(menu("日式照烧鸡腿肉蛋炒饭", brand = "达美乐")))
        assertEquals(FoodPicture.CHICKEN_LEG_RICE, foodPictureFor(menu("低脂鸡腿饭（门店样本）", brand = "沙县小吃")))
        assertEquals(FoodPicture.WONTON, foodPictureFor(menu("沙县扁肉", brand = "沙县小吃")))
        assertEquals(FoodPicture.BURGER, foodPictureFor(menu("安格斯牛肉芝士堡", brand = "魏家凉皮")))
    }

    @Test
    fun choosesPearlsCitrusAndPlainTeaByCategory() {
        assertEquals(FoodPicture.PEARL_MILK_TEA, foodPictureFor(menu("黑糖珍珠奶茶", FoodCategory.MILK_TEA)))
        assertEquals(FoodPicture.MILK_TEA, foodPictureFor(menu("锡兰奶茶", FoodCategory.MILK_TEA)))
        assertEquals(FoodPicture.LEMON_TEA, foodPictureFor(menu("手打柠檬茶", FoodCategory.FRUIT_TEA)))
        assertEquals(FoodPicture.PASSION_FRUIT_TEA, foodPictureFor(menu("百香果茶", FoodCategory.FRUIT_TEA)))
        assertEquals(FoodPicture.FRUIT_TEA, foodPictureFor(menu("鲜橙茶", FoodCategory.FRUIT_TEA)))
        assertEquals(FoodPicture.TEA, foodPictureFor(menu("金乌龙", FoodCategory.PURE_TEA)))
    }

    @Test
    fun matchesMangoPomeloDrinksWithoutUsingTheDrinkPhotoForSolidDessert() {
        assertEquals(FoodPicture.MANGO_POMELO_SAGO, foodPictureFor(menu("杨枝甘露轻盈版", FoodCategory.FRUIT_TEA)))
        assertEquals(FoodPicture.MANGO_POMELO_SAGO, foodPictureFor(menu("泰奶楊枝甘露", FoodCategory.FRUIT_TEA)))
        assertEquals(FoodPicture.FRUIT_TEA, foodPictureFor(menu("鲜芒果茶", FoodCategory.FRUIT_TEA)))
        assertNull(foodPictureFor(menu("草莓固体杨枝甘露", FoodCategory.FRUIT_TEA)))
    }

    @Test
    fun distinguishesPlainMatchaLatteFromMatchaMilkTeaWithPearls() {
        assertEquals(FoodPicture.MATCHA_MILK, foodPictureFor(menu("抹茶白兰小丸子", FoodCategory.MILK_TEA)))
        assertEquals(FoodPicture.MATCHA_BOBA, foodPictureFor(menu("抹茶黑糖珍珠", FoodCategory.MILK_TEA)))
        assertEquals(
            FoodPicture.MATCHA_BOBA,
            foodPictureFor(menu("咸法酪抹茶脏脏茶「手炒黑糖珍珠」", FoodCategory.MILK_TEA)),
        )
        assertEquals(FoodPicture.TEA, foodPictureFor(menu("纯抹茶", FoodCategory.PURE_TEA)))
    }

    @Test
    fun leavesUnmatchedDishesAndWeekendItemsWithoutAFoodPhoto() {
        assertNull(foodPictureFor(menu("农家蒸蛋", brand = "老乡鸡")))
        assertNull(foodPictureFor(menu("西湖", FoodCategory.MILK_TEA).copy(scene = Scene.WEEKEND)))
    }

    @Test
    fun exactOfflinePhotosMatchStableProductIdsInsteadOfRepeatedTitles() {
        val lemon = menu("冰鲜柠檬水", FoodCategory.FRUIT_TEA, "蜜雪冰城")
        val pearls = menu("珍珠奶茶", FoodCategory.MILK_TEA, "蜜雪冰城")
        assertEquals(FoodPicture.MIXUE_LEMONADE, foodPictureFor(lemon.copy(id = "chain_mixue_lemonade")))
        assertEquals(FoodPicture.MIXUE_PEARL_MILK_TEA, foodPictureFor(pearls.copy(id = "chain_mixue_boba_milk_tea")))
        assertEquals(FoodPicture.LEMON_TEA, foodPictureFor(lemon.copy(id = "another_brand_lemonade")))
        assertEquals(FoodPicture.PEARL_MILK_TEA, foodPictureFor(pearls.copy(id = "another_brand_pearl_milk_tea")))
    }

    @Test
    fun featuredDealsGetAPhotoOfTheIdentifiableMainItem() {
        val voucher = DiningDeal(DiningPlatform.MEITUAN, "门店", "套餐内容", "查看门店规则")
        assertEquals(
            FoodPicture.PIZZA,
            foodPictureFor(menu("比萨面饭五件套双人餐", brand = "达美乐").copy(deal = voucher)),
        )
        assertEquals(
            FoodPicture.BURGER,
            foodPictureFor(menu("早餐汉堡两件套", brand = "麦当劳").copy(deal = voucher)),
        )
        assertEquals(
            FoodPicture.PEARL_MILK_TEA,
            foodPictureFor(menu("珍珠奶茶（中杯）", FoodCategory.MILK_TEA).copy(deal = voucher)),
        )
        assertNull(foodPictureFor(menu("经典必选工作餐", brand = "老乡鸡").copy(deal = voucher)))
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
