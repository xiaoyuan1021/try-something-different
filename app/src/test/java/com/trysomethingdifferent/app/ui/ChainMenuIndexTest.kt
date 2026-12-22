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
    private val offer = DiningDeal(DiningPlatform.MEITUAN, "上海参与门店", "饮品一杯", "核销", cities = setOf("上海"))
    private val standard = item("tea", "珍珠奶茶", 799)
    private val shanghaiOffer = item("shanghai", "经典奶茶", 900).copy(deal = offer, verifiedOn = "2026-12-01")
    private val hangzhouOffer = shanghaiOffer.copy(
        id = "hangzhou", menuPriceFen = 850, deal = offer.copy(scope = "杭州参与门店", cities = setOf("杭州")),
    )
    private val expired = item("expired", "过期奶茶", 100).copy(deal = offer, verifiedOn = "2026-11-01")
    private val unknownStore = item("unknown", "芒果奶茶", 500).copy(
        deal = offer.copy(scope = "名单待核对", cities = emptySet()), verifiedOn = "2026-12-01",
    )

    @Test fun matchingTermsAcrossBrandAndProductPreserveBothSortOrders() {
        val otherBrand = item("other", "经典奶茶", 300).copy(brand = "另一家")
        val unpriced = item("unpriced", "现泡奶茶", null)
        val index = index(listOf(standard, shanghaiOffer, otherBrand, unpriced, expired))

        assertEquals(listOf("shanghai", "tea", "unpriced"), index.ids("COco  奶茶"))
        assertEquals(listOf("tea", "shanghai", "unpriced"), index.ids("COco 奶茶", cheapest = true))
        assertEquals(listOf("shanghai", "tea"), index.ids("奶茶", brand = "CoCo", verified = true))
        assertEquals(listOf("shanghai"), index.ids("奶茶", deals = true))
        assertEquals(listOf("other", "tea", "shanghai", "unpriced"), index.ids(" 奶茶 ", cheapest = true))
    }

    @Test fun menuAndPackagesShowDifferentRegionsAndUnlistedStoresWithTheirOriginalScopes() {
        val items = listOf(standard, expired, shanghaiOffer, hangzhouOffer, unknownStore)
        val packages = index(items, packagesOnly = true).search("", null, false, false, true)
        assertEquals(listOf("unknown", "hangzhou", "shanghai", "expired"), packages.map { it.item.id })
        assertEquals(listOf("名单待核对", "杭州参与门店", "上海参与门店", "上海参与门店"),
            packages.map { it.item.deal?.scope })
        assertEquals(listOf(true, true, true, false), packages.map { it.currentOffer })
        val menu = index(items)
        assertEquals(listOf("unknown", "hangzhou", "shanghai"), menu.ids("", deals = true, cheapest = true))
    }

    @Test fun budgetDietAndMembershipRemainAppliedBeforeSearch() {
        val member = unknownStore.copy(id = "member", deal = offer.copy(requiresMembership = true))
        val dairy = standard.copy(id = "dairy", menuPriceFen = 499, dietTags = setOf("含蛋奶"))
        val historical = standard.copy(id = "history", menuPriceFen = 399, priceHistorical = true)
        val items = listOf(standard, shanghaiOffer, member, dairy, historical)
        val filtered = ChainMenuIndex(items, FoodCategory.MILK_TEA, setOf("含蛋奶"), 799, today, false, false)
        assertEquals(listOf("tea"), filtered.ids(""))
        val members = ChainMenuIndex(items, FoodCategory.MILK_TEA, setOf("含蛋奶"), 799, today, true, false)
        assertEquals(listOf("member", "tea"), members.ids(""))
    }

    @Test fun publicPriceSearchAndSortUseOnlyCurrentExactPrices() {
        val historical = item("history", "A", 99).copy(priceHistorical = true)
        val archived = item("archived", "B", 199).copy(menuArchived = true)
        val estimated = item("range", "C", null).copy(minPrice = 3, maxPrice = 5)
        val unpriced = item("unknown", "D", null)
        val menu = index(listOf(standard, historical, archived, estimated, unpriced, shanghaiOffer))

        assertEquals(listOf("tea", "shanghai"), menu.ids("", verified = true, cheapest = true))
        assertEquals(listOf("tea", "shanghai", "history", "archived", "range", "unknown"),
            menu.ids("", cheapest = true))
    }

    @Test fun budgetsUseTheUpperEstimateAndOnlyCurrentPackageQuotes() {
        val estimate = item("estimate", "A", null).copy(minPrice = 1, maxPrice = 8)
        val startingPrice = item("from", "B", null).copy(minPrice = 1)
        val items = listOf(standard, estimate, startingPrice, expired, shanghaiOffer)
        fun budget(limit: Int, packagesOnly: Boolean = false) =
            ChainMenuIndex(items, FoodCategory.MILK_TEA, emptySet(), limit, today, false, packagesOnly)

        assertEquals(listOf("tea"), budget(799).ids("", cheapest = true))
        assertEquals(listOf("tea", "estimate"), budget(800).ids("", cheapest = true))
        assertEquals(listOf("shanghai"), budget(900, packagesOnly = true).ids(""))
        assertEquals(listOf("shanghai", "expired"), index(items, packagesOnly = true).ids(""))
    }

    @Test fun homeMenuSearchCombinesCategoriesButHonoursFoodExclusionsAndOfferDates() {
        val noodles = item("noodles", "珍珠面", 1600).copy(foodCategory = FoodCategory.MEAL)
        val milk = standard.copy(id = "milk", dietTags = setOf("含蛋奶"))
        val index = ChainMenuIndex(listOf(standard, noodles, milk, expired), null, setOf("含蛋奶"),
            null, today, false, false)
        assertEquals(listOf("tea", "noodles"), index.ids("珍珠", cheapest = true))
        assertEquals(listOf("tea"), index.ids("奶茶"))
    }

    @Test fun coffeeSearchCanUseItemAndBrandWithoutShowingMilkTea() {
        val luckin = item("luckin", "标准美式", null).copy(brand = "瑞幸咖啡", foodCategory = FoodCategory.COFFEE)
        val luckyCup = luckin.copy(id = "luckycup", title = "摇摇冰椰美式", brand = "幸运咖")
        val starbucks = luckin.copy(id = "starbucks", title = "美式咖啡", brand = "星巴克")
        val grandpa = item("grandpa", "塞外玫瑰烤奶", 1700).copy(brand = "爷爷不泡茶")
        val items = listOf(luckin, luckyCup, starbucks, grandpa)
        val coffee = ChainMenuIndex(items, FoodCategory.COFFEE, emptySet(), null, today, false, false)

        assertEquals(listOf("luckin"), coffee.ids("瑞幸 美式"))
        assertEquals(listOf("luckycup"), coffee.ids("美式", brand = "幸运咖"))
        assertEquals(listOf("starbucks"), coffee.ids("星巴克 美式", brand = "星巴克"))
        assertEquals(emptyList<String>(), coffee.ids("美式", brand = "星巴克", verified = true))
        assertEquals(emptyList<String>(), coffee.ids("爷爷不泡茶"))
        assertEquals(listOf("grandpa"), index(items).ids("玫瑰", brand = "爷爷不泡茶"))
        assertEquals(emptyList<String>(), index(items).ids("美式"))
    }

    private fun index(items: List<RecommendationItem>, packagesOnly: Boolean = false) =
        ChainMenuIndex(items, FoodCategory.MILK_TEA, emptySet(), null, today, false, packagesOnly)

    private fun ChainMenuIndex.ids(
        query: String, brand: String? = null, verified: Boolean = false, deals: Boolean = false,
        cheapest: Boolean = false,
    ) = search(query, brand, verified, deals, cheapest).map { it.item.id }

    private fun item(id: String, title: String, price: Int?) = RecommendationItem(
        id = id, scene = Scene.FOOD, title = title, change = "试试", firstStep = "查看门店", primaryTag = "奶茶",
        theme = "茶饮", novelty = Novelty.SAFE, brand = "CoCo", foodCategory = FoodCategory.MILK_TEA,
        menuPriceFen = price,
    )
}
