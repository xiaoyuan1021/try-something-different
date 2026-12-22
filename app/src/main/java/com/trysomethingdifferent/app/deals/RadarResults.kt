package com.trysomethingdifferent.app.deals

/** Each picker shows what would match after changing that filter, keeping the other one. */
internal class RadarResults(searched: List<Deal>, category: String?, mode: ObtainMode?) {
    private val inCategory = if (category == null) searched else searched.filter { it.category == category }
    private val withMode = if (mode == null) searched else searched.filter { it.obtain == mode }

    val categoryCounts = withMode.groupingBy(Deal::category).eachCount()
    val modeCounts = inCategory.groupingBy(Deal::obtain).eachCount()
    val matches = when {
        mode == null -> inCategory
        category == null -> withMode
        else -> inCategory.filter { it.obtain == mode }
    }
}
