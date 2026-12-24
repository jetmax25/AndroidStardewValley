package com.pickledgames.stardewvalleyguide.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.today.TodayGoalItem
import com.pickledgames.stardewvalleyguide.today.TodaySection
import com.pickledgames.stardewvalleyguide.today.TodaySectionKind
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayTodo
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.today.TodayVillagerLocation
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace

/**
 * What the sections' rows do (iOS: the `TodayViewModel` calls in `TodaySectionsView`). Every
 * default does nothing, for goldens and tests that tap nothing.
 */
@Stable
class TodaySectionActions(
    /** A festival row: the festival's detail (`TodayFestival.id`). */
    val onOpenFestival: (String) -> Unit = {},
    /** A recipe, bundle item, harvest or goal item row's body: the item's screen. */
    val onOpenItem: (String) -> Unit = {},
    /** A "Where is everyone" row: the villager's schedule. */
    val onOpenSchedule: (TodayVillagerLocation) -> Unit = {},
    /** A to-do's box. */
    val onToggleTodo: (String) -> Unit = {},
    /** A to-do row's body: its linked item, else its editor. Never the box's write. */
    val onOpenTodoRow: (TodayTodo) -> Unit = {},
    /** A "Goal: today" item's box: the item's own tracker check-off. */
    val onToggleGoalItem: (TodayGoalItem) -> Unit = {},
    /** The time slider came to rest on a game time. */
    val onSliderTime: (Int) -> Unit = {},
) {
    companion object {
        /** The sections over [viewModel]'s actions, as [TodayScreen] draws them. */
        fun of(viewModel: TodayViewModel) = TodaySectionActions(
            onOpenFestival = viewModel::openFestival,
            onOpenItem = viewModel::openItem,
            onOpenSchedule = viewModel::openSchedule,
            onToggleTodo = viewModel::toggleTodo,
            onOpenTodoRow = viewModel::openTodoRow,
            onToggleGoalItem = viewModel::toggleGoalItem,
            onSliderTime = viewModel::setSliderTime,
        )
    }
}

/**
 * The aggregator's sections after Birthdays (iOS `TodaySectionsView`), each under its plank in the
 * snapshot's order ([TodaySectionKind]); nothing before the day's first snapshot.
 *
 * - Festivals open the festival; a new Queen of Sauce recipe, a bundle item and a harvest open
 *   their item; a "Where is everyone" villager opens their schedule.
 * - A fact with nothing to open (a closed shop, the cart, a rerun, the Bookseller, a special order,
 *   "<n> more in the Goal Planner") is a static row: no mark, no tap.
 * - "Where is everyone" starts with the time slider card ([TodayTimeSlider]).
 * - A to-do's box toggles it and its body opens its item or editor; a goal item's box checks it
 *   off and its body opens its item, when it has one. "Goal: today" draws at most
 *   [TodayStrings.GOAL_ITEMS_SHOWN] items and counts the rest.
 *
 * iOS source (`034ccf35`): `TodayView.swift:250-344`; the words `TodayView.swift:177-248` ([TodayStrings]).
 */
@Composable
internal fun TodaySections(
    state: TodayUiState,
    actions: TodaySectionActions,
    sprite: TodaySprite,
) {
    val snapshot = state.snapshot ?: return
    snapshot.sections.filter { it.kind != TodaySectionKind.BIRTHDAYS }.forEach { section ->
        Column(
            Modifier
                .padding(top = StardewSpace.m)
                .testTag(TodayTags.section(section.kind))
                .semantics { isTraversalGroup = true },
        ) {
            StardewPlank(StardewPlankForm.Plain(TodayStrings.title(section.kind)))
            Column(Modifier.padding(horizontal = TodayMetric.rowInset).padding(bottom = StardewSpace.m)) {
                SectionRows(section, state, actions, sprite)
            }
        }
    }
}

