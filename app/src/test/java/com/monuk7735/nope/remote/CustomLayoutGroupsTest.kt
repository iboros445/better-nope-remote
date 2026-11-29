package com.monuk7735.nope.remote

import com.monuk7735.nope.remote.composables.PlacedTvButton
import com.monuk7735.nope.remote.composables.TvLayoutGroup
import com.monuk7735.nope.remote.composables.groupCustomLayout
import com.monuk7735.nope.remote.models.database.AndroidTvButtonCatalog
import com.monuk7735.nope.remote.models.database.AndroidTvButtonDBModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomLayoutGroupsTest {
    private fun at(key: String, col: Int, row: Int) =
        PlacedTvButton(AndroidTvButtonDBModel(name = key, keyCodeName = key), col, row)

    private fun keys(group: TvLayoutGroup.Pill) = group.buttons.map { it.keyCodeName.removePrefix("KEYCODE_") }

    @Test
    fun defaultCustomLayoutBecomesDpadSystemPillAndVolumeRocker() {
        val placed = AndroidTvButtonCatalog.getDefaultOnScreenButtons().map {
            PlacedTvButton(it, it.gridCol!!, it.gridRow!!)
        }
        val groups = groupCustomLayout(placed)

        assertEquals(1, groups.count { it is TvLayoutGroup.DPad })
        val pills = groups.filterIsInstance<TvLayoutGroup.Pill>()
        assertTrue(pills.any { !it.vertical && keys(it) == listOf("BACK", "HOME", "MENU") })
        assertTrue(pills.any { it.vertical && keys(it) == listOf("VOLUME_UP", "VOLUME_DOWN") })
        // Every button is drawn exactly once.
        val drawn = groups.sumOf {
            when (it) {
                is TvLayoutGroup.DPad -> 5
                is TvLayoutGroup.Pill -> it.buttons.size
                is TvLayoutGroup.Single -> 1
            }
        }
        assertEquals(placed.size, drawn)
    }

    @Test
    fun incompleteDpadStaysLoose() {
        val groups = groupCustomLayout(
            listOf(
                at("KEYCODE_DPAD_CENTER", 2, 2),
                at("KEYCODE_DPAD_UP", 2, 1),
                at("KEYCODE_DPAD_LEFT", 1, 2),
                at("KEYCODE_DPAD_RIGHT", 3, 2),
            ),
        )
        assertTrue(groups.none { it is TvLayoutGroup.DPad })
        // Left | OK | Right still join into a row.
        val pill = groups.filterIsInstance<TvLayoutGroup.Pill>().single()
        assertEquals(listOf("DPAD_LEFT", "DPAD_CENTER", "DPAD_RIGHT"), keys(pill))
    }

    @Test
    fun upDownPairsJoinInScreenOrderStackedOrSideBySide() {
        val stacked = groupCustomLayout(listOf(at("KEYCODE_VOLUME_DOWN", 0, 3), at("KEYCODE_VOLUME_UP", 0, 4)))
        val p1 = stacked.single() as TvLayoutGroup.Pill
        assertEquals(true, p1.vertical)
        assertEquals(3, p1.row)
        assertEquals(listOf("VOLUME_DOWN", "VOLUME_UP"), keys(p1))

        val side = groupCustomLayout(listOf(at("KEYCODE_CHANNEL_DOWN", 1, 0), at("KEYCODE_CHANNEL_UP", 2, 0)))
        val p2 = side.single() as TvLayoutGroup.Pill
        assertEquals(false, p2.vertical)
        assertEquals(1, p2.col)
    }

    @Test
    fun gapsSplitRowsAndLoneButtonsStaySingle() {
        val groups = groupCustomLayout(
            listOf(at("KEYCODE_TV_INPUT", 0, 5), at("ACTION_KEYBOARD", 2, 5), at("KEYCODE_POWER", 4, 5)),
        )
        assertEquals(3, groups.count { it is TvLayoutGroup.Single })
    }
}
