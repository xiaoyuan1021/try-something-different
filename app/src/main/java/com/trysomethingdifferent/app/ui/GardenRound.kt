package com.trysomethingdifferent.app.ui

import kotlin.math.abs

internal enum class GardenMark(val code: Char) {
    EMPTY('.'), CROSS('x'), CROWN('Q');

    fun next(): GardenMark = when (this) {
        EMPTY -> CROSS
        CROSS -> CROWN
        CROWN -> EMPTY
    }
}

internal class GardenPuzzle(val id: Int, val author: String, rows: List<String>) {
    val size = rows.size
    val regions = rows.joinToString("")
    val labelCells = regions.toSet().mapTo(mutableSetOf()) { regions.indexOf(it) }
    val solution by lazy { solutions(limit = 1).first() }

    // Kotlin port of the row-wise search in samimsu/queens-game's solveQueens.ts.
    // Reject repeated regions early, and stop when the requested number of solutions is found.
    fun solutions(limit: Int): List<List<Int>> {
        require(limit > 0)
        val found = mutableListOf<List<Int>>()
        val columns = IntArray(size)
        fun search(row: Int) {
            if (row == size) {
                found.add(columns.mapIndexed { r, col -> r * size + col })
                return
            }
            for (col in 0 until size) {
                if (row > 0 && abs(col - columns[row - 1]) == 1) continue
                val region = regions[row * size + col]
                if ((0 until row).any { columns[it] == col || regions[it * size + columns[it]] == region }) continue
                columns[row] = col
                search(row + 1)
                if (found.size >= limit) return
            }
        }
        search(0)
        return found
    }
}

internal data class GardenRound(val puzzle: GardenPuzzle, val cells: List<GardenMark>) {
    val crowns = cells.indices.filter { cells[it] == GardenMark.CROWN }
    val clashes = findClashes()
    val solved = crowns.size == puzzle.size && clashes.isEmpty()

    // Adapted from getClashingQueens and checkWinCondition in upstream gameLogic.ts.
    private fun findClashes(): Set<Int> {
        val size = puzzle.size
        val byRow = crowns.groupingBy { it / size }.eachCount()
        val byColumn = crowns.groupingBy { it % size }.eachCount()
        val byRegion = crowns.groupingBy { puzzle.regions[it] }.eachCount()
        fun crownAt(row: Int, col: Int) =
            row in 0 until size && col in 0 until size && cells[row * size + col] == GardenMark.CROWN

        return crowns.filterTo(mutableSetOf()) { cell ->
            val row = cell / size
            val col = cell % size
            byRow.getValue(row) > 1 || byColumn.getValue(col) > 1 || byRegion.getValue(puzzle.regions[cell]) > 1 ||
                crownAt(row - 1, col - 1) || crownAt(row - 1, col + 1) ||
                crownAt(row + 1, col - 1) || crownAt(row + 1, col + 1)
        }
    }

    fun tap(cell: Int): GardenRound {
        if (solved || cell !in cells.indices) return this
        return copy(cells = cells.toMutableList().apply { this[cell] = this[cell].next() })
    }

    fun hintCell(): Int? {
        val solution = puzzle.solution
        return crowns.firstOrNull { it !in solution } ?: solution.firstOrNull { it !in crowns }
    }

    fun encode() = "${puzzle.id}:" + cells.joinToString("") { it.code.toString() }

    companion object {
        fun fresh(puzzle: GardenPuzzle = gardenPuzzles.first()) =
            GardenRound(puzzle, List(puzzle.regions.length) { GardenMark.EMPTY })

        fun restore(saved: String?): GardenRound? {
            val parts = saved?.split(':', limit = 2) ?: return null
            if (parts.size != 2) return null
            val puzzle = gardenPuzzles.find { it.id == parts[0].toIntOrNull() } ?: return null
            if (parts[1].length != puzzle.regions.length) return null
            val cells = parts[1].map { code -> GardenMark.entries.find { it.code == code } ?: return null }
            return GardenRound(puzzle, cells)
        }
    }
}
