package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnCount
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleCard
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleFilters
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleScreenModel
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleScreenState
import kotlinx.coroutines.flow.first

/**
 * A villager's text schedule (ASV-174), iOS `ScheduleViewController` / `ScheduleScreen`
 * (`Packages/ScheduleFeature/Sources/ScheduleFeature/ScheduleFeature.swift`, `ScheduleViews.swift` at `034ccf35`) over
 * ASV-163's [ScheduleScreenModel]: under the bar "Abigail — Schedule" (over the farm line), one lazy list of
 * `Patterns/List`'s header ("Search places", "Sort & filter", the Season and Weekday pill rows; Weather, Variants and
 * one No / Yes section per world fact in the sheet), then one card per variant ("9:00 AM — Pierre's General Store"
 * lines), "or (game picks)" between an alternative group's members, or "No schedule".
 *
 * The farm facts are read as the screen opens, as iOS's `scheduleDeps` reads them as it pushes the screen
 * (`AppShellCoordinator.swift` ~2632-2660): the farm's date, hearts from [FriendshipProgress.storedHearts] (null while
 * nothing is stored), the heart events seen from [HeartEventProgress.seenIds] as the JSON's string ids, and "Married to
 * <name>" starting on when the farm's spouse is this villager. The filters are session state: a new screen (Back, then
 * opened again) starts again from the farm, and nothing is written to the farm or the list options.
 *
 * While the screen is on the stack, its whole filter state ([ScheduleChoices]: the person's choices and the farm date
 * taken when it was pushed) is `rememberSaveable` (A13, ASV-344), so a tab switch or a rotation shows the same screen,
 * even after Today's Next day; iOS keeps its view model, farm date included, on the stack. Hearts and seen events are
 * read again on each return (iOS reads them through live closures).
 */
@Composable
fun ScheduleScreen(name: String, deps: VillagersDependencies, modifier: Modifier = Modifier) {
    // The bar's farm line: the shell's, drawn in the first frame (BACKLOG 10.1.8).
    val farmName = rememberVillagersFarmLine(deps)
    // ASV-411: hearts, seen events and the spouse are the viewed player's; a switch reads them again. The player is
    // the farm's own (ASV-496, [rememberVillagersProgressKey]), never the shell's flow; null until the first read.
    val viewed = rememberVillagersProgressKey(deps)?.playerId
    var choices by rememberSaveable(name, stateSaver = ScheduleChoices.Saver) { mutableStateOf<ScheduleChoices?>(null) }
    val model by produceState<ScheduleScreenModel?>(null, deps.guideData, deps.farmStore, name, viewed) {
        if (viewed == null) return@produceState
        suspend fun read() {
            val loaded = loadScheduleModel(name, deps.guideData, deps.farmStore, viewed)
            choices?.restore(loaded)
            value = loaded
        }
        read()
        // ASV-671: a villager's page beside the schedule writes hearts and events seen, which pick the variants. The
        // filters, "Married to" included, stay as chosen.
        deps.farmStore.currentFarmChanges().collect { read() }
    }
    // Every change is kept, so the saved state is the screen's own when it leaves the composition.
    model?.let { loaded -> LaunchedEffect(loaded) { loaded.state.collect { choices = ScheduleChoices.of(it) } } }
    // iOS `ReportableScreen`: "Schedule: Abigail", read when tapped.
    val report = villagerReport(deps) { ScheduleStrings.reportContext(name) }
    ScheduleList(model = model, title = ScheduleStrings.title(name), farmName = farmName, modifier = modifier, onReport = report)
}

/**
 * The model for villager [name] (the `Villagers.json` row `name`) on the current farm, its facts read once per call (iOS
 * `scheduleDeps(villagerID:villagerName:)` and `scheduleProgress()`). With no farm: the new-farm day (Spring 1), nothing
 * stored, no spouse. The per-player facts (hearts, events seen, the spouse) are [playerId]'s (ASV-411: the viewed player).
 */
