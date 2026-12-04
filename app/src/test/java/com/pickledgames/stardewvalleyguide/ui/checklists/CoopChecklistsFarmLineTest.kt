package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crafting.CraftingStrings
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterStrings
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingStrings
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingStrings
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumStrings
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingListScreen
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.extras.BooksListScreen
import com.pickledgames.stardewvalleyguide.ui.extras.ExtrasScreenStrings
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsRootScreen
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsStrings
import com.pickledgames.stardewvalleyguide.ui.extras.RaccoonListScreen
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsListScreen
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsScreenStrings
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesListScreen
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesStrings
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-412 (BACKLOG 10.1.8): each sprint-4 root screen's bar has the farm line in its **first** composed frame, read
 * from the shell ([com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName]); a screen that started its line
 * from `produceState(null) { farmStore.currentFarm()… }` drew null in that frame (ASV-346's `ShellFarmNameTest`). The
 * shell's name is held already, as `ShellActivity` reads it before `setContent`; the store's farm is a different name,
 * so a line read from the store could not pass either.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CoopChecklistsFarmLineTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("coop-checklists-farm-line", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    init {
        val id = room.db.getFarmDao().insertFarm(Farm("Store", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private val environment = ShellEnvironment(guideData, store, TestShell.composer, MutableStateFlow(SUNNY))
    private val deps = ChecklistsDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
    )

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    /** Pushes [screen] and lets exactly one frame run: the screen's first; its bar then reads "[title], Sunny Farm". */
    private fun assertTheFirstFrameHasTheFarmLine(title: String, screen: @Composable () -> Unit) {
        var pushed by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    if (pushed) screen()
                }
            }
        }
        compose.runOnUiThread {
            pushed = true
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("$title, $SUNNY").assertExists()
    }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Cooking() = assertTheFirstFrameHasTheFarmLine(CookingStrings.TITLE) { CookingScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Fishing() =
        assertTheFirstFrameHasTheFarmLine(FishingStrings.TITLE) { FishingScreen(deps, ShellTab.Checklists) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_CommunityCenter() =
        assertTheFirstFrameHasTheFarmLine(CommunityCenterStrings.TITLE) { CommunityCenterScreen(deps, ShellTab.Checklists) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Museum() =
        assertTheFirstFrameHasTheFarmLine(MuseumStrings.TITLE) { MuseumScreen(deps, ShellTab.Checklists) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Quests() =
        assertTheFirstFrameHasTheFarmLine(QuestsScreenStrings.TITLE) { QuestsListScreen(deps, ShellTab.Checklists) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Crafting() =
        assertTheFirstFrameHasTheFarmLine(CraftingStrings.TITLE) { CraftingListScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_SecretNotes() =
        assertTheFirstFrameHasTheFarmLine(SecretNotesStrings.TITLE) { SecretNotesListScreen(deps, ShellTab.Checklists) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Books() =
        assertTheFirstFrameHasTheFarmLine(ExtrasScreenStrings.BOOKS) { BooksListScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_Raccoon() =
        assertTheFirstFrameHasTheFarmLine(ExtrasScreenStrings.RACCOON) { RaccoonListScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_FishPonds() =
        assertTheFirstFrameHasTheFarmLine(FishPondsStrings.TITLE) { FishPondsRootScreen(deps, ShellTab.Farm) }

    private companion object {
        /** The shell's farm name; the store's farm is "Store Farm". */
        const val SUNNY = "Sunny Farm"
    }
}
