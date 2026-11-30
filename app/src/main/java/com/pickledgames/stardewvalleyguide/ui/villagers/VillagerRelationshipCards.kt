package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.providers.buildingRows
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.villagers.ChildStageRow
import com.pickledgames.stardewvalleyguide.villagers.MarriageKind
import com.pickledgames.stardewvalleyguide.villagers.MarriageRow
import com.pickledgames.stardewvalleyguide.villagers.VillagerRelationshipModel
import com.pickledgames.stardewvalleyguide.villagers.VillagerRelationshipState
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * The villager detail's friendship and marriage cards (ASV-170), iOS `VillagerRelationshipView` and `MarriageCard`
 * (`Packages/VillagersFeature/Sources/VillagersFeature/VillagerRelationshipViews.swift` at `034ccf35`), drawn as items
 * of the detail's one `LazyColumn` under the Schedule and Events buttons, where iOS `VillagerDetailViewController`
 * inserts its host (`addRelationship`). They drive ASV-175's [VillagerRelationshipModel]; every write is an edit
 * (`setValue` / `setText`), launched with [launchEdit].
 */

/**
 * Runs [edit] so that leaving the page cannot cancel it half-way: it starts at once (undispatched, so a Back press
 * queued behind the tap cannot cancel it before it starts) and runs [NonCancellable], so the composition's scope
 * being cancelled while the store writes does not drop the write. The screen's `rememberCoroutineScope` is only the
 * launcher. iOS writes synchronously on the main thread, so a tap's write always lands there.
 */
internal fun CoroutineScope.launchEdit(edit: suspend () -> Unit): Job =
    launch(start = CoroutineStart.UNDISPATCHED) { withContext(NonCancellable) { edit() } }

/**
 * An item a marriage fact names, as its row shows it (iOS `MarriageItem`). [sprite] is the art's name: the item's
 * `spriteKey`, else its name, as iOS `deps.sprite(id, name)` looks it up; neither the Bouquet nor the Mermaid's Pendant
 * has exported art at `034ccf35`, so their rows draw a blank frame, as on iOS.
 */
@Immutable
data class MarriageItem(val id: String, val name: String, val sprite: String = name)

/**
 * What the marriage card says, worked out from a `Marriage.json` row (iOS `MarriageFacts`, pure so a test reads the
 * words). [itemName] names an item id (`(O)460` → "Mermaid's Pendant"), [buildingName] a `Buildings.json` id
 * (`kitchen` → "Kitchen"); an unknown id shows itself, as on iOS.
 */
@Immutable
class MarriageFacts(
    marriage: MarriageRow,
    itemName: (String) -> String?,
    buildingName: (String) -> String?,
    itemSprite: (String) -> String? = { null },
) {

    /** One line of the card; [item] is the item the line's row opens, if any. */
    @Immutable
    data class Line(val text: String, val item: MarriageItem?)

    /** "Marriage", or "Roommate" for Krobus. */
    val title: String

    val lines: List<Line>

    /** The Children row shows only where children are possible. */
    val offersChildren: Boolean = marriage.children

    /** The card's items, in order: one row each under the card. */
    val items: List<MarriageItem> get() = lines.mapNotNull { it.item }

    init {
        fun item(id: String): MarriageItem {
            val name = itemName(id) ?: id
            return MarriageItem(id, name, itemSprite(id) ?: name)
        }
        val roommate = marriage.kind == MarriageKind.ROOMMATE
        val lines = mutableListOf<Line>()
        val hearts = marriage.datingHearts
        val bouquetId = marriage.datingItemId
        if (hearts != null && bouquetId != null) {
            val bouquet = item(bouquetId)
            lines += Line(VillagerRelationshipStrings.dating(hearts, bouquet.name), bouquet)
        }
        val pendant = item(marriage.proposalItemId)
        lines += Line(VillagerRelationshipStrings.proposal(roommate, marriage.proposalHearts, pendant.name), pendant)
        marriage.requiresBuildingId?.let { building ->
            lines += Line(VillagerRelationshipStrings.first(buildingName(building) ?: building), null)
        }
        lines += Line(VillagerRelationshipStrings.arrival(roommate, marriage.moveInDays), null)
        marriage.patio?.let { lines += Line(VillagerRelationshipStrings.patio(it), null) }
        lines += Line(marriage.dailyBehaviour, null)
        this.title = if (roommate) VillagerRelationshipStrings.ROOMMATE else VillagerRelationshipStrings.MARRIAGE
        this.lines = lines
    }
}

/**
 * What the cards read once from the tables: the villager's `Marriage.json` row (null for anyone but the 12 candidates
 * and Krobus) and its facts, with item names from the item graph and building names from `Buildings.json` (iOS
 * `deps.itemName`, `deps.buildingName`).
 */
@Immutable
class VillagerRelationshipContent(val marriage: MarriageRow?, val facts: MarriageFacts?) {
    companion object {
        suspend fun load(guideData: GuideData, villagerId: String): VillagerRelationshipContent {
            val marriage = VillagerTables(guideData).marriages().firstOrNull { it.villagerId == villagerId }
                ?: return VillagerRelationshipContent(null, null)
            val graph = guideData.itemGraph()
            val buildings = buildingNames(guideData)
            return VillagerRelationshipContent(
                marriage,
                MarriageFacts(
                    marriage,
                    itemName = { graph.item(it)?.name },
                    buildingName = buildings::get,
                    itemSprite = { graph.item(it)?.spriteKey },
                ),
            )
        }

        /** `Buildings.json`'s names by id (iOS `PipelineGuideDataLoader.buildings()`). */
        suspend fun buildingNames(guideData: GuideData): Map<String, String> =
            guideData.buildingRows().associate { it.id to it.name }
    }
}

