package com.trysomethingdifferent.app.data

/** Preserve the order a user swiped through when restoring a session with an updated catalog. */
internal fun restoreFeedOrder(ranked: List<RankedRecommendation>, savedIds: List<String>): List<RankedRecommendation> {
    if (savedIds.isEmpty()) return ranked
    val remaining = ranked.associateByTo(LinkedHashMap()) { it.item.id }
    return buildList(ranked.size) {
        for (id in savedIds) remaining.remove(id)?.let(::add)
        addAll(remaining.values)
    }
}

internal fun ActiveCard.focusOn(entry: RankedRecommendation, history: List<Attempt>): ActiveCard = copy(
    item = entry.item,
    reason = entry.reason,
    seenIds = seenIds + entry.item.id,
    attemptId = history.firstOrNull { it.context.id == context.id && it.item.id == entry.item.id }?.id,
    exhausted = false,
)
