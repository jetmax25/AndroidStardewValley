package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListScreen
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsRoutes
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsSourceHolder
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRootScreen
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRoutes
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentSourceHolder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRoutes
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsSourceHolder
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.reflect.KClass

/**
 * ASV-537 (BACKLOG 13.4.1): on a co-op farm (host + Sam, a real `CoopPlayers` over a [RoomTestDb] store), the Skills,
 * Equipment and Achievements roots drawn for the host, then the viewed player switched to Sam through `CoopPlayers`
 * (the write that lands, DECISIONS A20). The group's holder builds Sam's source and cancels the host's source scope; the
 * root builds a new model on `rememberKeyedScope(source, …)`, so the host's model stops: its source has no collector
 * left, and exactly one model (the new one) collects the new source. Each source counts the collectors of the flow its
 * root model reads (`collectors`). On the old code (the model on the screen's `rememberCoroutineScope()`) the host's
 * model kept collecting until the root left: its source still counted 1 (recorded in the PR).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class CoopRootModelsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("coop-root-models-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private val players = CoopTestPlayers(store, preferences, room.scope())

    /** The group's back-stack entry stand-in: the holder lives here, so the test reads the sources it builds. */
    private val group = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    @After
    fun clear() {
        compose.runOnIdle { group.viewModelStore.clear() }
        preferences.edit().clear().commit()
    }

    private fun deps(groupRoute: String) = ChecklistsDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
        backStackEntry = { route -> if (route == groupRoute) group else null },
    )

    private fun host(root: @Composable () -> Unit) {
        val environment = buildTestShellEnvironment(
            guideData, store, TestShell.composer, MutableStateFlow("Home Farm"), players.coop, players.coop.viewedPlayer(),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { root() } }
        }
    }

    /**
     * Recomposes (the frame a new source asks for), then checks [condition], until it holds or [TIMEOUT] passes; a
     * timeout fails with [state], what was seen last.
     */
    private fun settleUntil(state: () -> String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) {
                compose.waitForIdle()
                condition()
            }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("${timeout.message}; ${state()}", timeout)
        }
    }

    /** The holder the root built in [group] (the factory is never called: the root made it first). */
    private fun <H : ViewModel> holder(key: String, type: KClass<H>): H =
        ViewModelProvider.create(group, ViewModelProvider.NewInstanceFactory())[key, type]

    /**
     * Draws the root for the host, switches the viewed player to Sam, and checks the host's model stopped and exactly
     * one model collects: [source] reads the holder's current source and [collectors] its collector count.
     */
    private fun <S : Any> aPlayerSwitch_cancelsTheOldRootModel(
        source: () -> StateFlow<S?>,
        collectors: (S) -> Int,
    ) {
        settleUntil({ "host source collectors: ${source().value?.let(collectors)}" }) {
            source().value?.let(collectors) == 1
        }
        val hostSource = checkNotNull(source().value)
        assertEquals("the host's root model does not collect", 1, collectors(hostSource))

        players.add(home, SAM)
        players.view(home, SAM)

        val seen = {
            val now = source().value
            "a new source: ${now != null && now !== hostSource}, host source collectors: ${collectors(hostSource)}, " +
                "current source collectors: ${now?.let(collectors)}"
        }
        settleUntil(seen) {
            val now = source().value
            now != null && now !== hostSource && collectors(now) == 1 && collectors(hostSource) == 0
        }
        val samSource = checkNotNull(source().value)
        assertNotSame("the switch built no new source", hostSource, samSource)
        assertEquals("the host's model still collects after the switch", 0, collectors(hostSource))
        assertEquals("not exactly one model collects Sam's source", 1, collectors(samSource))
    }

    @Test
    fun aPlayerSwitch_cancelsTheOldRootModel_skills() {
        val deps = deps(SkillsRoutes.group)
        host { SkillsRootScreen(deps) }
        aPlayerSwitch_cancelsTheOldRootModel(
            source = { holder(SkillsSourceHolder.KEY, SkillsSourceHolder::class).source },
            collectors = { it.collectors.value },
        )
    }

    @Test
    fun aPlayerSwitch_cancelsTheOldRootModel_equipment() {
        val deps = deps(EquipmentRoutes.group)
        host { EquipmentRootScreen(deps) }
        aPlayerSwitch_cancelsTheOldRootModel(
            source = { holder(EquipmentSourceHolder.KEY, EquipmentSourceHolder::class).source },
            collectors = { it.collectors.value },
        )
    }

    @Test
    fun aPlayerSwitch_cancelsTheOldRootModel_achievements() {
        val deps = deps(AchievementsRoutes.group)
        host { AchievementsListScreen(deps, ShellTab.Checklists) }
        aPlayerSwitch_cancelsTheOldRootModel(
            source = { holder(AchievementsSourceHolder.KEY, AchievementsSourceHolder::class).source },
            collectors = { it.collectors.value },
        )
    }

    private companion object {
        const val SAM = "sam"
        const val TIMEOUT = 10_000L
    }
}
