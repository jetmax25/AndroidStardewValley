package com.pickledgames.stardewvalleyguide.today

import android.os.Looper
import android.util.Log
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngine
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.crops.PlantingHarvests
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.OpenBundleSlot
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.goals.GoalData
import com.pickledgames.stardewvalleyguide.goals.GoalPlanner
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.goals.todayGoalPlans
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleRow
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleVariant
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.notes.TodoRecord
import com.pickledgames.stardewvalleyguide.notes.TodoRules
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.quests.SpecialOrderCountdown
import com.pickledgames.stardewvalleyguide.quests.specialOrderRows
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleFilters
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * [TodayDataSource] over [farm]'s stores and the bundled tables: a port of iOS `AppShellTodayDataSource` at `034ccf35`
 * (`Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift`) with the coordinator helpers it reads
 * (`AppShellCoordinator.swift`: `availableVillagers`, `openBundleSlots`, `farmContext(on:)`, `scheduleProgress`,
 * `scheduleVariant(on:)`). Read-only: nothing here writes a store.
 *
 * - Calendar sections are [CalendarEngine]'s rows for the day. The cart is in town on its own rows and on the days it
 *   comes to a festival: the Night Market (its own row) and the Desert Festival ([DESERT_FESTIVAL_ID]). Birthdays and
 *   Krobus are not Today's calendar rows.
 * - Where is everyone: every villager [FriendshipRules.isAvailable] keeps on the day, in table order, with the variant
 *   [ScheduleResolver] picks on the Schedule screen's sunny-day defaults ([ScheduleFilters.default] for the farm moved
 *   to the day) plus `married` for the farm's spouse. None is dropped: before the first entry, or with no schedule,
 *   the location is null ("Not out yet").
 * - Hearts are [FriendshipProgress.storedHearts]; heart events seen are [HeartEventProgress.seenIds] (the resolver's
 *   string ids are the decimal event ids).
 * - Crops ready are the [PlantingsStore] plantings whose crop is in `Crops.json` (by item id) and
 *   [PlantingHarvests.isReady] on the day (iOS `harvests(on:)`); an unknown crop or unreadable date is skipped.
 * - Special orders under way are every special order row with a due day in [QuestsProgress.dueDays], in the loader's
 *   order (`specialOrderRows`: by board, then `inGameOrder`).
 * - To-dos are the [TodoStore] to-dos that read open on the day, ranked ([openTodoEntries]); the farm's own day is the
 *   store's today.
 * - Goal: today, only with [isPro] and a goal: each stored goal's [GoalPlanner.todayItems] of its plan for the day,
 *   goals oldest first ([todayGoalPlans], the Goal Planner screen's loop without milestones), read and planned on [buildDispatcher].
 *   Without Pro, or with no goal, no requirement is read.
 * - [day] reads the stores once ([gather], suspend), then [build]s the day on [buildDispatcher] (default
 *   [Dispatchers.Default]): seasons, "where is everyone" at all 121 slider times, the aggregator's rules.
 *
 * Errors: a failing read gives that answer's empty value (logged), never an exception; cancellation is rethrown.
 *
 * Co-op (ASV-411, iOS `AppShellCoop.swift` `.today`): the per-player reads (gift stamps, the spouse, hearts, heart
 * events seen) are [playerId]'s, the viewed player's when the day was loaded; Today re-loads on a switch. The goals'
 * per-player domains are read for [player]'s viewed player when the goals are gathered (A20). The shared
 * ones (bundles, special orders, plantings, to-dos) read the farm's.
 */
class FarmTodayDataSource(
        private val store: FarmStore,
        private val guideData: GuideData,
        /** The farm read; its context (route, island, Remixed Bundles, spouse's farm) is the one passed in. */
        private val farm: StoredFarm,
        private val buildDispatcher: CoroutineDispatcher = Dispatchers.Default,
        /** Whose per-player rows are read: the viewed player's `playerId` ([ProgressScope.HOST] is the host). */
        private val playerId: String = ProgressScope.HOST,
        /** Whether the user has Pro (iOS `proEntitlement.isPro`): without it there are no goal items. */
        private val isPro: Boolean = false,
        /** Whose progress the goals' requirements are read from. */
        private val player: ChecklistPlayer = ChecklistPlayer.HOST,
        /** A test's: hears whether a goal's plan was built on the main thread. */
        private val goalProbe: ((onMainThread: Boolean) -> Unit)? = null,
) : TodayDataSource {

    private val friendship = FriendshipProgress.readOnly(store, farm.id, playerId)
    private val heartEvents = HeartEventProgress.readOnly(store, farm.id, playerId)
    private val slots = CommunityCenterSlots(store, guideData)
    private val quests = QuestsProgress(store, farm.id, playerId)
    private val plantings = PlantingsStore(store)

    private val engineLock = Mutex()
    private var builtEngine: CalendarEngine? = null

    /** The calendar engine, built once from the tables (iOS `todayCalendarEngine`). */
    private suspend fun engine(): CalendarEngine = engineLock.withLock {
        builtEngine ?: CalendarEngine.from(guideData).also { builtEngine = it }
    }

    private val catalogLock = Mutex()
    private var builtCatalog: FarmCalcCatalog? = null

    /** FarmCalc's tables, read once (iOS `farmCalcCatalog`). */
    private suspend fun catalog(): FarmCalcCatalog = catalogLock.withLock {
        builtCatalog ?: FarmCalcCatalog.load(guideData).also { builtCatalog = it }
    }

    // The day (iOS `gather` + `build`)

    /** [date]'s day: the stores read once, then built on [buildDispatcher]. [probe] hears whether the build ran on the main thread. */
    suspend fun day(date: FarmDate, probe: ((onMainThread: Boolean) -> Unit)? = null): TodayDay {
        val gathered = gather(date)
        return withContext(buildDispatcher) { build(gathered, date, probe) }
    }

    /** What [build] reads, as plain values. iOS `AppShellTodayDataSource.Gathered`. */
    data class Gathered(
            val island: Boolean,
            val villagers: List<Villager>,
            val giftable: Set<String>,
            val calendar: TodayCalendarDay,
            val cartCount: Int,
            val scheduled: List<Scheduled>,
            val bundleSlots: List<OpenBundleSlot>,
            val harvests: List<TodayHarvest>,
            val orders: List<TodaySpecialOrder>,
            val todos: List<TodayTodo>,
            val goalItems: List<TodayGoalItem>,
    ) {
        data class Villager(val id: String, val name: String, val birthday: Birthday?, val lovedGifts: List<ItemRow>)

        /** A villager around on the day and the variant that applies (null: no schedule). */
        data class Scheduled(val id: String, val name: String, val variant: ScheduleVariant?)
    }

    /** The stores and tables for [date], each read once: everything but the per-item season work and per-time lookups. */
    suspend fun gather(date: FarmDate): Gathered {
        val island = gingerIslandUnlocked()
        val rows = villagerRows()
        val graph = safely("item graph", null) { guideData.itemGraph() }
        val villagers = rows.map { Gathered.Villager(it.id, it.name, it.birthday, graph?.lovedGiftItems(it.id).orEmpty()) }
        val giftable = villagers
                .filter { TodayAggregator.isBirthdayAndAround(it.id, it.birthday, date, island) }
                .filter { canGift(it.id, date) }
                .mapTo(HashSet()) { it.id }
        val bundleSlots = openBundleSlots()
        return Gathered(
                island = island,
                villagers = villagers,
                giftable = giftable,
                calendar = calendar(date),
                cartCount = bundleSlots.count { it.travelingMerchant },
                scheduled = scheduledVillagers(date, rows, island),
                bundleSlots = bundleSlots,
                harvests = harvests(date),
                orders = activeSpecialOrders(date),
                todos = todos(date),
                goalItems = goalItems(date),
        )
    }

    // TodayDataSource

    override suspend fun gingerIslandUnlocked(): Boolean = farm.context.gingerIslandUnlocked

    override suspend fun villagers(): List<TodayVillager> {
        val graph = safely("item graph", null) { guideData.itemGraph() } ?: return villagerRows().map {
            TodayVillager(it.id, it.name, it.birthday, emptyList())
        }
        return villagerRows().map { villager ->
            TodayVillager(villager.id, villager.name, villager.birthday, graph.lovedGiftItems(villager.id).map(::gift))
        }
    }

    /** [FriendshipRules.canGiftToday] over the farm's gift stamps and spouse; false for an unknown villager or a failed read. */
    override suspend fun canGift(villagerId: String, day: FarmDate): Boolean = safely("canGift $villagerId", false) {
        val villager = villagerRows().firstOrNull { it.id == villagerId } ?: return@safely false
        val today = day.absoluteDay
        FriendshipRules.canGiftToday(
                stamps = friendship.giftStamps(villagerId).first(),
                today = today,
                isBirthday = FriendshipRules.isBirthday(villager.birthday, today),
                isPartner = friendship.spouseId().first() == villagerId,
        )
    }

    override suspend fun calendar(day: FarmDate): TodayCalendarDay = safely("calendar", TodayCalendarDay.EMPTY) {
        val calendarDay = engine().day(day.season, day.day, day.year)
        val festivalNames = guideData.festivals().rows.associate { it.id to it.name }
        // A failed item graph blanks only the Queen of Sauce recipe's name; the rest of the day stays.
        val graph = safely("item graph", null) { guideData.itemGraph() }
        val festivals = mutableListOf<TodayFestival>()
        val shops = mutableListOf<String>()
        var cart = false
        val queen = mutableListOf<TodayQueenOfSauce>()
        var bookseller = false
        for (entry in calendarDay.entries) {
            when (entry) {
                is CalendarEntry.Festival -> {
                    festivals += TodayFestival(entry.festivalId, festivalNames[entry.festivalId] ?: entry.festivalId)
                    if (entry.festivalId == DESERT_FESTIVAL_ID) cart = true
                }
                is CalendarEntry.ShopClosure -> shops += entry.shopName
                CalendarEntry.TravelingCart, CalendarEntry.NightMarket -> cart = true
                is CalendarEntry.QueenOfSauce -> {
                    val recipe = entry.recipeItemId?.let { id -> graph?.item(id)?.let { TodayItemRef(id, it.name) } }
                    queen += TodayQueenOfSauce(recipe, entry.isRerun)
                }
                CalendarEntry.Bookseller -> bookseller = true
                is CalendarEntry.Birthday, CalendarEntry.KrobusSpecial -> Unit
                // ASV-505: the engine never makes a to-do entry (only the Calendar's model adds one); this branch only
                // keeps the `when` exhaustive.
                is CalendarEntry.Todo -> Unit
            }
        }
        TodayCalendarDay(festivals, shops, cart, queen, bookseller)
    }

    override suspend fun stillNeededCartItemCount(): Int = openBundleSlots().count { it.travelingMerchant }

    override suspend fun villagerLocations(day: FarmDate, time: Int): List<TodayVillagerLocation> =
            locations(scheduledVillagers(day, villagerRows(), gingerIslandUnlocked()), time)

    override suspend fun openBundleItems(): List<TodayBundleItemSource> = openBundleSlots().map(::bundleSource)

    /**
     * Every planting with something to pick on [day], in the plantings' order (iOS `harvests(on:)`). A planting of a
     * crop not in `Crops.json`, or with no harvest, is skipped; a failed read blanks only this section.
     */
    override suspend fun harvests(day: FarmDate): List<TodayHarvest> = safely("harvests", emptyList()) {
        val stored = plantings.plantings(farm.id).first()
        if (stored.isEmpty()) return@safely emptyList()
        val harvested = plantings.harvestedIds(farm.id).first()
        val crops = guideData.crops().rows
        val catalog = catalog()
        stored.mapNotNull { planting ->
            val crop = crops.firstOrNull { it.itemId == planting.cropItemId } ?: return@mapNotNull null
            val schedule = PlantingHarvests.of(crop, planting, catalog) ?: return@mapNotNull null
            if (!schedule.isReady(day, isHarvested = planting.id in harvested)) return@mapNotNull null
            TodayHarvest(planting.id, TodayItemRef(crop.itemId, crop.name), planting.quantity)
        }
    }

    /**
     * Every special order with a due day stored on the farm, in [specialOrderRows]' order (the town board's, then
     * Mr. Qi's, each by `inGameOrder`; iOS `activeSpecialOrders(on:)`).
     * Expired ones are kept here; the aggregator drops them. A failed table or store read gives none.
     */
    override suspend fun activeSpecialOrders(day: FarmDate): List<TodaySpecialOrder> = safely("special orders", emptyList()) {
        val dueDays = quests.dueDays().first()
        if (dueDays.isEmpty()) return@safely emptyList()
        guideData.specialOrderRows().mapNotNull { order ->
            val due = dueDays[order.id] ?: return@mapNotNull null
            TodaySpecialOrder(order.id, order.name, due, SpecialOrderCountdown.daysLeft(due, day))
        }
    }

    /**
     * The farm's open to-dos as they read on [day] (iOS `todos(on:)` over `AppShellCoordinator.openTodoEntries`): overdue
     * first, then due that day, then the rest, each in the store's order (oldest first). A to-do's `linkedItem` is set
     * only when its link is an item of the graph (a `bundle:` or `quest:` link, or a failed graph read, gives none). The
     * aggregator keeps the overdue and due ones. A failed read blanks only this section.
     */
    override suspend fun todos(day: FarmDate): List<TodayTodo> = safely("to-dos", emptyList()) {
        val current = FarmDate.of(farm.context).absoluteDay
        val records = TodoStore(store, farm.id, today = { current }).all()
        if (records.isEmpty()) return@safely emptyList()
        val graph = safely("item graph", null) { guideData.itemGraph() }
        openTodoEntries(records, day.absoluteDay, current) { id -> graph?.item(id)?.let { TodayItemRef(it.id, it.name) } }
    }

    /**
     * The farm's goal items for [day]'s season (iOS `goalItems(on:)`, `AppShellTodayDataSource.swift:155-195`); none
     * without Pro. A failed read blanks only this section.
     */
    override suspend fun goalItems(day: FarmDate): List<TodayGoalItem> = safely("goal items", emptyList()) {
        if (!isPro) return@safely emptyList()
        withContext(buildDispatcher) {
            val plans = todayGoalPlans(GoalStore(store, farm.id), GoalData(store, guideData, farm, player), day) {
                goalProbe?.invoke(Looper.myLooper() == Looper.getMainLooper())
            }
            plans.flatMap { plan ->
                GoalPlanner.todayItems(plan, day).map { item ->
                    TodayGoalItem(
                            goalKind = plan.goal.kind.raw,
                            goalTitle = plan.goal.kind.title,
                            id = item.id,
                            title = item.title,
                            group = item.groupText,
                            item = item.itemId?.let { TodayItemRef(it, item.title) },
                    )
                }
            }
        }
    }

    // Reads

    private suspend fun villagerRows(): List<VillagerRow> = safely("villagers", emptyList()) { guideData.villagers().rows }

    private suspend fun openBundleSlots(): List<OpenBundleSlot> =
            safely("bundle slots", emptyList()) { slots.openBundleSlots(farm).first() }

    /**
     * Every villager around on [day] (iOS `availableVillagers(on:)`), with the variant iOS `scheduleVariant(on:)` picks:
     * the Schedule screen's defaults for the farm moved to [day], plus `married` for the farm's spouse.
     */
    private suspend fun scheduledVillagers(day: FarmDate, rows: List<VillagerRow>, island: Boolean): List<Gathered.Scheduled> {
        val around = rows.filter { FriendshipRules.isAvailable(it.id, day.absoluteDay, island) }
        val resolver = safely("schedules", null) { scheduleResolver() }
        val spouse = safely("spouse", null) { friendship.spouseId().first() }
        val base = ScheduleFilters.default(farmContext(day)).context
        return around.map { villager ->
            val context = if (spouse == villager.id) base.copy(flags = base.flags + ScheduleFlag.MARRIED) else base
            Gathered.Scheduled(villager.id, villager.name, resolver?.variant(villager.id, context))
        }
    }

    /**
     * The resolver over every schedule, with the farm's hearts and seen heart events read once (iOS
     * `scheduleProgress` + `scheduleResolver`). Only the villagers some condition names have their hearts read.
     * A failed hearts read answers no hearts (`{ null }`) and a failed events-seen read no event seen (`{ false }`),
     * so the schedules still resolve; only a failed schedules table drops the resolver.
     */
    private suspend fun scheduleResolver(): ScheduleResolver {
        val schedules: List<ScheduleRow> = VillagerTables(guideData).schedules()
        val named = schedules.flatMap { row -> row.variants.flatMap { v -> v.condition.hearts.map { it.villagerId } } }.toSet()
        val hearts = safely("hearts", null) { named.associateWith { friendship.storedHearts(it).first() } }
        val seen = safely("heart events seen", null) { heartEvents.seenIds().first() }
        return ScheduleResolver(
                schedules,
                hearts = { hearts?.get(it) },
                eventSeen = { id -> seen != null && id.toIntOrNull()?.let { it in seen } ?: false },
        )
    }

    /** The farm's context moved to [date], its other facts kept (iOS `farmContext(on:)`). */
    private fun farmContext(date: FarmDate): FarmContext =
            farm.context.copy(season = date.season, day = date.day, year = date.year)

    /** [block]'s answer, or [fallback] when it fails; cancellation is rethrown. */
    private suspend inline fun <T> safely(what: String, fallback: T, crossinline block: suspend () -> T): T =
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure(what, e)
                fallback
            }

    companion object {
        /** The Desert Festival's `Festivals.json` id: the cart comes to it. */
        const val DESERT_FESTIVAL_ID = "desert-festival"

        private const val TAG = "FarmTodayDataSource"

        /**
         * The day from [gathered]: seasons, "where is everyone" at every slider step, the aggregator's inputs. Pure, so
         * it runs on any thread; [probe] hears whether it ran on the main thread (a test's).
         */
        fun build(gathered: Gathered, date: FarmDate, probe: ((onMainThread: Boolean) -> Unit)? = null): TodayDay {
            probe?.invoke(Looper.myLooper() == Looper.getMainLooper())
            val villagers = gathered.villagers.map { villager ->
                TodayVillager(villager.id, villager.name, villager.birthday, villager.lovedGifts.map(::gift))
            }
            val locations = LinkedHashMap<Int, List<TodayVillagerLocation>>()
            for (time in TodayAggregator.sliderTimes) locations[time] = locations(gathered.scheduled, time)
            val inputs = TodayDayInputs(
                    gingerIslandUnlocked = gathered.island,
                    villagers = villagers,
                    giftable = gathered.giftable,
                    calendar = gathered.calendar,
                    stillNeededCartItemCount = gathered.cartCount,
                    locationsByTime = locations,
                    openBundleItems = gathered.bundleSlots.map(::bundleSource),
                    harvests = gathered.harvests,
                    specialOrders = gathered.orders,
                    todos = gathered.todos,
                    goalItems = gathered.goalItems,
            )
            return TodayDay(date, inputs)
        }

        /** A day with nothing in it. iOS `emptyInputs`. */
        val EMPTY_INPUTS = TodayDayInputs(
                gingerIslandUnlocked = false, villagers = emptyList(), giftable = emptySet(), calendar = TodayCalendarDay.EMPTY,
                stillNeededCartItemCount = 0, locationsByTime = emptyMap(), openBundleItems = emptyList(),
                harvests = emptyList(), specialOrders = emptyList(), todos = emptyList(),
        )

        /** Where each villager is at game time [time]: the variant's entry in force, null before the first. Pure. */
        fun locations(villagers: List<Gathered.Scheduled>, time: Int): List<TodayVillagerLocation> = villagers.map {
            TodayVillagerLocation(it.id, it.name, it.variant?.let { v -> ScheduleResolver.entry(v, time) }?.locationName)
        }

        /**
         * The open to-dos of [records] as they read on day [today] (iOS `openTodoEntries(today:)`), ranked overdue, due
         * that day, then the rest, stable within a rank. Due that day: [TodoStore.dueOn] lists it on [today] (with
         * [current], the farm's own day, as the store's today), it reads with that due day, or [isUnanchoredDue].
         * [item] resolves a link to an item (null for anything else). Pure.
         */
        fun openTodoEntries(
                records: List<TodoRecord>, today: Int, current: Int, item: (String) -> TodayItemRef?,
        ): List<TodayTodo> {
            val dueIds = TodoStore.dueOn(records, today, current).mapTo(HashSet()) { it.id }
            val entries = records.mapNotNull { record ->
                val state = record.state(today)
                if (!state.isOpen) return@mapNotNull null
                TodayTodo(
                        id = record.id,
                        title = record.title,
                        isOverdue = record.isOverdue(today),
                        isDueToday = record.id in dueIds || state.dueDay == today || isUnanchoredDue(record, today, current),
                        linkedItem = record.linkedEntityId?.let(item),
                )
            }
            // sortedBy is stable: the store's order stays within a rank.
            return entries.sortedBy { if (it.isOverdue) 0 else if (it.isDueToday) 1 else 2 }
        }

        /**
         * An unanchored repeating to-do (never ticked, no due day; [TodoStore.isUnanchoredRepeat] on [current]) reads due
         * on [current] and every period after it, never before [current] (iOS `isUnanchoredDue(_:on:current:)`).
         */
        fun isUnanchoredDue(record: TodoRecord, day: Int, current: Int): Boolean {
            if (day < current || !TodoStore.isUnanchoredRepeat(record, current)) return false
            val period = TodoRules.period(record.repeatRule) ?: return false
            return (day - current) % period == 0
        }

        /** The seasons [item] has a source in; empty when it has none. iOS `seasons(of:)`. */
        fun seasons(item: ItemRow): Set<Season> =
                Season.entries.filterTo(LinkedHashSet()) { season -> item.sources.any { ItemGraph.isAvailable(it, season) } }

        private fun gift(item: ItemRow) = TodayVillager.Gift(TodayItemRef(item.id, item.name), seasons(item))

        private fun bundleSource(slot: OpenBundleSlot) =
                TodayBundleItemSource(TodayItemRef(slot.item.id, slot.item.name), slot.bundleName, seasons(slot.item))

        private fun logFailure(what: String, e: Exception) {
            try {
                Log.w(TAG, "Today read failed: $what", e)
            } catch (_: RuntimeException) {
                // Plain JVM tests have no android.util.Log.
            }
        }
    }
}
