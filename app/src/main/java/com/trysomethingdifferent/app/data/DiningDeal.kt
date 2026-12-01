package com.trysomethingdifferent.app.data

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class DiningPlatform(val label: String) { DOUYIN("抖音"), MEITUAN("美团"), KOUBEI("口碑") }

data class DiningDeal(
    val platform: DiningPlatform,
    val scope: String,
    val contents: String,
    val restrictions: String,
    val validFrom: LocalDate? = null,
    val validUntil: LocalDate? = null,
    val cities: Set<String> = emptySet(),
    val requiresMembership: Boolean = false,
    val periods: Set<Period> = emptySet(),
    val redeemBefore: java.time.LocalTime? = null,
)

internal fun chinaDate(now: Long): LocalDate =
    Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Shanghai")).toLocalDate()

internal fun RecommendationItem.hasCurrentOffer(today: LocalDate): Boolean {
    val offer = deal ?: return true
    val checked = verifiedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
    return !today.isBefore(checked) && !today.isBefore(offer.validFrom ?: checked) &&
        !today.isAfter(checked.plusDays(7)) && (offer.validUntil == null || !today.isAfter(offer.validUntil))
}

internal fun RecommendationItem.redeemableAt(now: Long): Boolean {
    val cutoff = deal?.redeemBefore ?: return true
    return Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Shanghai")).toLocalTime().isBefore(cutoff)
}

internal fun SessionContext.withoutLegacyDiningLocation(): SessionContext =
    if (scene == Scene.FOOD && (city != null || district != null)) copy(city = null, district = null) else this

internal fun Int.yuanText(): String = BigDecimal.valueOf(toLong(), 2).stripTrailingZeros().toPlainString()

internal fun yuanToFen(text: String): Int? {
    if (!Regex("""\d{1,6}(\.\d{0,2})?""").matches(text)) return null
    return BigDecimal(text).movePointRight(2).intValueExact()
}

internal val SessionContext.spendingLimitFen: Int?
    get() = budgetFen ?: budget?.times(100)

internal fun RecommendationItem.fitsBudget(limitFen: Int?): Boolean {
    if (limitFen == null) return true
    if (priceHistorical || menuArchived) return false
    val upperBound = menuPriceFen?.toLong() ?: maxPrice?.toLong()?.times(100) ?: return false
    return upperBound <= limitFen
}
