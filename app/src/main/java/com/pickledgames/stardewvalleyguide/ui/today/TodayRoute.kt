package com.pickledgames.stardewvalleyguide.ui.today

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StandardRecord
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.goals.GoalCheckOff
import com.pickledgames.stardewvalleyguide.goals.GoalKind
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.notes.TodoToggle
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayCheckOff
import com.pickledgames.stardewvalleyguide.today.TodayDay
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.notes.NotesRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

/**
 * The Today tab's root (ASV-136): [TodayScreen] over a [TodayViewModel] built from the
 * [LocalShellEnvironment] ([todayDependencies]), its rows pushing on the Today tab through
 * [navigator], and its bar's farm line from the shell's farm name ([rememberShellFarmName], ASV-346) until the view
 * model has its own. iOS: `AppShellCoordinator.makeTodayScreen(on:)` (`AppShellCoordinator.swift:627-680`
 * at `034ccf35`).
 *
 * The view model lives in the Today root's back stack entry, so it outlives an activity re-creation
 * while the shell's navigator does not: its `open` callbacks read the current navigator from a
 * holder in the same entry ([TodayNavigatorHolder]), never the one it was built with.
 */
@Composable
fun TodayRoute(navigator: ShellNavigator, modifier: Modifier = Modifier) {
    val environment = LocalShellEnvironment.current
    val context = LocalContext.current.applicationContext
    val holder = viewModel(key = "today/navigator") { TodayNavigatorHolder() }
    // Cleared when the route leaves, so the holder, which outlives an activity re-creation, never keeps the old
    // activity's navigator (and through it the old activity) alive after a rotation.
    DisposableEffect(holder, navigator) {
        holder.navigator = navigator
        onDispose { if (holder.navigator === navigator) holder.navigator = null }
    }
    val viewModel = viewModel(key = "today") {
        val player = ChecklistPlayer(environment.coop)
        TodayViewModel(
            todayDependencies(
                store = environment.farmStore,
                guideData = environment.guideData,
                sliderPreferences = todayPreferences(context),
                // ASV-411, ASV-496: the current farm's own viewed player (`CoopPlayers.viewedPlayer(farmId)`), which
                // outlives an activity re-creation as the view model does; never the shell's flow.
                viewedPlayer = player.viewed(environment.farmStore),
                player = player,
                isPro = ProEntitlement.get(context).isPro,
                navigator = { holder.navigator },
            ),
        )
    }
    TodayScreen(
        viewModel,
        modifier,
        sprite = rememberTodaySprite(environment.guideData),
        farmName = rememberShellFarmName(),
        coop = rememberCoopChrome(CoopScreen.TODAY),
    )
}

/**
 * Where the Today route's navigator is kept, beside the view model, so its callbacks follow a re-created shell (ASV-136).
 * The viewed player needs no holder: the view model reads the farm's own flow (ASV-496).
 */
internal class TodayNavigatorHolder : ViewModel() {
    @Volatile
    var navigator: ShellNavigator? = null
}

