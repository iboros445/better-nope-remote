package com.monuk7735.nope.remote.composables

import com.monuk7735.nope.remote.models.database.AndroidTvButtonDBModel

/** A button resolved to its grid cell. */
data class PlacedTvButton(val button: AndroidTvButtonDBModel, val col: Int, val row: Int)

/**
 * How a custom Android TV layout is drawn. Buttons the user placed next to each other are
 * merged into the same joined controls the default remote uses, instead of loose squares.
 */
sealed interface TvLayoutGroup {
    /** Five keys in a plus shape around OK, drawn as one round D-pad over a 3x3 block. */
    data class DPad(
        val centerCol: Int,
        val centerRow: Int,
        val up: AndroidTvButtonDBModel,
        val down: AndroidTvButtonDBModel,
        val left: AndroidTvButtonDBModel,
        val right: AndroidTvButtonDBModel,
        val center: AndroidTvButtonDBModel,
    ) : TvLayoutGroup

    /**
     * Neighbouring keys joined into one pill, starting at ([col], [row]) and running
     * right (or down when [vertical]) for `buttons.size` cells.
     */
    data class Pill(
        val buttons: List<AndroidTvButtonDBModel>,
        val col: Int,
        val row: Int,
        val vertical: Boolean,
    ) : TvLayoutGroup

    data class Single(val placed: PlacedTvButton) : TvLayoutGroup
}

private val UP_DOWN_PAIRS = listOf(
    "KEYCODE_VOLUME_UP" to "KEYCODE_VOLUME_DOWN",
    "KEYCODE_CHANNEL_UP" to "KEYCODE_CHANNEL_DOWN",
)

/**
 * Groups placed buttons, in this order:
 * 1. a full D-pad (Up/Down/Left/Right around OK) becomes [TvLayoutGroup.DPad];
 * 2. Volume or Channel up/down placed next to each other become a two-key pill
 *    (vertical if stacked, horizontal if side by side);
 * 3. any other run of 2+ buttons in adjacent cells of one row becomes a horizontal pill;
 * 4. everything else stays a single button.
 */
fun groupCustomLayout(placed: List<PlacedTvButton>): List<TvLayoutGroup> {
    val byCell = LinkedHashMap<Pair<Int, Int>, PlacedTvButton>()
    val overlapping = mutableListOf<PlacedTvButton>()
    placed.forEach { p ->
        val cell = p.col to p.row
        if (cell in byCell) overlapping += p else byCell[cell] = p
    }
    val used = mutableSetOf<Pair<Int, Int>>()
    val groups = mutableListOf<TvLayoutGroup>()

    fun free(col: Int, row: Int, key: String): AndroidTvButtonDBModel? {
        val cell = col to row
        if (cell in used) return null
        return byCell[cell]?.button?.takeIf { it.keyCodeName == key }
    }

    // 1. D-pad
    byCell.values.filter { it.button.keyCodeName == "KEYCODE_DPAD_CENTER" }.forEach { c ->
        val (x, y) = c.col to c.row
        if ((x to y) in used) return@forEach
        val up = free(x, y - 1, "KEYCODE_DPAD_UP") ?: return@forEach
        val down = free(x, y + 1, "KEYCODE_DPAD_DOWN") ?: return@forEach
        val left = free(x - 1, y, "KEYCODE_DPAD_LEFT") ?: return@forEach
        val right = free(x + 1, y, "KEYCODE_DPAD_RIGHT") ?: return@forEach
        used += listOf(x to y, x to y - 1, x to y + 1, x - 1 to y, x + 1 to y)
        groups += TvLayoutGroup.DPad(x, y, up, down, left, right, c.button)
    }

    // 2. Up/down pairs
    UP_DOWN_PAIRS.forEach { (upKey, downKey) ->
        byCell.values.filter { it.button.keyCodeName == upKey }.forEach { u ->
            if ((u.col to u.row) in used) return@forEach
            val (x, y) = u.col to u.row
            when {
                free(x, y + 1, downKey) != null -> {
                    val d = free(x, y + 1, downKey)!!
                    used += listOf(x to y, x to y + 1)
                    groups += TvLayoutGroup.Pill(listOf(u.button, d), x, y, vertical = true)
                }
                free(x, y - 1, downKey) != null -> {
                    val d = free(x, y - 1, downKey)!!
                    used += listOf(x to y, x to y - 1)
                    groups += TvLayoutGroup.Pill(listOf(d, u.button), x, y - 1, vertical = true)
                }
                free(x - 1, y, downKey) != null -> {
                    val d = free(x - 1, y, downKey)!!
                    used += listOf(x to y, x - 1 to y)
                    groups += TvLayoutGroup.Pill(listOf(d, u.button), x - 1, y, vertical = false)
                }
                free(x + 1, y, downKey) != null -> {
                    val d = free(x + 1, y, downKey)!!
                    used += listOf(x to y, x + 1 to y)
                    groups += TvLayoutGroup.Pill(listOf(u.button, d), x, y, vertical = false)
                }
            }
        }
    }

    // 3. Horizontal runs, 4. singles
    byCell.values
        .filter { (it.col to it.row) !in used }
        .groupBy { it.row }
        .toSortedMap()
        .forEach { (_, inRow) ->
            val sorted = inRow.sortedBy { it.col }
            var run = mutableListOf<PlacedTvButton>()
            fun flush() {
                if (run.size >= 2) {
                    groups += TvLayoutGroup.Pill(run.map { it.button }, run.first().col, run.first().row, vertical = false)
                } else {
                    run.forEach { groups += TvLayoutGroup.Single(it) }
                }
                run = mutableListOf()
            }
            sorted.forEach { p ->
                if (run.isNotEmpty() && p.col != run.last().col + 1) flush()
                run += p
            }
            flush()
        }
    overlapping.forEach { groups += TvLayoutGroup.Single(it) }
    return groups
}
