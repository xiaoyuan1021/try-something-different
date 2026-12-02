package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.DiningDeal
import com.trysomethingdifferent.app.data.DiningPlatform
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodFeedCoverTest {
    @Test
    fun photographRequiresTheExactProductAndAVisibleServing() {
        assertTrue(photo.matches(item))
        assertEquals("实拍 · 大杯冰饮", photo.caption)
        assertFalse(photo.matches(item.copy(id = "other")))
        assertFalse(photo.matches(item.copy(brand = "其他品牌")))
        assertFalse(photo.matches(item.copy(title = "热卡布奇诺")))
        assertFalse(photo.matches(item.copy(title = "卡布奇诺（双杯）")))
        assertFalse(photo.copy(displayServing = "").matches(item))
    }

    @Test
    fun productPhotoDoesNotBecomeADealOrOutingPhoto() {
        val deal = DiningDeal(DiningPlatform.MEITUAN, "参与门店", "双杯", "到店核销")
        assertFalse(photo.matches(item.copy(deal = deal)))
        assertFalse(photo.matches(item.copy(scene = Scene.WEEKEND)))
    }

    private val item = RecommendationItem(
        id = "cappuccino", scene = Scene.FOOD, title = "卡布奇诺", change = "", firstStep = "",
        primaryTag = "", theme = "", novelty = Novelty.SAFE, foodCategory = FoodCategory.COFFEE, brand = "星巴克",
    )

    private val photo = VerifiedFoodPhoto(
        itemId = item.id, brand = "星巴克", title = item.title, serving = "大杯冰饮（Grande）",
        asset = "cappuccino.jpg", photoTitle = "Ice Cappuccino", author = "摄影者",
        license = "CC BY-SA 4.0", licenseUrl = "", sourceUrl = "", changes = "", displayServing = "大杯冰饮",
    )
}
