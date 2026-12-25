package com.pickledgames.stardewvalleyguide.ui.monsters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.monsters.MonsterDetailModel
import com.pickledgames.stardewvalleyguide.monsters.MonsterDetailState
import com.pickledgames.stardewvalleyguide.monsters.MonsterDropChip
import com.pickledgames.stardewvalleyguide.monsters.MonsterText
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The page's own title before its source has read the table (ASV-413, BACKLOG 11.1.4): the route id's words, each
 * capitalised (`green-slime` → "Green Slime"), so the bar draws the monster's name in its first frame instead of the
 * group's "Monsters". Every `Monsters.json` id is its name so written (`SprintFiveFirstFrameTest` pins each row);
 * once the source has read the table the row's own name is drawn, and an id the table lacks draws "Monsters".
 */
internal fun monsterTitleFromId(id: String): String =
    id.split('-').filter { it.isNotEmpty() }.joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }
        .ifEmpty { MonstersStrings.TITLE }

/** The monster page's test tags (iOS accessibility identifiers). */
object MonsterDetailTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "monsters.detail"
    const val NOT_REACHED: String = "monsters.detail.notReached"
    const val FACTS: String = "monsters.detail.facts"
    const val GOAL: String = "monsters.detail.goal"

    /** The drops' row: one TalkBack stop, an "Open <item>" action per chip. */
    const val DROPS: String = "monsters.detail.drops"

    /** A spawn row: `monsters.detail.spawn.<index>`. */
    fun spawn(id: Int): String = "monsters.detail.spawn.$id"

    /** A drop chip, drawn for touch: `monsters.detail.drop.<item id><note>`. */
    fun drop(chip: MonsterDropChip): String = "monsters.detail.drop.${chip.id}"

    /** What TalkBack reads for the drops' row (iOS `MonsterDropsRowView.label`). */
    fun dropsLabel(chips: List<MonsterDropChip>): String =
        tr("Drops: %@", chips.joinToString(", ") { chip -> chip.note?.let { "${chip.title} ($it)" } ?: chip.title })
}

/**
 * A monster's page, `monster/{id}` on any tab (ASV-304): iOS `MonsterDetailView`, `MonsterDetailContent`,
 * `MonsterSpawnRowView` and `MonsterDropsRowView` (`Packages/MonstersFeature/Sources/MonstersFeature/
 * MonstersViews.swift:300-391`, `MonstersFeature.swift:83-87, 176-195` at `034ccf35`) over ASV-302's
 * [MonsterDetailModel]. The bar is the monster's name with the farm line; then "Not reached yet" (a centred row, only
 * when every place it lives is out of the farm's reach), the facts card (stats, description, the kill goal's line),
 * "Where it spawns" (a Mines row opens the Cave Guide's floor through [showCaveFloor] and names the action "Open floor
 * 31", with the chevron; any other row has no tap and no mark; with no [showCaveFloor] no row has one) and "Drops" (one
 * chip per drop: "Name 9.5%" and the condition of a conditional one; a chip opens its item on this tab).
 *
 * Read-only: nothing is written. The source is the Monsters group's when the page is opened above the monster list,
 * else this page's own ([rememberMonstersSource]); the model is this page's. An id the table lacks shows the bar
 * "Monsters" over the backdrop alone: iOS falls back to the Monsters root, but that root is a Checklists-only route
 * and this page is on every tab, so it shows its own empty page, as `book/{id}` does.
 */