/** Today's own preferences file: the slider's time ([TodayViewModel.SLIDER_TIME_KEY]), device-wide as on iOS. */
fun todayPreferences(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(TODAY_PREFERENCES, Context.MODE_PRIVATE)

/** The [todayPreferences] file's name. New in ASV-136; persisted: never change it. */
const val TODAY_PREFERENCES: String = "today"

/**
 * The real [TodayDependencies] (iOS `makeTodayScreen`'s `TodayFeatureDependencies`):
 *
 * - [TodayDependencies.farm] is [FarmStore.currentFarm]; Next day is [FarmStore.advanceDay], run
 *   [NonCancellable] so leaving Today mid-way never clears the dailies without writing the date.
 * - [TodayDependencies.loadDay] is [loadTodayDay]: the stored farm read inside the load, so it never
 *   races the view model's own farm collector; its per-player rows are the [viewedPlayer]'s (ASV-411), so a co-op
 *   switch re-reads the day as the new player. To-dos and forage boxes are shared; only a goal item's box can write a
 *   per-player row.
 * - Each day load takes [isPro]'s value at that moment: without Pro there are no goal items.
 * - A goal item's box is [GoalCheckOff] on the stored current farm, for the [player] viewed at write time (A20); it
 *   only ever ticks.
 * - A forage box is the item's Community Center record ([CommunityCenterSlots.forageRecord], iOS
 *   `forageCheckOff`); a reload reads the records once for every row.
 * - A to-do's box is [toggleCurrentFarmTodo] (iOS `toggleTodo` → `todoStore.toggleDone`), the one check-off; what
 *   the tap did ([TodoToggle], decided inside the store's lock) goes to [onTodoToggled], the check-off feedback's hook
 *   (iOS's host hears it from the `setCompleted` the tap writes; Android has no sound or review signal yet, so the shell
 *   passes none). Goal items have no store yet (S8): their boxes write nothing.
 * - Rows push on the Today tab: villagers and their schedules on the villager routes, items on the
 *   item detail, Fishing on the Fishing list `tab/Today/fishing` (ASV-217, as iOS pushes Fishing on
 *   the Today stack); Crops on the Crops list `tab/Today/crops` and a to-do on its editor `tab/Today/todo/{id}`
 *   (ASV-400, iOS `openCrops` / `openTodo` → `pushTodoEditor`); a festival on its page `tab/Today/festival/{id}`
 *   (ASV-500, iOS `openFestival` pushes the festival's detail on the Today stack). [navigator] is read at each tap;
 *   null opens nothing.
 */
fun todayDependencies(
    store: FarmStore,
    guideData: GuideData,
    sliderPreferences: SharedPreferences,
    onTodoToggled: (TodoToggle) -> Unit = {},
    viewedPlayer: Flow<String> = flowOf(ProgressScope.HOST),
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    isPro: Flow<Boolean> = flowOf(false),
    navigator: () -> ShellNavigator?,
): TodayDependencies {
    val slots = CommunityCenterSlots(store, guideData)
    val tab = ShellTab.Today
    fun open(action: ShellNavigator.() -> Unit) {
        navigator()?.action()
    }
    fun checkOff(farm: StoredFarm, record: StandardRecord) =
        TodayCheckOff(isDone = record.completed) { slots.toggle(farm, record.key, from = record.completed) }
    return TodayDependencies(
        farm = store.currentFarm(),
        guideData = guideData,
        advanceDay = { farmId -> withContext(NonCancellable) { store.advanceDay(farmId) } },
        loadDay = { date, playerId -> loadTodayDay(store, guideData, date, playerId, isPro.first(), player) },
        sliderPreferences = sliderPreferences,
        forageCheckOff = { farm, id -> slots.forageRecord(farm, id).first()?.let { checkOff(farm, it) } },
        forageCheckOffs = { farm, ids ->
            val records = slots.standardRecords(farm).first()
            ids.associateWith { id -> CommunityCenterSlots.forageRecordIn(records, id)?.let { checkOff(farm, it) } }
        },
        // The box Notes & To-dos draws: TodoStore.toggleDone, so it is the one check-off (iOS `toggleTodo`).
        toggleTodo = { id -> onTodoToggled(toggleCurrentFarmTodo(store, id)) },
        isTodoDone = { id -> isCurrentFarmTodoDone(store, id) },
        toggleGoalItem = { goalKind, id ->
            // Not cancellable from the tap on: the farm read before the check-off must not drop it either (A13).
            withContext(NonCancellable) {
                val farm = store.currentFarm().first()
                val kind = GoalKind.fromRaw(goalKind)
                if (farm != null && kind != null) GoalCheckOff(store, guideData, player)(farm, kind, id)
            }
        },
        openVillager = { name -> open { openVillager(tab, name) } },
        openCrops = { open { push(CropsRoutes.crops(tab)) } },
        openFishing = { open { push(FishingRoutes.list(tab)) } },
        openItem = { id -> open { openItem(tab, id) } },
        openTodo = { id -> open { push(NotesRoutes.todo(tab, id)) } },
        openFestival = { id -> open { push(CalendarRoutes.festival(tab, id)) } },
        openSchedule = { _, name -> open { openVillagerSchedule(tab, name) } },
        viewedPlayer = viewedPlayer,
        isPro = isPro,
        changes = store.currentFarmChanges(),
    )
}

/** Whether to-do [id] of the stored current farm reads done today; false with no farm or no such to-do. */
private suspend fun isCurrentFarmTodoDone(store: FarmStore, id: String): Boolean {
    val farm = store.currentFarm().first() ?: return false
    val todos = TodoStore(store, farm.id, today = { NotesSource.dayOf(farm) })
    return todos.task(id)?.state(NotesSource.dayOf(farm))?.isOpen == false
}

/**
 * The box tap of to-do [id] on the stored current farm (iOS `todoStore.toggleDone`): the farm and its day are read at
 * the tap, and [TodoStore.toggleDone] decides tick or untick from its own read inside the farm's lock, never from the
 * row Today drew. [TodoToggle.NONE] with no farm.
 */
suspend fun toggleCurrentFarmTodo(store: FarmStore, id: String): TodoToggle {
    val farmId = store.currentFarm().first()?.id ?: return TodoToggle.NONE
    val todos = TodoStore(store, farmId, today = { NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmId }) })
    return todos.toggleDone(id)
}

/**
 * [date]'s day on the stored current farm (iOS `loadTodayDay(on:)`): a [FarmTodayDataSource] over the
 * farm read here, its per-player rows [playerId]'s (the viewed player, ASV-411), its stores read once and the day built
 * off the main thread. Goal items need [isPro] and read [player]'s viewed player's progress. With no farm, a day with nothing in it.
 */
suspend fun loadTodayDay(
    store: FarmStore,
    guideData: GuideData,
    date: FarmDate,
    playerId: String = ProgressScope.HOST,
    isPro: Boolean = false,
    player: ChecklistPlayer = ChecklistPlayer.HOST,
): TodayDay {
    val farm = store.currentFarm().first() ?: return TodayDay(date, FarmTodayDataSource.EMPTY_INPUTS)
    return FarmTodayDataSource(store, guideData, farm, playerId = playerId, isPro = isPro, player = player).day(date)
}

/**
 * The host's [TodaySprite] through [ItemSprite.of] (iOS `ItemSpriteLookup.sprite(id:name:)`): an item's
 * `Items.json` `spriteKey` ([graph]; null, the blank frame, when the item has none or the graph is not
 * read), and for a row with no item id (a villager's face) the name itself. `SpriteResolver` turns
 * either into the exported drawable.
 */
fun todayItemSprite(graph: ItemGraph?): TodaySprite = { id, name -> ItemSprite.of(graph, id, name) }

/** [todayItemSprite] over [guideData]'s item graph, read once off the main thread. */
@Composable
fun rememberTodaySprite(guideData: GuideData): TodaySprite {
    val graph by produceState<ItemGraph?>(null, guideData) {
        value = try {
            guideData.itemGraph()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    return remember(graph) { todayItemSprite(graph) }
}
