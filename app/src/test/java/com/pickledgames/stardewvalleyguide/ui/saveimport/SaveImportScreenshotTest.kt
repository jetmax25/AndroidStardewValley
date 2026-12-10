package com.pickledgames.stardewvalleyguide.ui.saveimport

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.saveimport.CoopSaveFixture
import com.pickledgames.stardewvalleyguide.saveimport.SaveFixtures
import com.pickledgames.stardewvalleyguide.saveimport.SaveFolderEntry
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportItem
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Import from Save goldens (ASV-486), on the app's first farm ("Unnamed Farm", nothing done) with the app's real
 * wiring ([saveImportDependencies]) and reader: the intro, the `pc16` save's preview against that empty farm, the
 * co-op `coop16` save's preview with its Players card (ASV-487), and two farm files picked as files ("Not a save"). No sprite is drawn but the backdrop (LANES rule 4). Goldens live in
 * `app/src/test/screenshots/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class SaveImportScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("save-import-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()

    private fun model(): SaveImportModel {
        runBlocking { withTimeout(TIMEOUT) { store.ensureFirstFarm() } }
        return SaveImportModel(saveImportDependencies(store, guideData) {}, room.scope(Dispatchers.Main))
    }

    @Test fun intro_light() = capture("save_import_intro_light", model(), hasTestTag(SaveImportTags.INTRO))

    @Test fun preview_light() {
        val model = model()
        val farm = SaveFixtures.bytes("pc16.farm")
        val info = SaveFixtures.bytes("pc16.SaveGameInfo")
        val folder = SaveImportItem.Folder(
            SaveFixtures.FOLDER_NAME,
            listOf(
                SaveFolderEntry(SaveFixtures.FOLDER_NAME) { farm.inputStream() },
                SaveFolderEntry("SaveGameInfo") { info.inputStream() },
            ),
        )
        model.handlePicked(Result.success(listOf(folder)))
        capture("save_import_preview_light", model, hasText("Apply to “Unnamed Farm”"))
    }

    /** ASV-487: ASV-482's co-op save (`coop16`: Mira, Ben, Ana, a blank cabin) against the empty farm. */
    @Test fun coop_light() {
        val model = model()
        val farm = CoopSaveFixture.committed(CoopSaveFixture.FOLDER)
        val info = CoopSaveFixture.committed("SaveGameInfo")
        val folder = SaveImportItem.Folder(
            CoopSaveFixture.FOLDER,
            listOf(
                SaveFolderEntry(CoopSaveFixture.FOLDER) { farm.inputStream() },
                SaveFolderEntry("SaveGameInfo") { info.inputStream() },
            ),
        )
        model.handlePicked(Result.success(listOf(folder)))
        capture("save_import_coop_light", model, hasTestTag(SaveImportTags.PLAYERS))
    }

    @Test fun failed_light() {
        val model = model()
        val farm = SaveFixtures.bytes("pc16.farm")
        model.handlePicked(
            Result.success(
                listOf(
                    SaveImportItem.File("pc16.farm.xml") { farm.inputStream() },
                    SaveImportItem.File("other.farm.xml") { farm.inputStream() },
                ),
            ),
        )
        capture("save_import_failed_light", model, hasText("Not a save"))
    }

    private fun capture(name: String, model: SaveImportModel, waitFor: SemanticsMatcher) {
        // The backdrop decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { SaveImportScreen(model, farmName = FARM_LINE) }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(waitFor).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(FARM_LINE, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 20_000L
        const val FARM_LINE = "Unnamed Farm"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
