package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.villagers.HeartEventRow
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsModel
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding

/**
 * One heart event's page (ASV-173), iOS `EventDetailViewController` (`Packages/EventsFeature/Sources/EventsFeature/
 * EventDetailViewController.swift` at `034ccf35`), at route `event/{id}`: under the bar ("Abigail — 4♥" over the farm
 * line), one lazy list of the villager's portrait header with the birthday and its season, a Trigger plank over the
 * trigger, a Description plank over the details (each centred on the row's glass), an "Option | Friendship" plank over
 * a row per choice with its friendship effect as `Villagers.json` gives it ("10", "-100"), then **Mark Seen**.
 *
 * The button reads the store as it is now: "Mark Not Seen" for a seen event; for an unseen one that cannot be ticked
 * ([HeartEventsState.lockReason]: "Needs spouse or roommate", "Needs Ginger Island") the reason in its place, disabled.
 * A tap flips the event ([HeartEventsModel.toggle]) and goes back ([onDone]), as iOS pops, through the shared
 * [rememberToggleThenGoBack] (A12): the write runs as an edit leaving cannot cancel, once per visit and only while the
 * page is resumed, so a second tap in the exit fade neither undoes the write nor pops past the opener. With no farm
 * yet the page has no button: there is nowhere to store it.
 *
 * [id] is the event id as the route carries it. An id no villager lists (or not a number) shows the whole Heart Events
 * list in its place, as iOS `openSearchResult` falls back to `makeEventsScreen`.
 */
@Composable
fun HeartEventScreen(
    id: String,
    deps: VillagersDependencies,
    onOpenEvent: (id: Int) -> Unit,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
) {
    val found by produceState<Found?>(null, deps.guideData, id) {
        value = Found(HeartEventScreenLookup.find(deps.guideData.villagers().rows, id))
    }
    val lookup = found
    if (lookup == null) {
        // The table is still being read: the art only.
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val event = lookup.event
    if (event == null) {
        HeartEventsScreen(deps, onOpenEvent = onOpenEvent, modifier = modifier)
        return
    }
    // ASV-411: the viewed player's seen flag, keyed on (farm id, viewed player); Mark Seen lands on the player viewed
    // when it is written. A pushed page: no co-op chrome.
    val key = rememberVillagersProgressKey(deps)
    val model = remember(deps, key) {
        key?.farmId?.let { farmId ->
            HeartEventsModel.forFarm(
                deps.guideData, deps.farmStore, farmId,
                playerId = key.playerId,
                writePlayer = { deps.writePlayer(farmId) },
            )
        }
    }
    val stateFlow: Flow<HeartEventsState?> = remember(model) { model?.state ?: flowOf(null) }
    val state by stateFlow.collectAsState(null)
    val scope = rememberCoroutineScope()
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val done: () -> Unit = onDone ?: { back?.onBackPressed() }
    // A12: once per visit and only while resumed, so a second tap in the exit fade neither undoes the write nor goes
    // back past the opener (iOS: Mark Seen, then `popViewController`).
    val toggleThenGoBack = rememberToggleThenGoBack(scope, done)
    // iOS `ReportableScreen`: "Event: Abigail 2-heart", read when tapped.
    val report = villagerReport(deps) { HeartEventStrings.reportContext(event) }
    HeartEventPage(
        event = state?.current(event) ?: event,
        // Null for a seen event: a tick can always be undone.
        lockReason = state?.let { it.lockReason(it.current(event)) },
        showsToggle = state != null,
        farmName = rememberVillagersFarmLine(deps),
        onToggle = { if (model != null) toggleThenGoBack { model.toggle(event) } },
        modifier = modifier,
        onReport = report,
    )
}

/** The lookup's answer once the table is read: [event] null for an id no villager lists. */
private class Found(val event: HeartEventRow?)

/** Finds the event a route names. */
internal object HeartEventScreenLookup {
    /** The event [id] names among [rows]' events (seen state unknown, so false), or null for an id none lists. */
    fun find(rows: List<VillagerRow>, id: String): HeartEventRow? {
        val eventId = id.toIntOrNull() ?: return null
        for (villager in rows) {
            val event = villager.events.firstOrNull { it.id == eventId } ?: continue
            return HeartEventRow.of(event, villager, isSeen = false)
        }
        return null
    }
}

/**
 * The page over [event] (its seen state current). [showsToggle] false draws no button (no farm, or the store not read
 * yet); [lockReason] non-null draws it disabled with the reason as its title. Split from [HeartEventScreen] so goldens
 * hand over the event. [onReport] is the bar's Report ([StardewBarTitle]); null draws none.
 */
@Composable
internal fun HeartEventPage(
    event: HeartEventRow,
    lockReason: String?,
    showsToggle: Boolean,
    farmName: String?,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onReport: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                HeartEventStrings.title(event),
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                onReport = onReport,
            )
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = askBubblePadding()) {
                item(key = HeartEventMetric.HEADER_KEY) {
                    val season = event.villagerBirthday?.let(HeartEventStrings::seasonName)
                    StardewDetailHeader(
                        name = event.villagerName,
                        art = StardewDetailArt.Portrait(event.villagerName),
                        line = event.villagerBirthday?.let(HeartEventStrings::birthday),
                        lineIcon = season,
                        nameRole = StardewTextRole.DisplayTitle,
                    )
                }
                item(key = HeartEventMetric.TRIGGER_KEY) {
                    StardewPlank(StardewPlankForm.Plain(HeartEventStrings.TRIGGER))
                    StardewCenteredRow(event.trigger, Modifier.stardewRowInset())
                }
                item(key = HeartEventMetric.DESCRIPTION_KEY) {
                    StardewPlank(StardewPlankForm.Plain(HeartEventStrings.DESCRIPTION))
                    StardewCenteredRow(event.details, Modifier.stardewRowInset())
                }
                // A choice-less event has no table of them.
                if (event.choices.isNotEmpty()) {
                    item(key = HeartEventMetric.CHOICES_KEY) {
                        StardewPlank(StardewPlankForm.Columns(HeartEventStrings.OPTION, HeartEventStrings.FRIENDSHIP))
                    }
                    items(event.choices.withIndex().toList(), key = { "${HeartEventMetric.CHOICE_KEY_PREFIX}${it.index}" }) { (_, choice) ->
                        // As legacy's choice cell: the figure alone, "-100" or "10".
                        StardewRow(
                            title = choice.option,
                            accessory = StardewRowAccessory.Value("${choice.reaction}"),
                            modifier = Modifier.testTag(HeartEventMetric.CHOICE_TAG).stardewRowInset(),
                        )
                    }
                }
                if (showsToggle) {
                    item(key = HeartEventMetric.TOGGLE_KEY) {
                        StardewButton(
                            title = HeartEventStrings.toggleTitle(event.isSeen, lockReason),
                            onClick = onToggle,
                            enabled = lockReason == null,
                            modifier = Modifier.padding(StardewSpace.l).testTag(HeartEventMetric.TOGGLE_TAG),
                        )
                    }
                }
            }
        }
    }
}

