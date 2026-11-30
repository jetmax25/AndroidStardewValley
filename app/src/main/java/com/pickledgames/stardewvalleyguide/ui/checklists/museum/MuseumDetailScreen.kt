package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumDetail
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumEntry
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumSnapshot
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.villagers.launchEdit

/** The museum detail's tags, for tests. */
object MuseumDetailTags {
    /** The detail's scrolling column. */
    const val SCREEN: String = "museum_detail"
}

/**
 * The museum detail for [id] on [tab] (ASV-216), iOS `MuseumDetailViewController`
 * (`Packages/MuseumFeature/Sources/MuseumFeature/MuseumDetailViewController.swift:1-168` at `034ccf35`) and
 * `MuseumFeatureFactory.makeDetail` (`MuseumFeature.swift:45-58`): [id] is a `Museum.json` row id (`lostbook:1`, from a
 * search result or a lost book's row) or an item id (`(O)96`, from the item screen's "Museum details"), resolved by
 * ASV-205's [MuseumSnapshot.detail].
 *
 * The donated state is the store's: the snapshot is re-read on every write to the farm's donations, so the button's
 * title follows a write from this screen or any other ("Mark Donated" / "Mark Not Donated", iOS `retitleToggle`). The
 * button writes with [launchEdit] (leaving the page cannot cancel it) and the screen stays up, as the ticket's
 * criterion reads the retitled button.
 *
 * An id with no row shows the Museum list in its place, on [tab] (iOS `makeMuseumRecordScreen`,
 * `AppShellCoordinator.swift:2246-2254`). With no farm yet, nothing but the backdrop: there is nowhere to read or
 * store a donation (as the list, which draws no rows).
 */
@Composable
fun MuseumDetailScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val model = remember(deps.farmStore, deps.guideData) { MuseumModel(deps.farmStore, deps.guideData) }
    val farm by produceState<DetailFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = DetailFarm(it) }
    }
    val current = farm?.farm
    // Keyed on the farm's id, as the list: a day or season change on the same farm keeps the screen.
    val loaded by produceState<DetailLoaded?>(null, model, current?.id) {
        value = null
        if (current != null) {
            val graph = deps.guideData.itemGraph()
            model.snapshot(current).collect { snapshot -> value = DetailLoaded(snapshot, graph) }
        }
    }
    val shown = loaded
    val detail = remember(shown, id) { shown?.snapshot?.detail(id) }
    if (shown != null && detail == null) {
        MuseumScreen(deps, tab, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    MuseumDetailContent(
        detail = detail,
        sprite = detail?.let { MuseumListMetric.sprite(it.entry, shown?.graph) },
        onToggle = { entry -> current?.let { farm -> scope.launchEdit { model.toggle(farm, entry.id) } } },
        modifier = modifier,
    )
}

/** One emission of the current farm: [farm] null when there is none. */
private class DetailFarm(val farm: StoredFarm?)

/** One read of the farm's donations, with the item graph the sprite is looked up in. */
private class DetailLoaded(val snapshot: MuseumSnapshot, val graph: ItemGraph)

/**
 * The detail's drawing over [detail] (null while it loads: the backdrop alone), scrolling on the Stardew backdrop:
 * the framed [sprite] (null is the blank frame, as iOS's `ItemSpriteLookup` draws nothing for an item with no
 * `spriteKey`) with the name and "Mineral · 200g"; the "Locations" plank over a centred row per place ("—" with
 * none); the "Description" plank over the text on the row's glass (no plank when the text is blank); then the
 * donated button at the foot.
 */
@Composable
internal fun MuseumDetailContent(
    detail: MuseumDetail?,
    sprite: String?,
    onToggle: (MuseumEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .testTag(MuseumDetailTags.SCREEN),
        ) {
            if (detail == null) return@Column
            val entry = detail.entry
            StardewDetailHeader(name = entry.name, art = StardewDetailArt.Sprite(sprite), line = detail.headerLine)
            StardewPlank(StardewPlankForm.Plain(MuseumStrings.LOCATIONS))
            MuseumDetailRows { detail.locations.forEach { StardewCenteredRow(it) } }
            if (detail.showsDescription) {
                StardewPlank(StardewPlankForm.Plain(MuseumStrings.DESCRIPTION))
                MuseumDetailRows { StardewCenteredRow(detail.description) }
            }
            StardewButton(
                title = if (entry.isCompleted) MuseumStrings.MARK_NOT_DONATED else MuseumStrings.MARK_DONATED,
                onClick = { onToggle(entry) },
                modifier = Modifier.padding(StardewSpace.l),
            )
        }
    }
}

/** A section's rows, inset on the art as the item screen's (`ItemDetailMetric.rowInset`). */
@Composable
private fun MuseumDetailRows(content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = StardewSpace.s, vertical = StardewSpace.xs)) { content() }
}
