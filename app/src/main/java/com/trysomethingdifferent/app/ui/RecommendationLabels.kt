package com.trysomethingdifferent.app.ui

import com.trysomethingdifferent.app.data.PlaceType
import com.trysomethingdifferent.app.data.PriceKind
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import com.trysomethingdifferent.app.data.priceKind
import com.trysomethingdifferent.app.data.spendingLimitFen
import com.trysomethingdifferent.app.data.yuanText

internal val RecommendationItem.recommendationTitle: String
    get() = placeName?.takeIf { scene == Scene.WEEKEND } ?: title

internal fun SessionContext.filterSummary(selectedCity: String?, needsCity: Boolean): String = buildList {
    if (scene == Scene.WEEKEND) {
        add(selectedCity ?: if (needsCity) "选择城市" else "通用活动")
        if (selectedCity != null) district?.let { add(it) }
        outingPurpose?.let { add(it.label) }
        placeType?.let { add(it.label()) }
    } else if (scene == Scene.FOOD) {
        foodBrand?.let { add(it) }
    }
    spendingLimitFen?.let { add("¥${it.yuanText()} 以内") }
    minutes?.let { add("${formatMinutes(it)}内") }
}.joinToString(" · ")

internal fun RecommendationItem.foodPriceCaption(): String = when (priceKind) {
    PriceKind.ARCHIVED -> "往期商品"
    PriceKind.HISTORICAL -> "历史 ${priceLabel()}"
    PriceKind.PUBLIC_QUOTE -> if (deal != null) "整份报价 ${priceLabel()}" else "参考 ${priceLabel()}"
    PriceKind.ESTIMATE -> "估算 ${priceLabel()}"
    PriceKind.UNKNOWN -> "价格待核对"
}

internal fun RecommendationItem.priceLabel(): String = when {
    menuPriceFen != null -> "¥${menuPriceFen.yuanText()}"
    minPrice == 0 && maxPrice == 0 -> "免费"
    minPrice != null && maxPrice != null && minPrice == maxPrice -> "约 ¥$minPrice"
    minPrice != null && maxPrice != null -> "¥$minPrice–$maxPrice"
    maxPrice != null -> "预计 ¥$maxPrice 以内"
    minPrice != null -> "¥$minPrice 起"
    else -> "费用待确认"
}

internal fun Scene.label(): String = when (this) {
    Scene.FOOD -> "今天吃什么"
    Scene.WEEKEND -> "周末去哪"
    Scene.GAME -> "玩一局"
}

internal fun PlaceType.label(): String = when (this) {
    PlaceType.INDOOR -> "室内"
    PlaceType.OUTDOOR -> "室外"
}
