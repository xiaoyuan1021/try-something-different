package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.PriceKind
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.fitsBudget
import com.trysomethingdifferent.app.data.hasCurrentOffer
import com.trysomethingdifferent.app.data.priceKind
import java.time.LocalDate

private val whitespace = Regex("\\s+")

internal data class MenuListing(
    val item: RecommendationItem,
    val currentOffer: Boolean,
) {
    val searchableText = "${item.title}\n${item.brand.orEmpty()}"
    val publicPriceFen = if (currentOffer && item.priceKind == PriceKind.PUBLIC_QUOTE) item.menuPriceFen else null
}

internal class ChainMenuIndex(
    items: List<RecommendationItem>,
    category: FoodCategory?,
    dietExclusions: Set<String>,
    budgetFen: Int?,
    today: LocalDate,
    includeMemberOffers: Boolean,
    packagesOnly: Boolean,
) {
    private val eligible = items.mapNotNull { item ->
        if (item.brand == null || item.foodCategory == null ||
            (category != null && item.foodCategory != category) || item.dietTags.any(dietExclusions::contains) ||
            (!includeMemberOffers && item.deal?.requiresMembership == true) || !item.fitsBudget(budgetFen)
        ) return@mapNotNull null
        if (packagesOnly && item.deal == null) return@mapNotNull null
        val currentOffer = item.hasCurrentOffer(today)
        if (!currentOffer && (!packagesOnly || budgetFen != null)) return@mapNotNull null
        MenuListing(item, currentOffer)
    }

    val hasPackages = eligible.any { it.item.deal != null }

    private val byBrand by lazy(LazyThreadSafetyMode.NONE) {
        eligible.sortedWith(compareBy({ !it.currentOffer }, { it.item.deal == null },
            { it.item.brand }, { it.publicPriceFen == null }, { it.item.title }))
    }

    private val byPrice by lazy(LazyThreadSafetyMode.NONE) {
        eligible.sortedWith(compareBy({ !it.currentOffer }, { it.publicPriceFen == null },
            { it.publicPriceFen }, { it.item.title }))
    }

    fun search(
        query: String,
        brand: String?,
        verifiedOnly: Boolean,
        dealsOnly: Boolean,
        cheapestFirst: Boolean,
    ): List<MenuListing> {
        val terms = query.trim().split(whitespace).filter(String::isNotEmpty)
        val ordered = if (cheapestFirst) byPrice else byBrand
        return ordered.filter { listing ->
            val item = listing.item
            (brand == null || item.brand == brand) && (!dealsOnly || item.deal != null) &&
                (!verifiedOnly || listing.publicPriceFen != null) &&
                terms.all { listing.searchableText.contains(it, ignoreCase = true) }
        }
    }
}
