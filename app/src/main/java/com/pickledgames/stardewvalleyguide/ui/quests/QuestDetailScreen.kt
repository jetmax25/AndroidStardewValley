package com.pickledgames.stardewvalleyguide.ui.quests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.quests.QuestDetailModel
import com.pickledgames.stardewvalleyguide.quests.QuestDetailState
import com.pickledgames.stardewvalleyguide.quests.QuestItemRow
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The quest page's test tags (iOS accessibility identifiers). */
object QuestDetailMetric {
    /** The page's scrolling column. */
    const val SCREEN: String = "quests.detail.screen"

    /** The "Completed" box. */
    const val DONE: String = "quests.detail.done"

    /** "Start". */
    const val START: String = "quests.start"

    /** The "Add to to-do" / "Added" button (ASV-431). */
    const val ADD_TO_TODO: String = "quests.add_to_todo"

    /** The About fact card. */
    const val ABOUT: String = "quests.detail.about"

    /** The reward lines' fact card. */
    const val REWARDS: String = "quests.detail.rewards"

    /** The prefix of a requirement or reward row's tag ([ActiveOrdersMetric.itemRowTag]). */
    const val ROW_PREFIX: String = "quests.detail"
}

/**
 * The page of the quest or special order [id] on [tab] (ASV-253), `quest/{id}`: iOS `QuestDetailView`,
 * `QuestDetailContent` and `QuestDetailHostingController` (`Packages/QuestsFeature/Sources/QuestsFeature/
 * QuestsViews.swift:189-254`, `QuestsFeature.swift:177-197` at `034ccf35`) over ASV-250's [QuestDetailModel].
 *
 * The source is the quests group's when the page is pushed over the Quests lists on the Checklists tab, else the
 * page's own ([rememberQuestsSource]); the model is this visit's, so each appearance re-reads the store and the date,
 * as iOS `viewWillAppear` calls `reload()`, and it follows a farm switch with the source. An item row opens the item
 * on [tab]. Writes run as edits a quick Back press cannot cancel ([launchEdit]); none leaves the page, as on iOS.
 * "Add to to-do" (ASV-431) links the current farm's to-dos by `quest:<id>` (iOS `AppShellCoordinator.todoLink(entityId:)`,
 * one to-do store per farm id, [TodoLink.currentFarm]); every tap reaches the store, which dedupes
 * under its lock.
 *
 * An id neither table holds shows the Quests list on [tab] in its place (iOS `AppShellCoordinator.swift:2192-2197`).
 * While the tables load, the backdrop alone.
 */
@Composable
fun QuestDetailScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val source = rememberQuestsSource(deps)
    if (source == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val scope = rememberCoroutineScope()
    val model = remember(source, id) {
        val todoLink = TodoLink.currentFarm(deps.farmStore, QuestDetailModel.todoEntityId(id))
        QuestDetailModel.of(id, source, scope, todoLink)
    }
    if (model == null) {
        QuestsListScreen(deps, tab, modifier)
        return
    }
    val state by model.state.collectAsState()
    val sprite = rememberQuestItemSprite(source)
    QuestDetailContent(
        model = model,
        state = state,
        sprite = sprite,
        toggleDone = { scope.launchEdit { model.toggleDone() } },
        start = { scope.launchEdit { model.start() } },
        complete = { scope.launchEdit { model.complete() } },
        remove = { scope.launchEdit { model.remove() } },
        addToTodo = { scope.launchEdit { model.addToTodo() } },
        openItem = { row -> row.itemId?.let(deps.openItem) },
        modifier = modifier,
    )
}

/**
 * The page's drawing (iOS `QuestDetailContent`), scrolling on the Stardew backdrop: the title (screen title, a
 * heading); the "Completed" box when [QuestDetailState.canToggleDone]; the order's card under way
 * ([ActiveOrdersSection], with its requirements, "Complete" and "Remove") or else "Start" when
 * [QuestDetailState.canStart]; "Add to to-do" / "Added" when [QuestDetailState.addToTodoTitle] is set (iOS
 * `QuestsViews.swift:227-229`, full width as "Start"); plank "About" over the facts; plank "Requirements" over the item rows (not while the
 * card lists them); plank "Rewards" over the reward lines and the reward item rows. Nothing below the title until the
 * farm's progress is read.
 */
@Composable
internal fun QuestDetailContent(
    model: QuestDetailModel,
    state: QuestDetailState,
    sprite: (QuestItemRow) -> String?,
    toggleDone: () -> Unit,
    start: () -> Unit,
    complete: () -> Unit,
    remove: () -> Unit,
    openItem: (QuestItemRow) -> Unit,
    modifier: Modifier = Modifier,
    addToTodo: () -> Unit = {},
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                // ASV-693: no scroll until the progress is read, so the title alone never clamps the restored position.
                .then(if (state.isLoaded) Modifier.verticalScroll(rememberScrollState()).clearOfAskBubble() else Modifier)
                .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l)
                .testTag(QuestDetailMetric.SCREEN),
        ) {
            Text(
                model.title,
                style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
                modifier = Modifier.semantics { heading() },
            )
            if (!state.isLoaded) return@Column
            if (state.canToggleDone) {
                StardewRow(
                    title = QuestDetailModel.DONE_TITLE,
                    isChecked = state.isDone,
                    accessory = StardewRowAccessory.InPlace,
                    onToggle = toggleDone,
                    onOpen = toggleDone,
                    modifier = Modifier.testTag(QuestDetailMetric.DONE),
                )
            }
            val card = state.activeCard
            if (card != null) {
                ActiveOrdersSection(
                    cards = listOf(card),
                    sprite = sprite,
                    complete = { complete() },
                    remove = { remove() },
                    openItem = openItem,
                )
            } else if (state.canStart) {
                StardewButton(
                    QuestDetailModel.START_TITLE,
                    onClick = start,
                    modifier = Modifier.fillMaxWidth().testTag(QuestDetailMetric.START),
                )
            }
            state.addToTodoTitle?.let { title ->
                // The visible words are the spoken name (iOS SVG-414).
                StardewButton(
                    title,
                    onClick = addToTodo,
                    modifier = Modifier.fillMaxWidth().testTag(QuestDetailMetric.ADD_TO_TODO),
                )
            }
            StardewPlank(StardewPlankForm.Plain(QuestDetailModel.ABOUT_TITLE))
            StardewFactCard(state.facts, Modifier.testTag(QuestDetailMetric.ABOUT))
            if (state.showsRequirements) {
                StardewPlank(StardewPlankForm.Plain(QuestDetailModel.REQUIREMENTS_TITLE))
                QuestItemRows(model.requirements, QuestDetailMetric.ROW_PREFIX, sprite, openItem)
            }
            if (model.rewardLines.isNotEmpty() || model.rewardRows.isNotEmpty()) {
                StardewPlank(StardewPlankForm.Plain(QuestDetailModel.REWARDS_TITLE))
                if (model.rewardLines.isNotEmpty()) {
                    StardewFactCard(model.rewardLines, Modifier.testTag(QuestDetailMetric.REWARDS))
                }
                QuestItemRows(model.rewardRows, QuestDetailMetric.ROW_PREFIX, sprite, openItem)
            }
        }
    }
}
