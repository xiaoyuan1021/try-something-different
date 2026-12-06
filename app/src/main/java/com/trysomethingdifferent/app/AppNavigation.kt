package com.trysomethingdifferent.app

import com.trysomethingdifferent.app.data.ActiveCard

enum class AppScreen {
    HOME, BROWSE, DETAIL, GAMES, RELAX, MERGE, STAR_LETTERS, GARDEN_QUEENS, DEALS, HISTORY, SETTINGS;

    companion object {
        internal fun fromSavedName(name: String?): AppScreen? =
            if (name == "GAME") GAMES else entries.find { it.name == name }
    }
}

internal fun restoredDestination(
    saved: AppScreen?,
    card: ActiveCard?,
    hasHistoryDetail: Boolean,
    hasEmptyBrowseSession: Boolean,
): AppScreen = when (saved) {
    null -> when {
        card == null -> AppScreen.HOME
        card.attemptId != null && !card.exhausted -> AppScreen.DETAIL
        else -> AppScreen.BROWSE
    }
    AppScreen.BROWSE -> if (card != null || hasEmptyBrowseSession) AppScreen.BROWSE else AppScreen.HOME
    AppScreen.DETAIL -> when {
        hasHistoryDetail -> AppScreen.DETAIL
        card == null -> AppScreen.HOME
        card.exhausted -> AppScreen.BROWSE
        else -> AppScreen.DETAIL
    }
    else -> saved
}
