package com.pickledgames.stardewvalleyguide.ui.quests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.quests.ActiveOrderCard
import com.pickledgames.stardewvalleyguide.quests.QuestDetailModel
import com.pickledgames.stardewvalleyguide.quests.QuestItemRow
import com.pickledgames.stardewvalleyguide.quests.QuestsListModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace

/*
 * The orders under way and the requirement rows, shared by the story list, a board's list and the quest page
 * (ASV-253): iOS `ActiveOrdersSection` and `QuestItemRows` (`Packages/QuestsFeature/Sources/QuestsFeature/
 * QuestsViews.swift:52-104` at `034ccf35`).
 */

/** The test tags iOS gives these blocks as accessibility identifiers. */
object ActiveOrdersMetric {
    /** An order's fact card: `quests.active.<id>`. */
    fun cardTag(id: String): String = "quests.active.$id"

    /** A card's "Complete": `quests.complete.<id>`. */
    fun completeTag(id: String): String = "quests.complete.$id"

    /** A card's "Remove": `quests.remove.<id>`. */
    fun removeTag(id: String): String = "quests.remove.$id"

    /** A requirement or reward row: `<prefix>.<rowId>[.<itemId>]`. */
    fun itemRowTag(prefix: String, row: QuestItemRow): String =
        listOfNotNull(prefix, row.id, row.itemId).joinToString(".")
}

/**
 * Requirement and reward rows (iOS `QuestItemRows`): a row with an item shows its sprite ([sprite], an iOS imageset
 * name) and opens it through [open]; one without is static text.
 */
@Composable
fun QuestItemRows(
    rows: List<QuestItemRow>,
    prefix: String,
    sprite: (QuestItemRow) -> String?,
    open: (QuestItemRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        rows.forEach { row ->
            val tag = Modifier.testTag(ActiveOrdersMetric.itemRowTag(prefix, row))
            if (row.itemId != null) {
                StardewRow(
                    title = row.title,
                    sprite = sprite(row),
                    showsSprite = true,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = { open(row) },
                    modifier = tag,
                )
            } else {
                StardewRow(title = row.title, accessory = StardewRowAccessory.None, modifier = tag)
            }
        }
    }
}

/**
 * The orders under way, pinned (gate G2; iOS `ActiveOrdersSection`): the plank "Active special orders", then per
 * [cards] one fact card (name, "board · countdown", due day; one TalkBack stop with the card's spoken label), its
 * requirement rows, then "Complete" ([complete], a check-off) and "Remove" ([remove], an edit) side by side. Nothing
 * when no order is under way.
 */
@Composable
fun ActiveOrdersSection(
    cards: List<ActiveOrderCard>,
    sprite: (QuestItemRow) -> String?,
    complete: (String) -> Unit,
    remove: (String) -> Unit,
    openItem: (QuestItemRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        StardewPlank(StardewPlankForm.Plain(QuestsListModel.ACTIVE_TITLE))
        cards.forEach { card ->
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
                StardewFactCard(
                    lines = listOf(card.title, card.status, card.dueText),
                    spokenLabel = card.accessibilityLabel,
                    modifier = Modifier.testTag(ActiveOrdersMetric.cardTag(card.id)),
                )
                QuestItemRows(card.requirements, ActiveOrdersMetric.cardTag(card.id), sprite, openItem)
                Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                    StardewButton(
                        QuestDetailModel.COMPLETE_TITLE,
                        onClick = { complete(card.id) },
                        modifier = Modifier.weight(1f).testTag(ActiveOrdersMetric.completeTag(card.id)),
                    )
                    StardewButton(
                        QuestDetailModel.REMOVE_TITLE,
                        onClick = { remove(card.id) },
                        modifier = Modifier.weight(1f).testTag(ActiveOrdersMetric.removeTag(card.id)),
                    )
                }
            }
        }
    }
}
