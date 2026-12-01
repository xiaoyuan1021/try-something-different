package com.trysomethingdifferent.app.ui

import kotlin.random.Random

internal enum class Slide { LEFT, RIGHT, UP, DOWN }

internal data class TileTravel(val from: Int, val to: Int, val value: Int)
internal data class TileMerge(val index: Int, val value: Int)
internal data class MergeTurn(
    val board: MergeBoard,
    val travel: List<TileTravel>,
    val merges: List<TileMerge>,
    val spawned: Int,
)

internal data class MergeBoard(val tiles: List<Int>, val score: Long = 0) {
    init {
        require(tiles.size == 16 && tiles.all { it == 0 || (it >= 2 && it and (it - 1) == 0) } && score >= 0)
    }

    fun slide(direction: Slide): MergeBoard = shift(direction)

    private fun shift(
        direction: Slide,
        travel: MutableList<TileTravel>? = null,
        merges: MutableList<TileMerge>? = null,
    ): MergeBoard {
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
            val occupied = indices.filter { tiles[it] != 0 }
            var read = 0
            var write = 0
            while (read < occupied.size) {
                val from = occupied[read++]
                val to = indices[write++]
                var value = tiles[from]
                travel?.add(TileTravel(from, to, value))
                val neighbor = occupied.getOrNull(read)
                if (neighbor != null && tiles[neighbor] == value && value <= Int.MAX_VALUE / 2) {
                    travel?.add(TileTravel(neighbor, to, value))
                    value *= 2
                    gained += value
                    merges?.add(TileMerge(to, value))
                    read++
                }
                result[to] = value
            }
        }
        val total = score.coerceAtMost(Long.MAX_VALUE - gained) + gained
        return MergeBoard(result, total)
    }

    fun addTile(random: Random = Random.Default): MergeBoard {
        val index = tiles.indices.filter { tiles[it] == 0 }.randomOrNull(random) ?: return this
        return copy(tiles = tiles.toMutableList().apply { set(index, if (random.nextInt(10) == 0) 4 else 2) })
    }

    fun move(direction: Slide, random: Random = Random.Default): MergeBoard {
        val shifted = slide(direction)
        return if (shifted == this) this else shifted.addTile(random)
    }

    fun turn(direction: Slide, random: Random = Random.Default): MergeTurn? {
        val travel = mutableListOf<TileTravel>()
        val merges = mutableListOf<TileMerge>()
        val shifted = shift(direction, travel, merges)
        if (shifted == this) return null
        val next = shifted.addTile(random)
        val spawned = next.tiles.indices.first { next.tiles[it] != shifted.tiles[it] }
        return MergeTurn(next, travel, merges, spawned)
    }

    val canMove: Boolean get() = 0 in tiles || Slide.entries.any { slide(it) != this }

    companion object {
        fun fresh(random: Random = Random.Default) =
            MergeBoard(List(16) { 0 }).addTile(random).addTile(random)
    }
}
