package com.trysomethingdifferent.app.ui

import kotlin.random.Random

internal const val STAR_LETTER_ROWS = 4
internal const val STAR_LETTER_CARDS = STAR_LETTER_ROWS * STAR_LETTER_ROWS
internal const val STAR_LETTER_PAIRS = STAR_LETTER_CARDS / 2

internal data class StarLettersRound(
    val cards: List<Int>,
    val lit: Int = 0,
    val first: Int? = null,
    val second: Int? = null,
    val latestLetter: Int? = null,
    val endingPending: Boolean = false,
) {
    val pairCount: Int get() = lit.countOneBits()
    val complete: Boolean get() = pairCount == STAR_LETTER_PAIRS

    fun isLit(index: Int): Boolean = hasLetter(cards[index])

    fun hasLetter(letter: Int): Boolean = letter in 0 until STAR_LETTER_PAIRS && lit and (1 shl letter) != 0

    fun faceUp(index: Int): Boolean = isLit(index) || index == first || index == second

    fun reveal(index: Int): StarLettersRound {
        if (index !in cards.indices || faceUp(index)) return this
        val previous = first
        if (previous == null || second != null) return copy(first = index, second = null)
        val constellation = cards[index]
        return if (cards[previous] == constellation) {
            val matched = lit or (1 shl constellation)
            copy(lit = matched, first = null, latestLetter = constellation,
                endingPending = matched.countOneBits() == STAR_LETTER_PAIRS)
        } else {
            copy(second = index)
        }
    }

    fun closeUnpaired(): StarLettersRound = if (second == null) this else copy(first = null, second = null)

    fun acknowledgeEnding(): StarLettersRound = if (endingPending) copy(endingPending = false) else this

    // Transient reveals from a nonmatching turn close when the round is reopened.
    fun encode(): String = listOf(
        "2",
        cards.joinToString(""),
        lit,
        if (second == null) first ?: -1 else -1,
        latestLetter ?: -1,
        if (endingPending) 1 else 0,
    ).joinToString("|")

    companion object {
        fun fresh(random: Random = Random.Default): StarLettersRound = StarLettersRound(
            List(STAR_LETTER_CARDS) { it % STAR_LETTER_PAIRS }.shuffled(random),
        )

        fun restore(value: String?): StarLettersRound? {
            if (value == null || value.length !in 24..36) return null
            val fields = value.split('|')
            val pending = when (fields.first()) {
                "1" -> if (fields.size == 5) false else return null
                "2" -> if (fields.size == 6 && fields[5] in listOf("0", "1")) fields[5] == "1" else return null
                else -> return null
            }
            if (fields[1].length != STAR_LETTER_CARDS) return null
            val cards = fields[1].map { it.digitToIntOrNull() ?: return null }
            val counts = cards.groupingBy { it }.eachCount()
            if ((0 until STAR_LETTER_PAIRS).any { counts[it] != 2 }) return null
            val lit = fields[2].toIntOrNull()?.takeIf { it in 0 until (1 shl STAR_LETTER_PAIRS) } ?: return null
            val selected = fields[3].toIntOrNull()?.takeIf { it in -1 until STAR_LETTER_CARDS } ?: return null
            val recent = fields[4].toIntOrNull()?.takeIf { it in -1 until STAR_LETTER_PAIRS } ?: return null
            val round = StarLettersRound(cards, lit, selected.takeIf { it >= 0 },
                latestLetter = recent.takeIf { it >= 0 }, endingPending = pending)
            if (pending && !round.complete) return null
            if (selected >= 0 && round.isLit(selected)) return null
            if ((lit == 0) != (recent == -1) || (recent >= 0 && !round.hasLetter(recent))) return null
            return round
        }
    }
}
