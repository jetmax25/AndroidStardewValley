package com.pickledgames.stardewvalleyguide.ui.island

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Ginger Island screens' goldens (ASV-586): `island_root_{light,dark}` is the root over the bundled tables on a
 * fresh farm "Test" with Ginger Island on (no banner), nothing found: the bar with the farm line, the search, the
 * "Group by" pills, the counter card, the four header rows and the first planks. ASV-587 adds `island_parrot_unlocks_*`
 * (the counter card, the pinned "Next" unlock and the "Unlocks" plank), `island_field_office_*` (the rewards card and a
 * plank with its progress over each collection's slots) and `island_journal_scraps_*` (the numbered scraps), each over
 * the bundled tables on the same farm, nothing found. ASV-588 adds `island_trader_*` (the three planks: the first trade
 * and Want 1 with their card, the first taken item at 0 held, and every trade with its availability), same tables, farm
 * and day.
 * Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class IslandScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val farmStore = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("island-screenshot-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private lateinit var deps: ExploreDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ExploreDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
        room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, gingerIslandUnlocked = true))
    }

    @Test fun root_light() = capture("island_root_light", dark = false) { IslandRootScreen(deps, ShellTab.Explore) }

    @Test fun root_dark() = capture("island_root_dark", dark = true) { IslandRootScreen(deps, ShellTab.Explore) }

    @Test fun parrotUnlocks_light() = capture("island_parrot_unlocks_light", dark = false, ready = aRowWithTag("island.unlock.")) {
        ParrotUnlocksScreen(deps, ShellTab.Explore)
    }

    @Test fun parrotUnlocks_dark() = capture("island_parrot_unlocks_dark", dark = true, ready = aRowWithTag("island.unlock.")) {
        ParrotUnlocksScreen(deps, ShellTab.Explore)
    }

    @Test fun fieldOffice_light() = capture("island_field_office_light", dark = false, ready = aRowWithTag("island.fieldOffice.large")) {
        FieldOfficeScreen(deps, ShellTab.Explore)
    }

    @Test fun fieldOffice_dark() = capture("island_field_office_dark", dark = true, ready = aRowWithTag("island.fieldOffice.large")) {
        FieldOfficeScreen(deps, ShellTab.Explore)
    }

    @Test fun journalScraps_light() = capture("island_journal_scraps_light", dark = false, ready = aRowWithTag("island.scrap.")) {
        JournalScrapsScreen(deps, ShellTab.Explore)
    }

    @Test fun journalScraps_dark() = capture("island_journal_scraps_dark", dark = true, ready = aRowWithTag("island.scrap.")) {
        JournalScrapsScreen(deps, ShellTab.Explore)
    }

    @Test fun trader_light() = capture("island_trader_light", dark = false, ready = aRowWithTag("island.trader.row.")) {
        IslandTraderScreen(deps, ShellTab.Explore)
    }

    @Test fun trader_dark() = capture("island_trader_dark", dark = true, ready = aRowWithTag("island.trader.row.")) {
        IslandTraderScreen(deps, ShellTab.Explore)
    }

    private fun capture(name: String, dark: Boolean, ready: SemanticsMatcher = aWalnutRow, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { content() }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(ready).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Any walnut row: the shot waits until the first plank's rows are drawn. */
        val aWalnutRow = SemanticsMatcher("a walnut row") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(walnutRowTag("")) == true
        }

        /** Any node tagged with [prefix]: the shot waits until the page's first rows are drawn. */
        fun aRowWithTag(prefix: String) = SemanticsMatcher("a row tagged $prefix") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
        }

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
