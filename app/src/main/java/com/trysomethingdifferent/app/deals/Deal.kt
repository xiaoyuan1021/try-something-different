package com.trysomethingdifferent.app.deals

import java.net.URI
import java.time.LocalDate

internal enum class DealRhythm(val label: String) {
    WEEKLY("每周"), MONTHLY("每月"), DATE_RANGE("指定日期"), UNSCHEDULED("未设日期"),
}

internal enum class DealEvidence(val label: String) {
    OFFICIAL("官方有说明"), REFERENCE("待核实"), PERSONAL("自己的记录"),
}

internal data class DealSchedule(
    val rhythm: DealRhythm = DealRhythm.UNSCHEDULED,
    val weekDays: Set<Int> = emptySet(),
    val monthDay: Int? = null,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val monthDays: Set<Int> = emptySet(),
) {
    fun includes(date: LocalDate): Boolean = when (rhythm) {
        DealRhythm.WEEKLY -> date.dayOfWeek.value in weekDays
        DealRhythm.MONTHLY -> date.dayOfMonth == monthDay || date.dayOfMonth in monthDays
        DealRhythm.DATE_RANGE -> start != null && end != null && date in start..end
        DealRhythm.UNSCHEDULED -> false
    }

    fun expired(date: LocalDate): Boolean = rhythm == DealRhythm.DATE_RANGE && end != null && date > end

    fun label(): String = when (rhythm) {
        DealRhythm.WEEKLY -> weekDays.sorted().joinToString("、", transform = ::weekDayLabel)
        DealRhythm.MONTHLY -> "每月 ${(monthDays + listOfNotNull(monthDay)).sorted().joinToString("、")} 日"
        DealRhythm.DATE_RANGE -> if (start == end) start.toString() else "$start 至 $end"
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
    val digital: Boolean = false,
    val probe: BenefitProbe? = null,
    val latestVersion: String? = null,
) {
    fun matches(query: String): Boolean = (listOf(brand, title, details, benefit, eligibility) + steps)
        .any { it.contains(query, ignoreCase = true) }
}

private val weekDayLabels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

internal fun weekDayLabel(day: Int): String = weekDayLabels[day - 1]

internal fun dateOrNull(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

internal fun dealHttpsUrl(value: String): String? {
    val url = value.trim()
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null || uri.userInfo != null) return null
    return "https" + url.drop(5)
}