/** The event page's fixed values. */
object HeartEventMetric {
    const val HEADER_KEY: String = "event.header"
    const val TRIGGER_KEY: String = "event.trigger"
    const val DESCRIPTION_KEY: String = "event.description"
    const val CHOICES_KEY: String = "event.choices"
    const val CHOICE_KEY_PREFIX: String = "event.choice."
    const val TOGGLE_KEY: String = "event.toggle"

    /** Every choice row's test tag; its content description is the option, its state the friendship effect. */
    const val CHOICE_TAG: String = "heart_event_choice"

    /** **Mark Seen**'s test tag. */
    const val TOGGLE_TAG: String = "heart_event_toggle"
}

/** The words the event page says. English only until the languages ticket (S9, decision D9). */
object HeartEventStrings {
    val TRIGGER: String get() = tr("Trigger")
    val DESCRIPTION: String get() = tr("Description")
    val OPTION: String get() = tr("Option")
    val FRIENDSHIP: String get() = tr("Friendship")
    val MARK_SEEN: String get() = tr("Mark Seen")
    val MARK_NOT_SEEN: String get() = tr("Mark Not Seen")

    /** The bar: "Abigail — 4♥" (iOS `title`). */
    fun title(event: HeartEventRow): String = "${event.villagerName} — ${event.hearts}♥"

    /** The bar Report's context, "Event: Abigail 2-heart" (iOS `EventDetailViewController.reportContext`). */
    fun reportContext(event: HeartEventRow): String = "Event: ${event.villagerName} ${event.hearts}-heart"

    /** "Mark Not Seen" when seen; else the lock reason when locked; else "Mark Seen" (iOS `retitleToggle`). */
    fun toggleTitle(isSeen: Boolean, lockReason: String?): String = when {
        isSeen -> MARK_NOT_SEEN
        lockReason != null -> lockReason
        else -> MARK_SEEN
    }

    /** The season as its asset and its word are both named: "Fall" (iOS `seasonName`). */
    fun seasonName(birthday: Birthday): String? =
        birthday.season?.takeIf { it.isNotEmpty() }?.let { it.substring(0, 1).uppercase() + it.substring(1) }

    /** The header's line: "Fall 13". */
    fun birthday(birthday: Birthday): String = listOfNotNull(seasonName(birthday), "${birthday.day}").joinToString(" ")
}
