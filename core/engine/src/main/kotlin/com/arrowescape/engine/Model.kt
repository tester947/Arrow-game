package com.arrowescape.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The four directions an arrow can point and travel in. */
@Serializable
enum class Direction(val dRow: Int, val dCol: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1),
}

data class Cell(val row: Int, val col: Int) {
    operator fun plus(d: Direction) = Cell(row + d.dRow, col + d.dCol)
    operator fun minus(d: Direction) = Cell(row - d.dRow, col - d.dCol)
}

/**
 * A straight arrow on the board.
 *
 * [row]/[col] is the arrow **head**. The body extends [length] - 1 cells
 * behind the head (opposite to [direction]). When tapped, the arrow slides
 * forward along [direction]; it escapes only if every cell between its head
 * and the board edge is empty.
 */
@Serializable
data class Arrow(
    val id: Int,
    val row: Int,
    val col: Int,
    val direction: Direction,
    val length: Int,
) {
    val head: Cell get() = Cell(row, col)

    /** Cells occupied by the arrow, head first. */
    fun cells(): List<Cell> = List(length) { k -> Cell(row - direction.dRow * k, col - direction.dCol * k) }

    /** Cells the arrow must travel through to leave a board of [size], nearest first. */
    fun escapePath(size: Int): List<Cell> {
        val out = ArrayList<Cell>()
        var c = head + direction
        while (c.row in 0 until size && c.col in 0 until size) {
            out += c
            c += direction
        }
        return out
    }
}

@Serializable
enum class Difficulty(val label: String) {
    @SerialName("tutorial") TUTORIAL("Tutorial"),
    @SerialName("beginner") BEGINNER("Beginner"),
    @SerialName("easy") EASY("Easy"),
    @SerialName("medium") MEDIUM("Medium"),
    @SerialName("hard") HARD("Hard"),
    @SerialName("expert") EXPERT("Expert"),
    @SerialName("daily") DAILY("Daily"),
    ;

    val folder: String get() = name.lowercase()
}

/** A complete puzzle definition, matching the level JSON format in assets/levels. */
@Serializable
data class Puzzle(
    val id: Int,
    val generatorVersion: Int,
    val boardSize: Int,
    val difficulty: Difficulty,
    val seed: Long,
    val arrows: List<Arrow>,
) {
    fun arrow(id: Int): Arrow = arrows.first { it.id == id }
}
