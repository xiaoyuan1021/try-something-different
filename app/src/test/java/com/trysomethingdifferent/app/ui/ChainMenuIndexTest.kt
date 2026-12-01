package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.DiningDeal
import com.trysomethingdifferent.app.data.DiningPlatform
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ChainMenuIndexTest {
    private val today = LocalDate.of(2026, 12, 1)
    private val offer = DiningDeal(DiningPlatform.MEITUAN, "门店", "饮品一杯", "核销", cities = setOf("上海"))
    private val standard = item("tea", "珍珠奶茶", 799)
    private val ShanghaiOffer = item("shanghai", "经典奶茶", 900).copy(deal = offer, verifiedOn = "2026-12-01")
    private val expired = item("expired", "过期奶茶", 100).copy(deal = offer, verifiedOn = "2026-11-01")
    private val unknownStore = item("unknown", "芒果奶茶", 500).copy(
        deal = offer.copy(cities = emptySet()), verifiedOn = "2026-12-01",
    )

    @Test fun matchingTermsAcrossBrandAndProductPreserveBothSortOrders() {
        val otherBrand = item("other", "经典奶茶", 300).copy(brand = "另一家")
        val unpriced = item("unpriced", "现泡奶茶", null)
        val index = index(listOf(standard, ShanghaiOffer, otherBrand, unpriced, expired))

        assertEquals(listOf("shanghai", "tea", "unpriced"), index.ids("COco  奶茶"))
        assertEquals(listOf("tea", "shanghai", "unpriced"), index.ids("COco 奶茶", cheapest = true))
        assertEquals(listOf("shanghai", "tea"), index.ids("奶茶", brand = "CoCo", verified = true))
        assertEquals(listOf("shanghai"), index.ids("奶茶", deals = true))
        assertEquals(listOf("other", "tea", "shanghai", "unpriced"), index.ids(" 奶茶 ", cheapest = true))
    }

    @Test fun packagesKeepExpiredQuotesLastAndAllowUnknownStoresExplicitly() {
        val index = index(listOf(standard, expired, ShanghaiOffer, unknownStore), packagesOnly = true)
        assertEquals(listOf("unknown", "shanghai", "expired"), index.ids("", cheapest = true, unknown = true))
        assertEquals(listOf("shanghai", "expired"), index.ids("", cheapest = true, unknown = false))
        assertEquals(listOf(true, false), index.search("", null, false, false, false, true).map { it.currentOffer })
    }

    @Test fun budgetDietAndMembershipRemainAppliedBeforeSearch() {
        val member = unknownStore.copy(id = "member", deal = offer.copy(requiresMembership = true))
        val dairy = standard.copy(id = "dairy", menuPriceFen = 499, dietTags = setOf("含蛋奶"))
        val historical = standard.copy(id = "history", menuPriceFen = 399, priceHistorical = true)
        val items = listOf(standard, ShanghaiOffer, member, dairy, historical)
        val filtered = ChainMenuIndex(items, FoodCategory.MILK_TEA, setOf("含蛋奶"), 799, today, "上海", false, false)
        assertEquals(listOf("tea"), filtered.ids(""))
        val members = ChainMenuIndex(items, FoodCategory.MILK_TEA, setOf("含蛋奶"), 799, today, "上海", true, false)
        assertEquals(listOf("member", "tea"), members.ids(""))
    }

    private fun index(items: List<RecommendationItem>, packagesOnly: Boolean = false) =
        ChainMenuIndex(items, FoodCategory.MILK_TEA, emptySet(), null, today, "上海市", false, packagesOnly)

    private fun ChainMenuIndex.ids(
        query: String, brand: String? = null, verified: Boolean = false, deals: Boolean = false,
        unknown: Boolean = false, cheapest: Boolean = false,
    ) = search(query, brand, verified, deals, unknown, cheapest).map { it.item.id }

    private fun item(id: String, title: String, price: Int?) = RecommendationItem(
        id = id, scene = Scene.FOOD, title = title, change = "试试", firstStep = "查看门店", primaryTag = "奶茶",
        theme = "茶饮", novelty = Novelty.SAFE, brand = "CoCo", foodCategory = FoodCategory.MILK_TEA,
        menuPriceFen = price,
    )
}