internal suspend fun loadScheduleModel(
    name: String,
    guideData: GuideData,
    store: FarmStore,
    playerId: String = ProgressScope.HOST,
): ScheduleScreenModel {
    val villagerId = guideData.villagers().rows.firstOrNull { it.name == name }?.id ?: name
    val schedules = guideData.schedules().rows
    val farm = store.currentFarm().first()
    // Only the villagers this schedule's hearts bounds name are read: the resolver asks for no one else.
    val named = schedules.filter { it.id == villagerId }
        .flatMap { row -> row.variants.flatMap { variant -> variant.condition.hearts.map { it.villagerId } } }
        .toSet()
    var hearts: Map<String, Int?> = emptyMap()
    var seen: Set<String> = emptySet()
    var spouseId: String? = null
    if (farm != null) {
        val friendship = FriendshipProgress.readOnly(store, farm.id, playerId)
        hearts = named.associateWith { friendship.storedHearts(it).first() }
        // iOS `eventSeen: { id in Int(id).map(progress.isVillagerEventCompleted) }`: the JSON names events by string id.
        seen = HeartEventProgress.readOnly(store, farm.id, playerId).seenIds().first().mapTo(HashSet()) { it.toString() }
        spouseId = friendship.spouseId().first()
    }
    val resolver = ScheduleResolver(schedules, hearts = { hearts[it] }, eventSeen = { it in seen })
    return ScheduleScreenModel(
        villagerId = villagerId,
        villagerName = name,
        resolver = resolver,
        farm = farm?.context ?: FarmContext.NEW_FARM_DEFAULT,
        spouseId = spouseId,
    )
}

/**
 * The screen over [model] (null while it loads: the bar and nothing else). Split from [ScheduleScreen] so goldens hand
 * over a model. The model's setters run here, on the UI thread only (they are not atomic). [onReport] is the bar's Report
 * ([StardewBarTitle]); null draws none.
 */
@Composable
internal fun ScheduleList(
    model: ScheduleScreenModel?,
    title: String,
    farmName: String?,
    modifier: Modifier = Modifier,
    onReport: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName, onReport = onReport)
            if (model != null) ScheduleContent(model, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun ScheduleContent(model: ScheduleScreenModel, modifier: Modifier) {
    val state by model.state.collectAsState()
    val menu = model.menu
    // The choices set the model's state, not the menu's options; the model calls `menu.refresh()` on each, so the open
    // sheet redraws on its own (ASV-331, ASV-344).
    val layout = menu.layout(ScheduleScreenModel.PILL_SECTION_KEYS)
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    StardewListScreen(
        placeholder = ScheduleScreenModel.PLACEHOLDER,
        search = state.search,
        onSearchChange = model::setSearch,
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        pills = layout.pillSections(),
        onSelectPill = { section, choice -> layout.select(section, choice) },
        emptyState = state.emptyState,
        onEmptyState = model::resolve,
        modifier = modifier.testTag(ScheduleMetric.LIST_TAG),
    ) {
        scheduleCards(state.cards)
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = ScheduleScreenModel.PILL_SECTION_KEYS)
    }
}

/** iOS `ScheduleCards`: "No schedule" when there are none; else each card, "or (game picks)" before an alternative. */
private fun LazyListScope.scheduleCards(cards: List<ScheduleCard>) {
    val inset = Modifier.padding(horizontal = StardewSpace.m).padding(bottom = StardewSpace.s)
    if (cards.isEmpty()) {
        item(key = ScheduleMetric.NO_SCHEDULE_KEY) { ScheduleLine(ScheduleScreenModel.NO_SCHEDULE_TEXT, inset) }
    }
    if (stardewColumnCount(StardewSpace.m) > 1) {
        // In columns a card and its "or (game picks)" line are one cell.
        stardewColumnItems(
            cards,
            "schedule",
            key = { "${ScheduleMetric.CARD_KEY_PREFIX}${it.id}" },
            inset = StardewSpace.m,
            units = { if (it.isAlternativeOfPrevious) 2 else 1 },
        ) { card, _ ->
            if (card.isAlternativeOfPrevious) {
                ScheduleLine(ScheduleScreenModel.ALTERNATIVE_TEXT, inset.testTag(ScheduleMetric.ALTERNATIVE_TAG))
            }
            ScheduleCardView(card, inset)
        }
    } else cards.forEach { card ->
        if (card.isAlternativeOfPrevious) {
            item(key = "${ScheduleMetric.ALTERNATIVE_KEY_PREFIX}${card.id}") {
                ScheduleLine(ScheduleScreenModel.ALTERNATIVE_TEXT, inset.testTag(ScheduleMetric.ALTERNATIVE_TAG))
            }
        }
        item(key = "${ScheduleMetric.CARD_KEY_PREFIX}${card.id}") { ScheduleCardView(card, inset) }
    }
    item(key = ScheduleMetric.END_KEY) { Box(Modifier.padding(bottom = StardewSpace.l - StardewSpace.s)) }
}

