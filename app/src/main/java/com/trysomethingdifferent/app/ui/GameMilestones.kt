package com.trysomethingdifferent.app.ui

internal const val GAME_MILESTONE_DURATION_MS = 3_200L
internal const val STAR_CUP_TILE = 2048
private val importantTeaTiles = listOf(32, 256, 1024)

internal data class MergeRound(
    val board: MergeBoard,
    val previous: MergeBoard? = null,
    val hasWon: Boolean = maxOf(board.tiles.max(), previous?.tiles?.max() ?: 0) >= STAR_CUP_TILE,
) {
    fun advance(next: MergeBoard): MergeRound =
        MergeRound(next, board, hasWon || next.tiles.max() >= STAR_CUP_TILE)

    fun undo(): MergeRound? = previous?.let { MergeRound(it, hasWon = hasWon) }
}

internal enum class TeaEnding { STAR_CUP, BOARD_FULL, STAR_CUP_AND_BOARD_FULL }

internal data class TeaGameMoment(val newTier: Int? = null, val ending: TeaEnding? = null)

internal fun teaGameMoment(highestSeen: Int, before: MergeRound, after: MergeRound): TeaGameMoment? {
    if (!before.board.canMove) return null
    val starCup = !before.hasWon && after.hasWon
    val boardFull = !after.board.canMove
    val ending = when {
        starCup && boardFull -> TeaEnding.STAR_CUP_AND_BOARD_FULL
        starCup -> TeaEnding.STAR_CUP
        boardFull -> TeaEnding.BOARD_FULL
        else -> null
    }
    if (ending != null) return TeaGameMoment(ending = ending)
    val nextTile = after.board.tiles.max()
    val tier = importantTeaTiles.lastOrNull { it > highestSeen && it <= nextTile } ?: return null
    return TeaGameMoment(newTier = tier)
}

internal enum class LetterGameMoment { FIRST_LETTER, HALFWAY, COMPLETE }

internal fun letterGameMoment(before: Int, after: Int): LetterGameMoment? {
    if (after != before + 1) return null
    return when (after) {
        1 -> LetterGameMoment.FIRST_LETTER
        STAR_LETTER_PAIRS / 2 -> LetterGameMoment.HALFWAY
        STAR_LETTER_PAIRS -> LetterGameMoment.COMPLETE
        else -> null
    }
}

internal data class BubbleMilestone(val count: Int, val title: String)

internal fun bubbleGameMoment(before: Int, after: Int): BubbleMilestone? {
    if (after <= before || after != before + 1) return null
    val title = when {
        after == 10 -> "十个泡泡，松一口气"
        after == 30 -> "放走了一小串烦恼"
        after == 60 -> "攒起一片泡泡浪花"
        after >= 100 && after % 100 == 0 -> "给自己一场泡泡雨"
        else -> return null
    }
    return BubbleMilestone(after, title)
}
