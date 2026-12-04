package com.pickledgames.stardewvalleyguide.ui.design.catalog

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
// ASV-209
import androidx.compose.ui.test.performClick
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Component goldens (ASV-009, decision A4): every component the ticket lists, light and dark, from
 * the debug catalog's own sections (`ComponentCatalog.kt`), on [StardewColors.surfaceScreen]. Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Light and dark are the same picture today, as the token goldens are: iOS keeps one palette for
 * both appearances (only the backdrop's blur differs, and no component draws the backdrop).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// A plain Application: the real one starts ads, billing and Dagger, which a component shot does not need.
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h1400dp-xhdpi")
class ComponentScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun woodTabStrip_light() = capture("component_wood_tab_strip_light", dark = false) { WoodTabStripSection() }
    @Test fun woodTabStrip_dark() = capture("component_wood_tab_strip_dark", dark = true) { WoodTabStripSection() }

    @Test fun hubRow_light() = capture("component_hub_row_light", dark = false, options = MAP_SPRITE) { HubRowSection() }
    @Test fun hubRow_dark() = capture("component_hub_row_dark", dark = true, options = MAP_SPRITE) { HubRowSection() }

    @Test fun hubScreen_light() = capture("component_hub_screen_light", dark = false) { HubScreenSection() }
    @Test fun hubScreen_dark() = capture("component_hub_screen_dark", dark = true) { HubScreenSection() }

    @Test fun listScreen_light() = capture("component_list_screen_light", dark = false) { ListScreenSection() }
    @Test fun listScreen_dark() = capture("component_list_screen_dark", dark = true) { ListScreenSection() }

    @Test fun spriteRow_light() = capture("component_row_sprite_light", dark = false, options = MAP_SPRITE) { SpriteRowSection() }
    @Test fun spriteRow_dark() = capture("component_row_sprite_dark", dark = true, options = MAP_SPRITE) { SpriteRowSection() }

    @Test fun detailHeader_light() = capture("component_detail_header_light", dark = false) { DetailHeaderSection() }
    @Test fun detailHeader_dark() = capture("component_detail_header_dark", dark = true) { DetailHeaderSection() }
    // ASV-345: the heart badge after the name.
    @Test fun detailHeaderBadge_light() = capture("component_detail_header_badge_light", dark = false) { DetailHeaderBadgeSection() }

    @Test fun sectionHeader_light() = capture("component_section_header_light", dark = false) { SectionHeaderSection() }
    @Test fun sectionHeader_dark() = capture("component_section_header_dark", dark = true) { SectionHeaderSection() }

    @Test fun checkOffRow_light() = capture("component_checkoff_row_light", dark = false) { CheckOffRowSection() }
    @Test fun checkOffRow_dark() = capture("component_checkoff_row_dark", dark = true) { CheckOffRowSection() }

    @Test fun emptyState_light() = capture("component_empty_state_light", dark = false) { EmptyStateSection() }
    @Test fun emptyState_dark() = capture("component_empty_state_dark", dark = true) { EmptyStateSection() }

    @Test fun proGate_light() = capture("component_pro_gate_light", dark = false) { ProGateSection() }
    @Test fun proGate_dark() = capture("component_pro_gate_dark", dark = true) { ProGateSection() }

    // ASV-127
    @Test fun button_light() = capture("component_button_light", dark = false) { ButtonSection() }
    @Test fun button_dark() = capture("component_button_dark", dark = true) { ButtonSection() }

    @Test fun buttonDisabled_light() = capture("component_button_disabled_light", dark = false) { DisabledButtonSection() }
    @Test fun buttonDisabled_dark() = capture("component_button_disabled_dark", dark = true) { DisabledButtonSection() }

    @Test fun rowCentered_light() = capture("component_row_centered_light", dark = false) { CenteredRowSection() }
    @Test fun rowCentered_dark() = capture("component_row_centered_dark", dark = true) { CenteredRowSection() }

    @Test fun switch_light() = capture("component_switch_light", dark = false) { SwitchSection() }
    @Test fun switch_dark() = capture("component_switch_dark", dark = true) { SwitchSection() }

    @Test fun slider_light() = capture("component_slider_light", dark = false) { SliderSection() }
    @Test fun slider_dark() = capture("component_slider_dark", dark = true) { SliderSection() }

    @Test fun message_light() = capture("component_message_light", dark = false) { MessageSection() }
    @Test fun message_dark() = capture("component_message_dark", dark = true) { MessageSection() }

    // ASV-128
    @Test fun backdrop_light() = capture("component_backdrop_light", dark = false) { BackdropSection() }
    @Test fun backdrop_dark() = capture("component_backdrop_dark", dark = true) { BackdropSection() }

    // ASV-166
    @Test fun tileGrid_light() = capture("tile_grid_light", dark = false) { TileGridSection() }
    @Test fun tileGrid_dark() = capture("tile_grid_dark", dark = true) { TileGridSection() }
    // ASV-349: the villager composite tile, unframed.
    @Test fun tileVillager_light() = capture("component_tile_villager_light", dark = false) { VillagerCompositeTileSection() }

    /** The Parsnip tile's long-press menu, open: the whole window, as the menu is a popup above the grid. */
    @Test
    @Config(qualifiers = "w420dp-h504dp-xhdpi")
    fun tileMenu_light() = capture(
        "tile_menu_light",
        dark = false,
        screen = true,
        act = { compose.onNodeWithContentDescription("Parsnip").performTouchInput { longClick() } },
    ) { TileGridSection() }

    @Test fun heartMeter10_light() = capture("heart_meter_10_light", dark = false) { HeartMeterSection() }
    @Test fun heartMeter14_light() = capture("heart_meter_14_light", dark = false) {
        HeartMeterSection(cap = StardewHeartMeter.PARTNER_CAP)
    }
    @Test fun heartMeter_dark() = capture("heart_meter_dark", dark = true) { HeartMeterSection() }

    @Test fun heartsStepper_light() = capture("hearts_stepper_light", dark = false) { HeartsStepperSection() }
    @Test fun heartsStepper_dark() = capture("hearts_stepper_dark", dark = true) { HeartsStepperSection() }

    @Test fun rowHearts_light() = capture("row_hearts_light", dark = false) { HeartsRowSection() }
    @Test fun rowTags_light() = capture("row_tags_light", dark = false) { TagsRowSection() }

    // ASV-177: the button over the sheet's sections, on the sheet's container colour.
    @Test fun filterSheet_light() = capture("filter_sheet_light", dark = false) { FilterSheetSection() }
    @Test fun filterSheet_dark() = capture("filter_sheet_dark", dark = true) { FilterSheetSection() }
    @Test fun filterSheetSession_light() = capture("filter_sheet_session_light", dark = false) {
        FilterSheetSection(sessionOnly = true)
    }

    // ASV-209: closed, then open (a tap on "Change") with the second option chosen; the drop-down is a popup,
    // so the open shot is of the screen.
    @Test fun menuButtonClosed_light() = capture("component_menu_button_closed_light", dark = false) { MenuButtonSection() }
    @Test fun menuButtonClosed_dark() = capture("component_menu_button_closed_dark", dark = true) { MenuButtonSection() }

    @Test
    @Config(qualifiers = "w420dp-h400dp-xhdpi")
    fun menuButtonOpen_light() = capture(
        "component_menu_button_open_light",
        dark = false,
        screen = true,
        act = { compose.onNodeWithContentDescription("Change").performClick() },
    ) { MenuButtonSection() }

    @Test
    @Config(qualifiers = "w420dp-h400dp-xhdpi")
    fun menuButtonOpen_dark() = capture(
        "component_menu_button_open_dark",
        dark = true,
        screen = true,
        act = { compose.onNodeWithContentDescription("Change").performClick() },
    ) { MenuButtonSection() }

    // ASV-210: the stats block: a fish's three quality rows, a dish's one row, and the fish at an accessibility text
    // size (its values stacked under each star).
    @Test fun statsFish_light() = capture("component_stats_fish_light", dark = false, options = STATS_FISH) { StatsFishSection() }
    @Test fun statsFish_dark() = capture("component_stats_fish_dark", dark = true, options = STATS_FISH) { StatsFishSection() }
    @Test fun statsDish_light() = capture("component_stats_dish_light", dark = false, options = STATS_DISH) { StatsDishSection() }
    @Test fun statsDish_dark() = capture("component_stats_dish_dark", dark = true, options = STATS_DISH) { StatsDishSection() }
    @Test fun statsLargeText_light() =
        capture("component_stats_large_text_light", dark = false, options = STATS_LARGE_TEXT) { StatsFishSection(largeText = true) }

    // ASV-242: the tracker list over iOS's preview rows, and its empty state (a search that matches nothing) under the
    // progress plank.
    @Test fun trackerList_light() = capture("component_tracker_list_light", dark = false) { TrackerListSection() }
    @Test fun trackerList_dark() = capture("component_tracker_list_dark", dark = true) { TrackerListSection() }
    @Test fun trackerListEmpty_light() = capture("tracker_list_empty_light", dark = false) { TrackerListSection(search = "zzz") }

    // ASV-243: the fact card (three lines) and the stepper card (a capacity of 5, both buttons live).
    @Test fun factCard_light() = capture("component_fact_card_light", dark = false) { FactCardSection() }
    @Test fun factCard_dark() = capture("component_fact_card_dark", dark = true) { FactCardSection() }
    @Test fun stepperCard_light() = capture("component_stepper_card_light", dark = false) { StepperCardSection() }
    @Test fun stepperCard_dark() = capture("component_stepper_card_dark", dark = true) { StepperCardSection() }

    // ASV-265: a row's control inside its glass (the plain "Details"), and under the title at a large text size.
    @Test fun rowControl_light() = capture("component_row_control_light", dark = false) { RowControlSection() }
    @Test fun rowControl_dark() = capture("component_row_control_dark", dark = true) { RowControlSection() }
    @Test fun rowControlLargeText_light() =
        capture("component_row_control_large_text_light", dark = false) { RowControlSection(largeText = true) }

    // ASV-351: the bar's Report button at the trailing edge, a short and a wrapping title (no sprite, exact).
    @Test fun reportButton_light() = capture("component_report_button_light", dark = false) { ReportButtonSection() }

    // ASV-449: the button's icon form, enabled and disabled (the 48 px `Parsnip` at 96 px, exact).
    @Test fun buttonIcon_light() = capture("component_button_icon_light", dark = false) { IconButtonSection() }

    // ASV-407: the co-op bar items: the player switcher in two bars (with Report and alone), "Shared" alone and in a bar,
    // and the initials avatar (text and shapes only, exact).
    @Test fun playerSwitcher_light() = capture("component_player_switcher_light", dark = false) { PlayerSwitcherSection() }
    @Test fun playerSwitcher_dark() = capture("component_player_switcher_dark", dark = true) { PlayerSwitcherSection() }
    @Test fun sharedBadge_light() = capture("component_shared_badge_light", dark = false) { SharedBadgeSection() }
    @Test fun initialsAvatar_light() = capture("component_initials_avatar_light", dark = false) { InitialsAvatarSection() }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(
        name: String,
        dark: Boolean,
        options: RoborazziOptions = EXACT,
        screen: Boolean = false,
        act: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                Box(
                    Modifier
                        .testTag(TAG)
                        .width(420.dp)
                        .background(StardewTheme.colors.surfaceScreen)
                        .padding(StardewSpace.l),
                ) {
                    content()
                }
            }
        }
        act()
        compose.waitForIdle()
        if (screen) {
            captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
        } else {
            compose.onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
        }
    }

    private companion object {
        const val TAG = "component"

        /** Every shot compares exactly, except the two below. */
        val EXACT = RoborazziOptions()

        /**
         * The two shots that draw the `Map` sprite (2.4 times wider than tall, drawn 48 dp
         * nearest-neighbour) may differ by 0.02% of their pixels: Linux CI samples one source row
         * of it differently from macOS, 53 pixels (0.011%) of the hub-row shot. A changed digit in a
         * row figure already differs by about 128 pixels (0.026%), so a real change still fails.
         */
        val MAP_SPRITE = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0002f))

        // ASV-210: the stats shots draw the 48 px `Gold` / `Health` / `Energy` art at 36 px (and the stars),
        // nearest-neighbour at a non-integer ratio, which Linux CI samples differently from macOS (as `Map`). CI
        // noise as Roborazzi measured it (PR #116 review), against a one-digit change in the same shot:

        /** Dish pair: 31 px of noise (0.019%); 0.04% allows 66 px, a changed digit is about 125 px. */
        val STATS_DISH = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0004f))

        /** Large text: 156 px of noise (0.023%); 0.03% allows 207 px, a changed digit is 364 px (0.053%). */
        val STATS_LARGE_TEXT = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0003f))

        /**
         * Fish pair: 158 px of noise (0.066%) is more than a 2 → 3 digit change (125 px), so no threshold catches
         * every digit here: 0.08% (191 px) pins the layout and art only. The same Catfish figures stay pinned by the
         * large-text shot (0.03%) and by `StardewStatsBlockTest`.
         */
        val STATS_FISH = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0008f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