@Composable
fun MonsterDetailScreen(
    deps: ChecklistsDependencies,
    id: String,
    modifier: Modifier = Modifier,
    /** The host's way to a Mines floor in the Cave Guide (iOS `showCaveFloor`); null: no spawn row takes a tap. */
    showCaveFloor: ((area: String, floor: Int) -> Unit)? = null,
) {
    val source = rememberMonstersSource(deps)
    val farmName = rememberShellFarmName()
    val scope = rememberCoroutineScope()
    // The latest callback, so a route that rebuilds its lambda does not rebuild the model; whether there is one decides it.
    val currentShow by rememberUpdatedState(showCaveFloor)
    val opensFloors = showCaveFloor != null
    val model = remember(source, id, deps, opensFloors) {
        source?.let { monsters ->
            MonsterDetailModel.of(id, monsters, scope, if (opensFloors) { area, floor -> currentShow?.invoke(area, floor) } else null)
        }?.also { it.openItem = deps.openItem }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                model?.title ?: if (source == null) monsterTitleFromId(id) else MonstersStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (model != null) {
                val state by model.state.collectAsState()
                if (state.isLoaded) MonsterDetailContent(model, state, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/** Facts, the kill goal, "Where it spawns" and "Drops", top to bottom (iOS `MonsterDetailContent`). */
@Composable
private fun MonsterDetailContent(model: MonsterDetailModel, state: MonsterDetailState, modifier: Modifier = Modifier) {
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    Column(modifier.verticalScroll(rememberScrollState()).clearOfAskBubble().testTag(MonsterDetailTags.SCREEN)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier.stardewRowInset().padding(vertical = StardewSpace.m),
        ) {
            if (state.isNotReached) {
                StardewCenteredRow(MonsterText.NOT_REACHED, Modifier.testTag(MonsterDetailTags.NOT_REACHED))
            }
            StardewCard(Modifier.testTag(MonsterDetailTags.FACTS)) {
                Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs), modifier = Modifier.fillMaxWidth()) {
                    Text(model.factsText, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
                    Text(model.description, style = body)
                    state.goalText?.let { Text(it, style = body, modifier = Modifier.testTag(MonsterDetailTags.GOAL)) }
                }
            }
        }
        if (model.spawnRows.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(MonsterDetailModel.SPAWNS_TITLE))
            Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
                model.spawnRows.forEach { row ->
                    // iOS `MonsterSpawnRowView`: a row with a floor opens it and names the action (the chevron, a
                    // button); any other shows the area alone, no tap and no mark (accessory none).
                    val action = row.actionName
                    if (action != null) {
                        StardewRow(
                            title = row.title,
                            onOpen = { model.openSpawn(row) },
                            actions = listOf(CustomAccessibilityAction(action) { model.openSpawn(row); true }),
                            modifier = Modifier.testTag(MonsterDetailTags.spawn(row.id)),
                        )
                    } else {
                        StardewRow(
                            title = row.title,
                            accessory = StardewRowAccessory.None,
                            modifier = Modifier.testTag(MonsterDetailTags.spawn(row.id)),
                        )
                    }
                }
            }
        }
        if (model.dropChips.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(MonsterDetailModel.DROPS_TITLE))
            MonsterDrops(model.dropChips, onOpen = model::openDrop, modifier = Modifier.stardewRowInset())
        }
        Box(Modifier.padding(bottom = StardewSpace.xl))
    }
}

/**
 * The drops (iOS `MonsterDropsRowView`): one row of chips on the row glass, one TalkBack stop that names each drop and
 * its condition, with an "Open <item>" action per chip; the chips stay for touch.
 */
@Composable
private fun MonsterDrops(chips: List<MonsterDropChip>, onOpen: (MonsterDropChip) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier
            .padding(vertical = KillGoalsMetric.gap / 2)
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceRow)
            .testTag(MonsterDetailTags.DROPS)
            .semantics(mergeDescendants = true) {
                contentDescription = MonsterDetailTags.dropsLabel(chips)
                customActions = chips.map { chip -> CustomAccessibilityAction(chip.actionName) { onOpen(chip); true } }
            }
            .padding(StardewSpace.xs),
    ) {
        chips.forEach { chip ->
            MonstersChip(chip.title, Modifier.testTag(MonsterDetailTags.drop(chip)), note = chip.note) { onOpen(chip) }
        }
    }
}
