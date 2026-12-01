package com.trysomethingdifferent.app.deals

import java.net.URI
import java.time.LocalDate
import java.time.LocalTime

internal enum class DealRhythm(val label: String) {
    WEEKLY("每周"), MONTHLY("每月"), DATE_RANGE("指定日期"), UNSCHEDULED("未设日期"),
}

internal enum class DealEvidence(val label: String) {
    OFFICIAL("官方规则"), REFERENCE("非官方来源"), PERSONAL("个人记录"),
}

internal enum class DealKind(val label: String) {
    FREE_DRINK("免费饮品"), BUY_ONE_GET_ONE("买赠"), COUPON("优惠券"), DISCOUNT("活动特价"),
    TRIAL("限时体验"), DRAW("活动抽奖"), PAYMENT_DISCOUNT("支付立减金"), OTHER("其他"),
}

internal enum class DealCategory(val label: String) {
    BRAND_OFFICIAL("品牌官方活动"),
    AI_OFFICIAL("AI 平台官方活动"),
    BANK_DISCOUNT("银行卡立减金"),
}

internal enum class DealStatus(val label: String) {
    CLAIMABLE("可参与"), UPCOMING("待开领"), LEAD("待核实"), SOLD_OUT("已领完"), EXPIRED("已过期"), PERSONAL("个人记录"),
}

internal data class DealSchedule(
    val rhythm: DealRhythm = DealRhythm.UNSCHEDULED,
    val weekDays: Set<Int> = emptySet(),
    val monthDay: Int? = null,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val monthDays: Set<Int> = emptySet(),
    val dailyStartsAt: LocalTime? = null,
    val lastDayEndsAt: LocalTime? = null,
) {
    fun includes(date: LocalDate): Boolean = when (rhythm) {
        DealRhythm.WEEKLY -> date.dayOfWeek.value in weekDays
        DealRhythm.MONTHLY -> date.dayOfMonth == monthDay || date.dayOfMonth in monthDays
        DealRhythm.DATE_RANGE -> end != null && date <= end && (start == null || date >= start) &&
            (weekDays.isEmpty() || date.dayOfWeek.value in weekDays)
        DealRhythm.UNSCHEDULED -> false
    }

    fun expired(date: LocalDate, time: LocalTime = LocalTime.MIN): Boolean = rhythm == DealRhythm.DATE_RANGE &&
        end != null && (date > end || (date == end && lastDayEndsAt != null && time > lastDayEndsAt))

    fun label(): String = when (rhythm) {
        DealRhythm.WEEKLY -> weekDays.sorted().joinToString("、", transform = ::weekDayLabel)
        DealRhythm.MONTHLY -> "每月 ${(monthDays + listOfNotNull(monthDay)).sorted().joinToString("、")} 日"
        DealRhythm.DATE_RANGE -> buildString {
            append(when (start) {
                null -> "截至 $end"
                end -> end.toString()
                else -> "$start 至 $end"
            })
            if (weekDays.isNotEmpty()) append(" · 每${weekDays.sorted().joinToString("、", transform = ::weekDayLabel)}")
            dailyStartsAt?.let { append(" · $it 起") }
            lastDayEndsAt?.let { append(" · 末日 $it 截止") }
        }
        DealRhythm.UNSCHEDULED -> rhythm.label
    }
}

internal data class Deal(
    val id: String,
    val brand: String,
    val title: String,
    val details: String,
    val schedule: DealSchedule,
    val evidence: DealEvidence,
    val sourceUrl: String? = null,
    val channelUrl: String? = null,
    val checkedOn: LocalDate? = null,
    val benefit: String = "",
    val eligibility: String = "",
    val steps: List<String> = emptyList(),
    val kind: DealKind = DealKind.OTHER,
    val status: DealStatus? = null,
    val scope: String = "",
    val sourceLabel: String = "",
    val claimChannel: String = "",
    val category: DealCategory? = null,
    val debitCardEligible: Boolean = false,
    val trialDays: Int? = null,
    val sourceChecks: List<String> = emptyList(),
    val sourceUnconfirmed: Boolean = false,
) {
    fun matches(query: String): Boolean = (listOf(brand, title, details, benefit, eligibility, scope, claimChannel) + steps)
        .any { it.contains(query, ignoreCase = true) }

    fun statusAt(date: LocalDate, time: LocalTime): DealStatus = when {
        evidence == DealEvidence.PERSONAL -> DealStatus.PERSONAL
        status == DealStatus.EXPIRED || schedule.expired(date, time) -> DealStatus.EXPIRED
        status == DealStatus.SOLD_OUT -> DealStatus.SOLD_OUT
        status == DealStatus.LEAD || evidence != DealEvidence.OFFICIAL || sourceUrl == null ||
            sourceUnconfirmed || (schedule.end == null && checkedOn?.isBefore(date.minusDays(45)) == true) -> DealStatus.LEAD
        status == DealStatus.UPCOMING || (schedule.rhythm != DealRhythm.UNSCHEDULED && !schedule.includes(date)) -> DealStatus.UPCOMING
        schedule.dailyStartsAt?.let { time < it } == true -> DealStatus.UPCOMING
        else -> DealStatus.CLAIMABLE
    }
}

private val weekDayLabels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

internal fun weekDayLabel(day: Int): String = weekDayLabels[day - 1]

internal fun dateOrNull(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()
internal fun timeOrNull(value: String): LocalTime? = runCatching { LocalTime.parse(value) }.getOrNull()

internal fun dealHttpsUrl(value: String): String? {
    val url = value.trim()
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null || uri.userInfo != null) return null
    return "https" + url.drop(5)
}