@Composable
private fun SectionRows(
    section: TodaySection,
    state: TodayUiState,
    actions: TodaySectionActions,
    sprite: TodaySprite,
) {
    when (section) {
        is TodaySection.Birthdays -> Unit
        is TodaySection.Festivals -> section.rows.forEach { festival ->
            StardewRow(
                title = festival.name,
                onOpen = { actions.onOpenFestival(festival.id) },
                modifier = Modifier.testTag(TodayTags.festival(festival.id)),
            )
        }
        is TodaySection.ShopClosures -> section.rows.forEach { shop ->
            StardewRow(
                title = shop,
                subtitle = TodayStrings.CLOSED_TODAY,
                accessory = StardewRowAccessory.None,
                modifier = Modifier.testTag(TodayTags.closure(shop)),
            )
        }
        is TodaySection.TravelingCart -> StardewRow(
            title = TodayStrings.CART_IN_TOWN,
            subtitle = TodayStrings.cartStock(section.cart),
            accessory = StardewRowAccessory.None,
            modifier = Modifier.testTag(TodayTags.CART),
        )
        is TodaySection.QueenOfSauce -> section.rows.forEachIndexed { index, episode ->
            val recipe = episode.recipe
            if (recipe != null) {
                StardewRow(
                    title = recipe.name,
                    subtitle = TodayStrings.NEW_RECIPE,
                    sprite = sprite(recipe.id, recipe.name),
                    showsSprite = true,
                    onOpen = { actions.onOpenItem(recipe.id) },
                    modifier = Modifier.testTag(TodayTags.queenOfSauce(index)),
                )
            } else {
                StardewRow(
                    title = TodayStrings.QUEEN_RERUN,
                    subtitle = TodayStrings.QUEEN_RERUN_DETAIL,
                    accessory = StardewRowAccessory.None,
                    modifier = Modifier.testTag(TodayTags.queenOfSauce(index)),
                )
            }
        }
        TodaySection.Bookseller -> StardewRow(
            title = TodayStrings.BOOKSELLER,
            accessory = StardewRowAccessory.None,
            modifier = Modifier.testTag(TodayTags.BOOKSELLER),
        )
        is TodaySection.WhereIsEveryone -> {
            TodayTimeSlider(state.sliderTime, actions.onSliderTime)
            section.locations.villagers.forEach { villager ->
                StardewRow(
                    title = villager.name,
                    subtitle = villager.locationText,
                    sprite = sprite(null, villager.name),
                    showsSprite = true,
                    onOpen = { actions.onOpenSchedule(villager) },
                    modifier = Modifier.testTag(TodayTags.where(villager.villagerId)),
                )
            }
        }
        is TodaySection.BundleItems -> section.rows.forEach { row ->
            StardewRow(
                title = row.item.name,
                subtitle = row.bundleName,
                sprite = sprite(row.item.id, row.item.name),
                showsSprite = true,
                onOpen = { actions.onOpenItem(row.item.id) },
                modifier = Modifier.testTag(TodayTags.bundleItem(row.item.id)),
            )
        }
        is TodaySection.CropsReady -> section.rows.forEach { harvest ->
            StardewRow(
                title = harvest.crop.name,
                subtitle = TodayStrings.harvest(harvest),
                sprite = sprite(harvest.crop.id, harvest.crop.name),
                showsSprite = true,
                onOpen = { actions.onOpenItem(harvest.crop.id) },
                modifier = Modifier.testTag(TodayTags.harvest(harvest.plantingId)),
            )
        }
        is TodaySection.SpecialOrders -> section.rows.forEach { order ->
            StardewRow(
                title = order.name,
                subtitle = TodayStrings.daysLeft(order),
                accessory = StardewRowAccessory.None,
                modifier = Modifier.testTag(TodayTags.specialOrder(order.id)),
            )
        }
        is TodaySection.Todos -> section.rows.forEach { todo ->
            StardewRow(
                title = todo.title,
                subtitle = TodayStrings.todo(todo),
                isChecked = false,
                onToggle = { actions.onToggleTodo(todo.id) },
                onOpen = { actions.onOpenTodoRow(todo) },
                modifier = Modifier.testTag(TodayTags.todo(todo.id)),
            )
        }
        is TodaySection.Goals -> {
            val (shown, more) = TodayStrings.goalRows(section.rows)
            shown.forEach { goal ->
                val item = goal.item
                StardewRow(
                    title = goal.title,
                    subtitle = goal.subtitle,
                    isChecked = false,
                    onToggle = { actions.onToggleGoalItem(goal) },
                    onOpen = item?.let { { actions.onOpenItem(it.id) } },
                    modifier = Modifier.testTag(TodayTags.goal(goal.goalKind, goal.id)),
                )
            }
            if (more > 0) {
                StardewRow(
                    title = TodayStrings.goalMore(more),
                    accessory = StardewRowAccessory.None,
                    modifier = Modifier.testTag(TodayTags.GOAL_MORE),
                )
            }
        }
    }
}
