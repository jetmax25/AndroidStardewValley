package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.caveguide.MinesFloorRow
import com.pickledgames.stardewvalleyguide.caveguide.MineBand
import com.pickledgames.stardewvalleyguide.caveguide.MineSpecialFloor
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-702: a floor row's "Possible: …" line, as drawn. The row clears its children's semantics (one TalkBack stop), so
 * no semantics query sees the drawn words; a golden of the one row does.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h891dp-xhdpi")
class SpecialFloorsLineScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aFloorThatCanTurnSpecial_drawsThePossibleLine() {
        val row = MinesFloorRow(
            floor = 1,
            band = MineBand.EARTH,
            subTheme = null,
            isElevatorStop = false,
            isReached = false,
            icons = emptyList(),
            monsters = emptyList(),
            monstersOpen = false,
            specialFloors = listOf(MineSpecialFloor.INFESTED, MineSpecialFloor.MUSHROOM),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { MinesFloorRowView(row, { _, _ -> null }, {}) }
        }
        compose.onNodeWithTag(MinesFloorRowTags.floor(1))
            .captureRoboImage("src/test/screenshots/caveguide_floor_special_row.png")
    }
}
