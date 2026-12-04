package com.pickledgames.stardewvalleyguide.ui.equipment

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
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
 * The Equipment screens' goldens (ASV-315, decision A4) on farm "Test" with nothing owned: the root light, the Weapons
 * list light and dark, Galaxy Sword's page light (Owned, Stats, Where to find) and Official Cap's page light (Owned, the
 * "Achievement" plank's "Reward for: Ol' Mariner", Where to find, no Stats). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class EquipmentScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("equipment-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    @Test fun root_light() = capture("equipment_root_light", dark = false, waitFor = Wait.Label("Weapons, 0 / 62 owned")) {
        EquipmentRootScreen(deps)
    }

    @Test fun weapons_light() = capture("equipment_weapons_light", dark = false, waitFor = Wait.Label(WEAPONS_PLANK)) {
        EquipmentListScreen(deps, EquipmentCollection.WEAPONS)
    }

    @Test fun weapons_dark() = capture("equipment_weapons_dark", dark = true, waitFor = Wait.Label(WEAPONS_PLANK)) {
        EquipmentListScreen(deps, EquipmentCollection.WEAPONS)
    }

    @Test fun page_weapon_light() = capture("equipment_page_weapon_light", dark = false, waitFor = Wait.Tag(EquipmentPageTags.STATS)) {
        EquipmentPageScreen(deps, ShellTab.Checklists, EquipmentPageTarget.Item("(W)4"))
    }

    @Test fun page_hat_light() = capture(
        "equipment_page_hat_light",
        dark = false,
        waitFor = Wait.Tag(EquipmentPageTags.reward("ol-mariner")),
    ) {
        EquipmentPageScreen(deps, ShellTab.Checklists, EquipmentPageTarget.Row("official-cap"))
    }

    private sealed interface Wait {
        data class Label(val text: String) : Wait

        data class Tag(val tag: String) : Wait
    }

    private fun capture(name: String, dark: Boolean, waitFor: Wait, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { content() }
            }
        }
        compose.waitUntil(TIMEOUT) {
            val matcher = when (waitFor) {
                is Wait.Label -> hasContentDescription(waitFor.text)
                is Wait.Tag -> hasTestTag(waitFor.tag)
            }
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val WEAPONS_PLANK = "Weapons, 0 of 62"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
