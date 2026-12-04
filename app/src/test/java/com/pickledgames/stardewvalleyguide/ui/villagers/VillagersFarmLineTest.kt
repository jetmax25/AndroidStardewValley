package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-411, BACKLOG 10.1.8: each villager screen's bar draws the shell's farm line ([VillagersDependencies.farmName],
 * ASV-346's `rememberShellFarmName`) in its **first** composed frame. The screen is composed with the clock held, so
 * only its initial composition runs and a farm line read the old way (`produceState(null) { farmStore.currentFarm()… }`)
 * is still null there and the test fails; the store's farm ("Home") differs from the shell's line too, so only the shell's can
 * pass.
 *
 * ASV-454: the v2 Compose rule (`junit4.v2.createComposeRule`, a `StandardTestDispatcher`), as every other screen test.
 * The v1 rule this class used ran the screens' effects on an unconfined dispatcher, so a store read finishing on Room's
 * thread (`room-test-db`) resumed the screen's coroutine there: its state write woke the recomposer off the main thread,
 * which measured a frame while the main thread was measuring one (CI run 47328450068: `IllegalArgumentException`
 * "performMeasureAndLayout called during measure layout" at `InlineClassHelper.kt:36`; ASV-411 met the same race once as
 * a `SlotTable` error). Under the v2 rule every effect resumes on the main thread.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp-mdpi")
class VillagersFarmLineTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("villagers-farm-line-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val deps = VillagersDependencies(
        farmStore = store,
        guideData = GuideDataTestFiles.guideData(),
        listDisplayOptions = ListDisplayOptionsStore(
            context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .also { it.edit().clear().commit() },
        ),
        sprite = { 0 },
        openItem = {},
        farmName = MutableStateFlow(SHELL_FARM),
    )

    init {
        val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
    }

    private var composed by mutableStateOf(true)

    @After
    fun closeScreen() {
        compose.mainClock.autoAdvance = true
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    /**
     * Composes [screen] with the clock held, so only its initial composition runs (no frame advances, so no store read
     * can land); its bar then reads "[title], Shell Farm". The clock is let go before the test ends, so teardown
     * disposes a settled composition.
     */
    private fun assertFirstFrameFarmLine(title: String, screen: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { if (composed) screen() }
        }
        try {
            compose.onNodeWithContentDescription("$title, $SHELL_FARM").assertExists()
        } finally {
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
    }

    @Test
    fun schedule_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(ScheduleStrings.title("Abigail")) { ScheduleScreen("Abigail", deps) }

    @Test
    fun villagersGrid_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(VillagersGridStrings.TITLE) { VillagersGridScreen(deps, onOpenVillager = {}) }

    @Test
    fun children_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(VillagerRelationshipStrings.CHILDREN) { ChildrenScreen(deps) }

    @Test
    fun birthdays_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(BirthdaysStrings.TITLE) { BirthdaysScreen(deps, onOpenVillager = {}) }

    @Test
    fun gifts_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(GiftsListStrings.TITLE) { GiftsListScreen(deps) }

    @Test
    fun friendship_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(FriendshipStrings.TITLE) { FriendshipScreen(deps, onOpenVillager = {}) }

    @Test
    fun friendshipPage_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine("Abigail") { FriendshipEditorScreen("Abigail", deps, onOpenVillager = {}) }

    @Test
    fun heartEvents_drawsTheFarmLineInItsFirstFrame() =
        assertFirstFrameFarmLine(HeartEventsStrings.title(null)) { HeartEventsScreen(deps, onOpenEvent = {}) }

    @Test
    fun villagerPage_drawsTheFarmLineInItsFirstFrame() = assertFirstFrameFarmLine("Abigail") {
        VillagerDetailScreen("Abigail", deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {})
    }

    private companion object {
        const val SHELL_FARM = "Shell Farm"
        const val WAIT_MS = 20_000L
    }
}
