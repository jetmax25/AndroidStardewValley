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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleCard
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
 * The farm facts are read once as the screen opens, as iOS's `scheduleDeps` reads them as it pushes the screen
 * (`AppShellCoordinator.swift` ~2632-2660): hearts from [FriendshipProgress.storedHearts] (null while nothing is
 * stored), the heart events seen from [HeartEventProgress.seenIds] as the JSON's string ids, and "Married to <name>"
 * starting on when the farm's spouse is this villager. The filters are session state: a new screen (leaving and coming
 * back) starts again from the farm, and nothing is written. While the screen is on the stack its choices
 * ([ScheduleChoices]: season, weekday, weather, variants, facts and search) are `rememberSaveable` (A13, ASV-344), so a
 * tab switch or a rotation puts them back over the farm as it is read again; iOS keeps its view model on the stack.
 */
@Composable
fun ScheduleScreen(name: String, deps: VillagersDependencies, modifier: Modifier = Modifier) {
    // The bar's farm line, blank until the store's first emission (iOS `installBarTitle`).
    val farmName by produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = farmDisplayName(it?.name.orEmpty()) }
    }
    var choices by rememberSaveable(name, stateSaver = ScheduleChoices.Saver) { mutableStateOf<ScheduleChoices?>(null) }
    val model by produceState<ScheduleScreenModel?>(null, deps.guideData, deps.farmStore, name) {
        val loaded = loadScheduleModel(name, deps.guideData, deps.farmStore)
        choices?.restore(loaded)
        value = loaded
    }
    // Every change is kept, so the saved state is the screen's own when it leaves the composition.
    model?.let { loaded -> LaunchedEffect(loaded) { loaded.state.collect { choices = ScheduleChoices.of(it) } } }
    ScheduleList(model = model, title = ScheduleStrings.title(name), farmName = farmName, modifier = modifier)
}

/**
 * The model for villager [name] (the `Villagers.json` row `name`) on the current farm, its facts read once (iOS
 * `scheduleDeps(villagerID:villagerName:)` and `scheduleProgress()`). With no farm: the new-farm day (Spring 1), nothing
 * stored, no spouse.
 */
internal suspend fun loadScheduleModel(name: String, guideData: GuideData, store: FarmStore): ScheduleScreenModel {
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
        val friendship = FriendshipProgress(store, farm.id)
        hearts = named.associateWith { friendship.storedHearts(it).first() }
        // iOS `eventSeen: { id in Int(id).map(progress.isVillagerEventCompleted) }`: the JSON names events by string id.
        seen = HeartEventProgress(store, farm.id).seenIds().first().mapTo(HashSet()) { it.toString() }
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
 * over a model. The model's setters run here, on the UI thread only (they are not atomic).
 */
@Composable
internal fun ScheduleList(
    model: ScheduleScreenModel?,
    title: String,
    farmName: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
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
    cards.forEach { card ->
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
 * The choices a Schedule screen keeps while it is on the stack (ASV-344, A13): everything the person picked, never the
 * farm's date or spouse, which each load reads again. Saved as plain names in the screen's saved state; nothing is
 * written to the farm or the list options.
 */
internal data class ScheduleChoices(
    val season: Season,
    val weekday: FarmWeekday,
    val rain: Boolean,
    val showAll: Boolean,
    val flags: Set<ScheduleFlag>,
    val search: String,
) {
    /** Puts these choices back on a freshly loaded [model]. */
    fun restore(model: ScheduleScreenModel) = model.restore(season, weekday, rain, showAll, flags, search)

    companion object {
        fun of(state: ScheduleScreenState): ScheduleChoices = state.filters.let {
            ScheduleChoices(it.season, it.weekday, it.rain, it.showAll, it.flags, state.search)
        }

        /** Enum names and plain values; a name this build no longer has drops the whole entry (the farm's day shows). */
        val Saver: Saver<ScheduleChoices?, Any> = listSaver(
            save = { choices ->
                if (choices == null) {
                    emptyList()
                } else {
                    listOf(
                        choices.season.name, choices.weekday.name, choices.rain, choices.showAll,
                        ArrayList(choices.flags.map { it.name }), choices.search,
                    )
                }
            },
            restore = { saved ->
                runCatching {
                    @Suppress("UNCHECKED_CAST")
                    ScheduleChoices(
                        season = Season.valueOf(saved[0] as String),
                        weekday = FarmWeekday.valueOf(saved[1] as String),
                        rain = saved[2] as Boolean,
                        showAll = saved[3] as Boolean,
                        flags = (saved[4] as List<String>).mapTo(HashSet(), ScheduleFlag::valueOf),
                        search = saved[5] as String,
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
    fun title(villagerName: String): String = "$villagerName — Schedule"
}