/**
 * The **Friendship** plank and its cards (iOS `VillagerRelationshipView`'s first half): the hearts stepper ("Hearts: 4
 * of 10", "not set" below 0), and for a marriage row the spouse or roommate status on a card with the selector under
 * it, a row acting in place ("Set as spouse" / "Clear spouse", "roommate" for Krobus).
 */
@Composable
internal fun VillagerFriendshipCards(
    state: VillagerRelationshipState,
    onSetHearts: (Int?) -> Unit,
    onTogglePartner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RelationshipColumn(modifier) {
        StardewPlank(StardewPlankForm.Plain(VillagerRelationshipStrings.FRIENDSHIP))
        StardewHeartsStepper(
            hearts = state.hearts,
            cap = state.cap,
            spokenName = state.heartsName,
            onChange = onSetHearts,
            modifier = Modifier.testTag(VillagerRelationshipTags.HEARTS),
            text = state.heartsText,
        )
        if (state.marriage != null) {
            StardewCard {
                Text(
                    state.partnerStatus,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // A row acting in place, under the card, not in it (iOS gate fix B2).
            StardewRow(
                state.partnerButtonTitle,
                accessory = StardewRowAccessory.InPlace,
                onOpen = onTogglePartner,
                modifier = Modifier.testTag(VillagerRelationshipTags.PARTNER),
            )
        }
    }
}

/**
 * The marriage facts (iOS `MarriageCard`): the plank ("Marriage" / "Roommate"), one card of words (one TalkBack
 * stop), then each item the facts name as its own row with the item's art, which opens the item, then the **Children**
 * row where children are possible.
 */
@Composable
internal fun VillagerMarriageCards(
    facts: MarriageFacts,
    openItem: (String) -> Unit,
    onOpenChildren: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RelationshipColumn(modifier) {
        StardewPlank(StardewPlankForm.Plain(facts.title))
        val words = facts.lines.joinToString("\n") { it.text }
        StardewCard(
            Modifier
                .testTag(VillagerRelationshipTags.MARRIAGE)
                .clearAndSetSemantics { contentDescription = words },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = Modifier.fillMaxWidth()) {
                facts.lines.forEach { line -> Text(line.text, style = StardewTheme.textStyle(StardewTextRole.Body)) }
            }
        }
        facts.items.forEach { item ->
            StardewRow(
                item.name,
                sprite = item.sprite,
                showsSprite = true,
                accessory = StardewRowAccessory.Opens,
                onOpen = { openItem(item.id) },
                modifier = Modifier.testTag(VillagerRelationshipTags.item(item.id)),
            )
        }
        if (facts.offersChildren) {
            StardewRow(
                VillagerRelationshipStrings.CHILDREN,
                accessory = StardewRowAccessory.Opens,
                onOpen = onOpenChildren,
                modifier = Modifier.testTag(VillagerRelationshipTags.CHILDREN),
            )
        }
    }
}

/** iOS's `VStack(spacing: s)` with `.padding(.horizontal, m)`; the top `s` stands for the detail stack's spacing. */
@Composable
private fun RelationshipColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = modifier.fillMaxWidth().padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.s),
    ) { content() }
}

/** The Children screen's card words (iOS `ChildrenView.text(of:buildingName:)`). */
internal object ChildrenText {
    /**
     * The summary, how long the step lasts (the last stage's summary already says it is the last), and for the wait
     * what it needs first, the house upgrade named by [buildingName] (the id when it has no name).
     */
    fun text(stage: ChildStageRow, buildingName: (String) -> String? = { null }): String {
        val parts = mutableListOf(stage.summary)
        stage.days?.let { parts += VillagerRelationshipStrings.lasts(it) }
        stage.requires?.let { needs -> parts += VillagerRelationshipStrings.needs(needs, buildingName(needs.buildingId) ?: needs.buildingId) }
        return parts.joinToString(" ")
    }
}

/** The cards' test tags: iOS's accessibility identifiers. */
object VillagerRelationshipTags {
    const val HEARTS: String = "villager.hearts"
    const val PARTNER: String = "villager.partner"
    const val MARRIAGE: String = "villager.marriage"
    const val CHILDREN: String = "villager.children"

    fun item(id: String): String = "villager.item.$id"

    /** A Children screen card (iOS `children.<id>`). */
    fun childStage(id: String): String = "children.$id"
}

/** The words the cards and the Children screen say. English only until the languages ticket (S9, decision D9). */
object VillagerRelationshipStrings {
    const val FRIENDSHIP: String = "Friendship"
    const val MARRIAGE: String = "Marriage"
    const val ROOMMATE: String = "Roommate"
    const val CHILDREN: String = "Children"

    fun dating(hearts: Int, bouquet: String): String = "Dating: at $hearts hearts, give a $bouquet."

    fun proposal(roommate: Boolean, hearts: Int, pendant: String): String =
        "${if (roommate) ROOMMATE else "Proposal"}: at $hearts hearts, give the $pendant."

    fun first(building: String): String = "First: $building."

    fun arrival(roommate: Boolean, days: Int): String = "${if (roommate) "Moves in" else "Wedding"} $days days after."

    fun patio(patio: String): String = "Patio: $patio"

    fun lasts(days: Int): String = "Lasts $days days."

    fun needs(needs: ChildStageRow.Requirements, building: String): String =
        "Needs: ${needs.spouseHearts} hearts with your spouse, married ${needs.marriedDays} days, the $building " +
            "upgrade. Then a ${needs.chancePercent}% chance each night that your spouse asks; at most " +
            "${needs.maxChildren} children."
}
