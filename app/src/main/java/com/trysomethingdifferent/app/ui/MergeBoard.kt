package com.trysomethingdifferent.app.ui

import kotlin.random.Random

internal enum class Slide { LEFT, RIGHT, UP, DOWN }

internal data class MergeBoard(val tiles: List<Int>, val score: Long = 0) {
    init {
        require(tiles.size == 16 && tiles.all { it == 0 || (it >= 2 && it and (it - 1) == 0) } && score >= 0)
    }

    fun slide(direction: Slide): MergeBoard {
        val result = MutableList(16) { 0 }
        var gained = 0L
        for (line in 0..3) {
            val indices = (0..3).map { offset ->
                when (direction) {
                    Slide.LEFT -> line * 4 + offset
                    Slide.RIGHT -> line * 4 + 3 - offset
                    Slide.UP -> offset * 4 + line
                    Slide.DOWN -> (3 - offset) * 4 + line
                }
            }
            val values = indices.map(tiles::get).filter { it != 0 }
            var read = 0
            var write = 0
            while (read < values.size) {
                var value = values[read++]
                if (values.getOrNull(read) == value && value <= Int.MAX_VALUE / 2) {
                    value *= 2
                    gained += value
                    read++
                }
                result[indices[write++]] = value
            }
        }
        return MergeBoard(result, score + gained)
    }

    fun addTile(random: Random = Random.Default): MergeBoard {
        val index = tiles.indices.filter { tiles[it] == 0 }.randomOrNull(random) ?: return this
        return copy(tiles = tiles.toMutableList().apply { set(index, if (random.nextInt(10) == 0) 4 else 2) })
    }

    fun move(direction: Slide, random: Random = Random.Default): MergeBoard {
        val shifted = slide(direction)
        return if (shifted == this) this else shifted.addTile(random)
    }

    val canMove: Boolean get() = 0 in tiles || Slide.entries.any { slide(it) != this }

    companion object {
        fun fresh(random: Random = Random.Default) =
            MergeBoard(List(16) { 0 }).addTile(random).addTile(random)
    }
}
