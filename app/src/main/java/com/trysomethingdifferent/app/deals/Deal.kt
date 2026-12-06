package com.trysomethingdifferent.app.deals

import java.net.URI
import java.time.Duration
import java.time.Instant

internal enum class ObtainMode(val key: String, val label: String) {
    FREE("free", "直接领取"),
    CONDITIONAL("conditional", "有条件领取"),
    LOTTERY("lottery", "抽奖"),
    TRIAL("trial", "限时试用"),
    PROMO("promo", "推广活动"),
    PAID("paid", "需付费"),
    UNKNOWN("unknown", "领取方式待确认"),
}

internal data class Deal(
    val sourceId: String,
    val externalId: String,
    val title: String,
    val url: String,
    val summary: String,
    val category: String,
    val obtain: ObtainMode,
    val publishedAt: Instant,
    val expiresAt: Instant?,
    val codes: List<String>,
) {
    // The upstream collector identifies a resource by (source_id, external_id).
    val id: String get() = "freebie-radar:$sourceId:$externalId"

    fun expiredAt(now: Instant): Boolean = expiresAt?.let { it <= now } == true
}

internal data class RadarCategory(val key: String, val label: String, val description: String = "")
internal data class CategoryGroup(val label: String, val categories: List<String>)

internal data class RadarDirectory(
    val sources: Map<String, String> = emptyMap(),
    val categories: Map<String, RadarCategory> = emptyMap(),
    val groups: List<CategoryGroup> = emptyList(),
) {
    fun source(deal: Deal): String = sources[deal.sourceId] ?: deal.sourceId
    fun category(key: String): String = categories[key]?.label ?: key

    fun filterGroups(counts: Map<String, Int>, query: String): List<CategoryGroup> {
        val ungrouped = (categories.keys + counts.keys) - groups.flatMap { it.categories }.toSet()
        val sections = if (ungrouped.isEmpty()) groups else groups + CategoryGroup("其他分类", ungrouped.toList())
        val terms = searchTerms(query)
        return sections.mapNotNull { group ->
            val keys = group.categories.filter { key ->
                val fields = listOf(key, category(key), categories[key]?.description.orEmpty(), group.label)
                terms.all { term -> fields.any { it.contains(term, ignoreCase = true) } }
            }.sortedByDescending { counts[it] ?: 0 }
            if (keys.isEmpty()) null else group.copy(categories = keys)
        }
    }
}

internal data class RadarSnapshot(
    val fetchedAt: Instant, val items: List<Deal>, val bundled: Boolean = false,
    val directory: RadarDirectory = RadarDirectory(),
) {
    fun needsRefresh(now: Instant): Boolean = bundled || now < fetchedAt ||
        Duration.between(fetchedAt, now) >= Duration.ofMinutes(30)
}

internal fun radarCandidates(
    items: List<Deal>,
    saved: Map<String, Deal>,
    favoritesOnly: Boolean,
    now: Instant,
): List<Deal> {
    if (!favoritesOnly) return items.filterNot { it.expiredAt(now) }
    val fresh = items.associateBy(Deal::id)
    return saved.values.map { fresh[it.id] ?: it }.sortedByDescending(Deal::publishedAt)
}

private fun searchTerms(query: String): List<String> = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)

internal fun searchRadarDeals(candidates: List<Deal>, query: String, directory: RadarDirectory): List<Deal> {
    val terms = searchTerms(query)
    if (terms.isEmpty()) return candidates
    return candidates.filter { deal ->
        val fields = listOf(deal.title, deal.summary, directory.source(deal), deal.sourceId, deal.category,
            directory.category(deal.category), deal.obtain.label) + deal.codes
        terms.all { term -> fields.any { it.contains(term, ignoreCase = true) } }
    }
}

internal fun dealHttpsUrl(value: String): String? {
    val url = value.trim()
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null || uri.userInfo != null) return null
    return "https" + url.drop(5)
}
