package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-170: the Children screen over the shipped `Children.json` and `Buildings.json` (iOS
 * `testTheChildrenScreenShowsTheWaitThenTheFourStages`, `VillagerRelationshipTests.swift` at `034ccf35`), and its
 * golden `children_light.png` (decision A4). The screen draws no sprite (planks and cards only), so the golden is
 * exact; `./gradlew recordRoborazziDebug` rewrites it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class ChildrenScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("children-screen-test", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )

    /** Whether the screen is composed; [closeDatabase] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the screen, which cancels its `FriendshipProgress` / `FarmStore` collectors, waits for the UI to settle,
     * then closes the database: closing it under a live collector failed a run with "connection pool has been closed"
     * (the ASV-169 flake, fixed in ASV-170).
     */
    @After
    fun closeDatabase() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        db.close()
    }

    private fun show() {
        runBlocking { db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)) }
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(
                context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
            ),
            sprite = { 0 },
            openItem = {},
        )
        compose.registerIdlingResource(artIdle)
        setScreen {
            StardewTheme(darkTheme = false, language = "en") { ChildrenScreen(deps) }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag(VillagerRelationshipTags.childStage("waiting")).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasContentDescription("Children, Test Farm") and isHeading()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun cardWords(id: String): String =
        compose.onNodeWithTag(VillagerRelationshipTags.childStage(id)).fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].single()

    /** Tall enough that every stage is composed. */
    @Test
    @Config(qualifiers = "w410dp-h2400dp-xhdpi")
    fun theWait_thenTheFourStages_withTheWaitsNeeds() {
        show()
        val stages = runBlocking { VillagerTables(guideData).childStages() }
        val planks = compose.onAllNodes(isHeading()).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }
        assertEquals(listOf("Waiting", "Newborn", "Baby", "Crawler", "Toddler"), planks.filter { it in stages.map { s -> s.name } })
        val waiting = cardWords("waiting")
        assertTrue(waiting, waiting.contains("Needs: 10 hearts with your spouse, married 7 days, the Kids Room upgrade."))
        assertTrue(waiting, waiting.contains("Lasts 14 days."))
        // The last stage's card adds nothing to its summary (no duplicate "last stage").
        val last = stages.last()
        assertEquals("stage4", last.id)
        assertEquals(last.summary, ChildrenText.text(last))
        assertFalse(ChildrenText.text(last).contains("Lasts"))
    }

    @Test
    fun children_light() {
        show()
        compose.onRoot().captureRoboImage("src/test/screenshots/children_light.png")
    }

    private companion object {
        val artIdle = object : androidx.compose.ui.test.IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