/** One variant: its label (`rowTitle`), then a line per entry (`body`). One card, one TalkBack stop. */
@Composable
private fun ScheduleCardView(card: ScheduleCard, modifier: Modifier) {
    StardewCard(
        modifier
            .testTag(ScheduleMetric.cardTag(card.id))
            .clearAndSetSemantics { contentDescription = card.accessibilityLabel },
    ) {
        Column {
            Text(card.title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            card.lines.forEach { line ->
                Text(line, style = StardewTheme.textStyle(StardewTextRole.Body), modifier = Modifier.padding(top = StardewSpace.xs))
            }
        }
    }
}

/** A line of text on its own card, centred, so it is read on a fill ("No schedule", "or (game picks)"). */
@Composable
private fun ScheduleLine(text: String, modifier: Modifier) {
    StardewCard(modifier.clearAndSetSemantics { contentDescription = text }) {
        Text(
            text,
            style = StardewTheme.textStyle(StardewTextRole.Body),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What a Schedule screen keeps while it is on the stack (ASV-344, A13): its whole [filters] (the person's season,
 * weekday, weather, variants and facts, and the farm date taken when the screen was pushed) and the [search], as iOS's
 * view model keeps them. Saved as plain names in the screen's saved state; nothing is written to the farm or the list
 * options.
 */
internal data class ScheduleChoices(val filters: ScheduleFilters, val search: String) {
    /** Puts this state back on a freshly loaded [model]. */
    fun restore(model: ScheduleScreenModel) = model.restore(filters, search)

    companion object {
        fun of(state: ScheduleScreenState): ScheduleChoices = ScheduleChoices(state.filters, state.search)

        /** Enum names and plain values; a name this build no longer has drops the whole entry (the farm's day shows). */
        val Saver: Saver<ScheduleChoices?, Any> = listSaver(
            save = { choices ->
                if (choices == null) {
                    emptyList()
                } else {
                    val f = choices.filters
                    listOf(
                        f.season.name, f.weekday.name, f.rain, f.showAll, ArrayList(f.flags.map { it.name }),
                        f.farmSeason.name, f.farmDay, f.farmWeekday.name, f.farmYear, choices.search,
                    )
                }
            },
            restore = { saved ->
                runCatching {
                    @Suppress("UNCHECKED_CAST")
                    ScheduleChoices(
                        filters = ScheduleFilters(
                            season = Season.valueOf(saved[0] as String),
                            weekday = FarmWeekday.valueOf(saved[1] as String),
                            rain = saved[2] as Boolean,
                            showAll = saved[3] as Boolean,
                            flags = (saved[4] as List<String>).mapTo(HashSet(), ScheduleFlag::valueOf),
                            farmSeason = Season.valueOf(saved[5] as String),
                            farmDay = saved[6] as Int,
                            farmWeekday = FarmWeekday.valueOf(saved[7] as String),
                            farmYear = saved[8] as Int,
                        ),
                        search = saved[9] as String,
                    )
                }.getOrNull()
            },
        )
    }
}

/** The Schedule screen's fixed values. */
object ScheduleMetric {
    /** The lazy list (header and cards). */
    const val LIST_TAG: String = "schedule_list"

    /** A variant's card; its content description is the card's [ScheduleCard.accessibilityLabel]. iOS `schedule.variant.<id>`. */
    fun cardTag(id: String): String = "schedule.variant.$id"

    /** "or (game picks)". iOS `schedule.alternative`. */
    const val ALTERNATIVE_TAG: String = "schedule.alternative"

    const val NO_SCHEDULE_KEY: String = "schedule.none"
    const val ALTERNATIVE_KEY_PREFIX: String = "schedule.or."
    const val CARD_KEY_PREFIX: String = "schedule.card."
    const val END_KEY: String = "schedule.end"
}

/** The words the Schedule screen says beyond the model's. English only until the languages ticket (S9, decision D9). */
object ScheduleStrings {
    /** iOS `"\(viewModel.villagerName) — Schedule"`. */
    fun title(villagerName: String): String = tr("%@ — Schedule", villagerName)

    /** The bar Report's context (iOS `ScheduleFeature.reportContext`). */
    fun reportContext(villagerName: String): String = "Schedule: $villagerName"
}
