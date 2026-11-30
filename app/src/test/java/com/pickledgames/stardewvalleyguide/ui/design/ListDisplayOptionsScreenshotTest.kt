package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Companion.COMPLETED_SECTION_KEY
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Companion.SORT_SECTION_KEY
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-165 golden: [StardewListHeader] fed by a [ListDisplayOptionsMenu] with two pill rows (Heart Events' "A–Z |
 * Hearts" and "Missing | All") and "Relevant now" off its default in the sheet, so the button reads "Sort & filter · 1".
 * Its own class: `ComponentScreenshotTest` belongs to ASV-166 next.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h1400dp-xhdpi")
class ListDisplayOptionsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun listHeaderPills_light() {
        val menu = ListDisplayOptionsMenu.sessionOnly(
            inGameSort = ListDisplayOptionsMenu.InGameSort.HEARTS,
            fallback = ListDisplayOptions(sort = ListSort.ALPHABETICAL),
            extraSections = { listOf(TrackerListState.relevantNowSection(it)) },
        )
        menu.update { it.copy(showCompleted = false).withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF) }

        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val options by menu.options.collectAsState()
                val layout = remember(options) { menu.layout(listOf(SORT_SECTION_KEY, COMPLETED_SECTION_KEY)) }
                Box(Modifier.testTag(TAG).width(420.dp).background(StardewTheme.colors.surfaceScreen)) {
                    StardewListHeader(
                        placeholder = "Search events",
                        search = "",
                        onSearchChange = {},
                        changedCount = layout.changedCount,
                        onOpenSheet = {},
                        pills = layout.pillSections(),
                        onSelectPill = { section, choice -> layout.select(section, choice) },
                    )
                }
            }
        }
        compose.onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/list_header_pills_light.png")
    }

    private companion object {
        const val TAG = "list_header_pills"
    }
}
