package com.pickledgames.stardewvalleyguide.ui.animals

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.animals.AnimalChore
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.animals.AnimalsDomains
import com.pickledgames.stardewvalleyguide.animals.RosterEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Animals screens' goldens (ASV-467) on the farm "Test" ("Test Farm" on the bar), Summer 5, with a White Chicken
 * named Clucky (petted today), two White Cows and a Cat: today's chores (light and dark: the bar with its farm line,
 * the header, "My animals" over "4 animals", the card "4 chores left today" with "Mark all petted", "Animals kept
 * inside", then the Coop, Barn and Pets planks over their chores, Clucky's Pet ticked), the chores of a farm with no
 * animal (light: "My animals" over "0 animals" and the message row) and My animals (light: "Add animal", then the
 * three planks over their entries). ASV-468 adds the White Chicken's page (light: the bar and the title, the fact card,
 * "Lives in: Coop", the "Products" plank, "Artisan", then Egg and Large Egg over their quality lines), Clucky's page
 * (light: the bar "Clucky", the type on the fact card, "Lives in: Coop", "Edit", "Remove animal", then the products)
 * and the add form (light: "Add animal" with the farm line, the Type menu and the name field on one card, "How many:
 * 1", "Add"). At xhdpi each art goes through `StardewArtScaler`, so the Mac and Linux CI draw
 * the same pixels (LANES rule 4); no threshold. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class AnimalsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("animals-screenshot-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()
    private lateinit var deps: FarmDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        farmId = timed {
            farmStore.createFarm("Test", FarmType.Standard).also { id ->
                farmStore.selectFarm(id)
                farmStore.updateContext(id) { it.copy(day = 5, season = Season.SUMMER, year = 1) }
            }
        }
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** Clucky (petted), two White Cows and a Cat; returns Clucky. */
    private fun seed(): RosterEntry = timed {
        val roster = AnimalRosterStore(farmStore)
        val hen = RosterEntry(HEN_ID, RosterEntry.Kind.ANIMAL, "white-chicken", "Clucky", 1)
        roster.add(farmId, hen)
        roster.add(farmId, RosterEntry(COWS_ID, RosterEntry.Kind.ANIMAL, "white-cow", null, 2))
        roster.add(farmId, RosterEntry(CAT_ID, RosterEntry.Kind.PET, "cat", null, 1))
        farmStore.setCompleted(farmId, AnimalsDomains.ANIMAL_CHORES, AnimalChore.Pet.id(hen.id), true)
        hen
    }

    @Test fun chores_light() = chores("animals_chores_light", dark = false)

    @Test fun chores_dark() = chores("animals_chores_dark", dark = true)

    @Test fun chores_empty_light() {
        show(dark = false) { AnimalChoresScreen(deps, ShellTab.Farm) }
        waitForTag(AnimalChoresMetric.NONE_TAG)
        capture("animals_chores_empty_light")
    }

    @Test fun roster_light() {
        seed()
        show(dark = false) { AnimalRosterScreen(deps, ShellTab.Farm) }
        waitForTag(AnimalRosterMetric.entryTag(CAT_ID))
        capture("animals_roster_light")
    }

    @Test fun page_chicken_light() {
        show(dark = false) { AnimalPageScreen(deps, ShellTab.Farm, "white-chicken") }
        waitForTag(AnimalPageMetric.ARTISAN_TAG)
        capture("animal_page_chicken_light")
    }

    @Test fun page_entry_light() {
        val hen = seed()
        show(dark = false) { AnimalEntryPageScreen(deps, ShellTab.Farm, hen.id) }
        waitForTag(AnimalPageMetric.REMOVE_TAG)
        waitForTag(AnimalPageMetric.ARTISAN_TAG)
        capture("animal_page_entry_light")
    }

    @Test fun editor_light() {
        show(dark = false) { AnimalEditorScreen(deps, ShellTab.Farm, entryId = null) }
        waitForTag(AnimalEditorMetric.SAVE_TAG)
        capture("animal_editor_light")
    }

    private fun chores(name: String, dark: Boolean) {
        val hen = seed()
        show(dark) { AnimalChoresScreen(deps, ShellTab.Farm) }
        // Clucky's Pet drawn ticked and the Cat's drawn: the farm has been read.
        waitForTag(AnimalChoresMetric.choreTag(AnimalChore.Pet.id(hen.id)), selected = true)
        waitForTag(AnimalChoresMetric.choreTag(AnimalChore.Pet.id(CAT_ID)))
        capture(name)
    }

    private fun waitForTag(tag: String, selected: Boolean? = null) {
        val matcher = SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag).let { byTag ->
            if (selected == null) byTag else byTag and SemanticsMatcher.expectValue(SemanticsProperties.Selected, selected)
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun show(dark: Boolean, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = ShellEnvironment(guideData, farmStore, FeedbackComposer(NoMail), farmName = MutableStateFlow("Test Farm"))
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) { content() }
            }
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        // Fixed ids: the order added decides the order drawn, never the id; fixed so a failure names the same rows.
        const val HEN_ID = "00000000-0000-4000-8000-000000000001"
        const val COWS_ID = "00000000-0000-4000-8000-000000000002"
        const val CAT_ID = "00000000-0000-4000-8000-000000000003"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
