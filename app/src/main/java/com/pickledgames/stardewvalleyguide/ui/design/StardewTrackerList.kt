package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * A tracker on `Patterns/List`: iOS `TrackerListView` (`Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/
 * TrackerListView.swift:26-234` at `034ccf35`). [StardewListScreen] (the list's search and "Sort & filter", then the
 * [pills] rows) over, top to bottom, the list's one progress plank ("title, 3 of 12"), the feature's pinned [header],
 * then each section's plain plank and its [StardewRow]s, or [StardewListEmptyState] in place of the rows. No bar: the
 * bar is the host's.
 *
 * The empty row is [TrackerListRules.emptyState]'s, which is null for a list with no rows at all while no search is
 * typed (with one typed it is "Nothing matches"), as iOS: loaded empty, the list draws only its progress plank (when
 * [progressTitle] is non-null) and [header]. A caller whose list can load with no rows draws its own empty row, in
 * [header] or as its own [StardewListEmptyState], when [rows] is empty and `emptyState` is null.
 *
 * What shows and in what order is [TrackerListRules] under [menu]'s current options (iOS `TrackerListState`); the sheet
 * behind "Sort & filter" is [menu]'s ([trackerMenu]: Sort, Completed, Relevant now). [rows] is every row of the list,
 * shown or not: the plank counts them all. [progressTitle] null draws no plank (a list that is not a checklist).
 * [pills] are the menu section keys the header shows inline.
 *
 * Each row is one TalkBack stop, tagged `tracker.<listId>.<rowId>` ([StardewTrackerListMetric.rowTag]):
 * - The box calls [onToggle] with the row's id, as does its "Mark done" / "Mark not done" action. A row whose
 *   `isToggleable` is false draws no box and offers no "Mark done".
 * - The row itself calls [onOpen] (its own detail); else, with a `linkedItemId`, [onOpenItem]; else it toggles.
 * - A row with a `linkedItemId` (and an [onOpenItem]) also carries the custom action "Open <title>".
 *
 * The list never toggles a row on its own: search, sort, filters and the empty state's way out ([trackerResolve])
 * change only display choices (iOS R21). Completion is the feature's; the search text is the caller's state.
 *
 * A session filter (one the feature holds outside [menu]'s stored options) is the feature's too: a feature that
 * changes one calls [ListDisplayOptionsMenu.refresh] so the sheet and the [pills] redraw.
 */
@Composable
fun <R : TrackerRow> StardewTrackerList(
    listId: String,
    rows: List<R>,
    menu: ListDisplayOptionsMenu,
    placeholder: String,
    search: String,
    onSearchChange: (String) -> Unit,
    progressTitle: String?,
    onToggle: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    progressIcon: String? = null,
    pills: List<String> = emptyList(),
    onOpen: ((String) -> Unit)? = null,
    onOpenItem: ((String) -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val options by menu.options.collectAsState()
    val revision by menu.revision.collectAsState()
    val rules = remember(options) { TrackerListRules(options) }
    // Read again on everything the sections depend on, each observed: the saved options, the feature's session filters
    // (its `menu.refresh()`), and the rows ("Relevant now" shows only while some row has a relevance).
    val layout = remember(menu, options, revision, rows, pills) { menu.layout(pills) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val sections = remember(rules, rows, search) { rules.sections(rows, search) }
    val emptyState = remember(rules, rows, search) { rules.emptyState(rows, search) }
    val progress = progressTitle?.let { TrackerListRules.progress(rows, it, progressIcon) }

    StardewListScreen(
        placeholder = placeholder,
        search = search,
        onSearchChange = onSearchChange,
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        pills = layout.pillSections(),
        onSelectPill = { section, choice -> layout.select(section, choice) },
        modifier = modifier,
    ) {
        if (progress != null) {
            item(key = "tracker.progress") { StardewPlank(progress) }
        }
        if (header != null) {
            item(key = "tracker.header") { header() }
        }
        if (emptyState != null) {
            // Under the plank and the header, as iOS `TrackerListContent` (the list screen's own empty state would sit
            // above them).
            item(key = "tracker.empty") {
                StardewListEmptyState(
                    emptyState,
                    onClick = { trackerResolve(emptyState, search).take(menu, clearSearch = { onSearchChange("") }) },
                    modifier = Modifier.stardewRowInset(),
                )
            }
        } else {
            sections.forEach { section ->
                val title = section.title
                if (title != null) {
                    item(key = "tracker.plank.${section.id}") { StardewPlank(StardewPlankForm.Plain(title)) }
                }
                items(section.rows, key = { "tracker.row.${it.id}" }) { row ->
                    TrackerRowItem(row, listId, onToggle, onOpen, onOpenItem)
                }
                // iOS: `space.m` under each section's rows.
                item(key = "tracker.gap.${section.id}") { Spacer(Modifier.height(StardewSpace.m)) }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = pills)
    }
}

/** One tracker row: [StardewRow], plus "Open <title>" for a linked item. iOS `TrackerRowView`. */
@Composable
private fun <R : TrackerRow> TrackerRowItem(
    row: R,
    listId: String,
    onToggle: ((String) -> Unit)?,
    onOpen: ((String) -> Unit)?,
    onOpenItem: ((String) -> Unit)?,
) {
    val taps = TrackerRowTaps.of(row, onToggle, onOpen, onOpenItem)
    val openItem = taps.openItem
    StardewRow(
        title = row.title,
        subtitle = taps.subtitleLine,
        isChecked = if (row.isToggleable) row.isCompleted else null,
        accessory = taps.accessory,
        detail = row.trailingText,
        onToggle = taps.toggle,
        onOpen = taps.primary,
        actions = if (openItem != null) {
            listOf(CustomAccessibilityAction(StardewTrackerListMetric.openItem(row.title)) { openItem(); true })
        } else {
            emptyList()
        },
        modifier = Modifier.testTag(StardewTrackerListMetric.rowTag(listId, row.id)).stardewRowInset(),
    )
}

/**
 * What one tracker row's taps do, by what the feature passes: iOS `TrackerRowView`'s `toggle`, `openItem`, `primary`,
 * `subtitleLine` and `accessory`. Pure, so a test reads it without drawing.
 */
internal class TrackerRowTaps private constructor(
    /** The box's action, when the row has a box and the list a toggle. */
    val toggle: (() -> Unit)?,
    /** The linked item's opener, when the row names one and the list opens items. */
    val openItem: (() -> Unit)?,
    /** The row's own tap: its detail, else its item, else its box. */
    val primary: (() -> Unit)?,
    /** The subtitle, then the badge, joined " · ". */
    val subtitleLine: String?,
    /** Opens while the row opens something; in place while it only toggles; else none. */
    val accessory: StardewRowAccessory,
) {
    companion object {
        fun of(
            row: TrackerRow,
            onToggle: ((String) -> Unit)?,
            onOpen: ((String) -> Unit)?,
            onOpenItem: ((String) -> Unit)?,
        ): TrackerRowTaps {
            val id = row.id
            val toggle = if (row.isToggleable && onToggle != null) ({ onToggle(id) }) else null
            val item = row.linkedItemId
            val openItem = if (item != null && onOpenItem != null) ({ onOpenItem(item) }) else null
            val primary = if (onOpen != null) ({ onOpen(id) }) else openItem ?: toggle
            val subtitle = listOfNotNull(row.subtitle, row.badge).takeIf { it.isNotEmpty() }?.joinToString(" · ")
            val accessory = when {
                onOpen != null || openItem != null -> StardewRowAccessory.Opens
                toggle != null -> StardewRowAccessory.InPlace
                else -> StardewRowAccessory.None
            }
            return TrackerRowTaps(toggle, openItem, primary, subtitle, accessory)
        }
    }
}

/** The tracker list's fixed values. */
object StardewTrackerListMetric {
    /** A row's test tag (iOS `accessibilityIdentifier`): `tracker.<listId>.<rowId>`. */
    fun rowTag(listId: String, rowId: String): String = "tracker.$listId.$rowId"

    /** A linked item row's custom action. iOS: "Open \(row.title)" (`TrackerListView.swift:197-198`). */
    fun openItem(title: String): String = tr("Open %@", title)
}
