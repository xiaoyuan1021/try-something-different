package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.DiningDeal
import com.trysomethingdifferent.app.data.DiningPlatform
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.OutingPurpose
import com.trysomethingdifferent.app.data.Period
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import org.junit.Assert.assertEquals
import org.junit.Test

class RecommendationLabelsTest {
    private val tea = RecommendationItem("tea", Scene.FOOD, "桂花乌龙", "", "", "", "", Novelty.SAFE, menuPriceFen = 1099)

    @Test fun wholePackageQuotesStayDistinctFromMenuAndHistoricalPrices() {
        val packageOffer = DiningDeal(DiningPlatform.MEITUAN, "参与门店", "两杯", "到店核销")
        assertEquals("参考 ¥10.99", tea.foodPriceCaption())
        assertEquals("整份报价 ¥10.99", tea.copy(deal = packageOffer).foodPriceCaption())
        assertEquals("历史 ¥10.99", tea.copy(priceHistorical = true).foodPriceCaption())
        assertEquals("价格待核对", tea.copy(menuPriceFen = null).foodPriceCaption())
    }

    @Test fun anActivityUsesThePlaceNameButAFamiliarShopStillShowsWhatToOrder() {
        val shop = tea.copy(placeName = "街角茶铺", familiarPlaceId = "shop")
        assertEquals(tea.title, shop.recommendationTitle)
        val outing = tea.copy(scene = Scene.WEEKEND, title = "沿着湖边走一圈")
        assertEquals(outing.title, outing.recommendationTitle)
        assertEquals("西湖", outing.copy(placeName = "西湖").recommendationTitle)
    }

    @Test fun diningSummaryPreservesFenAndOmitsLegacyLocation() {
        val session = SessionContext("session", Scene.FOOD, Period.AFTERNOON,
            minutes = 15, budgetFen = 1501, city = "杭州", district = "西湖区", foodBrand = "街角茶铺")
        assertEquals("街角茶铺 · ¥15.01 以内 · 15 分钟内", session.filterSummary("杭州", false))
    }

    @Test fun genericOutingsDoNotDisplayAPreviouslySelectedDistrict() {
        val session = SessionContext("session", Scene.WEEKEND, Period.AFTERNOON,
            city = "杭州", district = "西湖区", outingPurpose = OutingPurpose.WALK, budget = 0)
        assertEquals("杭州 · 西湖区 · 散步 · ¥0 以内", session.filterSummary("杭州", false))
        assertEquals("通用活动 · 散步 · ¥0 以内", session.filterSummary(null, false))
    }
}
