package com.pickledgames.stardewvalleyguide.ui.secretnotes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNoteDetailModel
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNoteDetailState
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNoteRewardRow
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** A note page's test tags (iOS accessibility identifiers). */
object SecretNoteDetailMetric {
    const val SCREEN: String = "secretNotes.detail"
    const val FOUND_TAG: String = "secretNotes.detail.found"
    const val SOLVED_TAG: String = "secretNotes.detail.solved"
    const val HINT_TAG: String = "secretNotes.detail.hint"
    const val SOLUTION_TAG: String = "secretNotes.detail.solution"
    const val REVEAL_TAG: String = "secretNotes.detail.reveal"
    const val VILLAGERS_TAG: String = "secretNotes.detail.villagers"

    /** A reward's row: `secretNotes.reward.<item id>`. */
    fun rewardTag(itemId: String): String = "secretNotes.reward.$itemId"

    /**
     * A reward's sprite: its item's sprite key in [items], by id only; null (the blank frame) for an id with none, even
     * when the reward's name is an asset's (iOS `ItemSpriteLookup`, ASV-334).
     */
    fun sprite(row: SecretNoteRewardRow, items: ItemGraph?): String? = items?.item(row.itemId)?.spriteKey
}

/**
 * One note's page (ASV-255) at `secretNote/{id}` on [tab]: iOS `SecretNoteDetailView` / `SecretNoteDetailContent`
 * (`Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesViews.swift:89-146`,
 * `SecretNotesFeature.swift:152-170` at `034ccf35`) over ASV-254's [SecretNoteDetailModel]. Under the bar (the note's
 * title), the "Found" box, the "Solved" box once found, the "Hint" plank over the hint's card, the "Solution" plank over
 * the solution's card or "Reveal solution", then, while the solution shows, the "Rewards" plank over a row per item
 * (each opens the item) and the "Villagers" plank over their names.
 *
 * The page's model lives in this page's own back-stack entry ([rememberSecretNoteDetailModel]): a reward's item pushed
 * over the page and Back keep the reveal; leaving the page clears it, so the next visit hides the solution again. The
 * reveal is never stored. The boxes write in place ([launchEdit]) and never leave the page, as iOS.
 *
 * The source is the screen group's when the page was opened from the list ([rememberSecretNotesSource]), else the
 * page's own. An id the table lacks shows the notes list in its place, on [tab] (iOS `openSearchResult`, unknown id →
 * the list, `AppShellCoordinator.swift:2198-2203`).
 */
@Composable
fun SecretNoteDetailScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val source = rememberSecretNotesSource(deps)
    if (source == null) {
        // The tables are still being read: the backdrop only.
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val model = rememberSecretNoteDetailModel(source, deps.listDisplayOptions, id)
    if (model == null) {
        SecretNotesListScreen(deps, tab, modifier)
        return
    }
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    val sprite = remember(source) { { row: SecretNoteRewardRow -> SecretNoteDetailMetric.sprite(row, source.items) } }
    SecretNoteDetailContent(
        title = model.title,
        hint = model.hint,
        state = state,
        sprite = sprite,
        onToggleFound = { scope.launchEdit { model.toggleFound() } },
        onToggleSolved = { scope.launchEdit { model.toggleSolved() } },
        onReveal = model::reveal,
        onOpenReward = { reward -> deps.openItem(reward.itemId) },
        modifier = modifier,
    )
}

/**
 * The page's drawing over one [state] (split from [SecretNoteDetailScreen] so goldens hand it over). Nothing below the
 * bar until the farm's flags were read once.
 */
@Composable
internal fun SecretNoteDetailContent(
    title: String,
    hint: String,
    state: SecretNoteDetailState,
    sprite: (SecretNoteRewardRow) -> String?,
    onToggleFound: () -> Unit,
    onToggleSolved: () -> Unit,
    onReveal: () -> Unit,
    onOpenReward: (SecretNoteRewardRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s))
            if (!state.isLoaded) return@Column
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .testTag(SecretNoteDetailMetric.SCREEN)
                    .padding(horizontal = StardewSpace.l),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    StardewRow(
                        title = SecretNoteDetailModel.FOUND_TITLE,
                        isChecked = state.isFound,
                        accessory = StardewRowAccessory.InPlace,
                        onToggle = onToggleFound,
                        onOpen = onToggleFound,
                        modifier = Modifier.testTag(SecretNoteDetailMetric.FOUND_TAG),
                    )
                    if (state.canMarkSolved) {
                        StardewRow(
                            title = SecretNoteDetailModel.SOLVED_TITLE,
                            isChecked = state.isSolved,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = onToggleSolved,
                            onOpen = onToggleSolved,
                            modifier = Modifier.testTag(SecretNoteDetailMetric.SOLVED_TAG),
                        )
                    }
                }
                StardewPlank(StardewPlankForm.Plain(SecretNoteDetailModel.HINT_TITLE))
                StardewFactCard(listOf(hint), Modifier.testTag(SecretNoteDetailMetric.HINT_TAG))
                StardewPlank(StardewPlankForm.Plain(SecretNoteDetailModel.SOLUTION_TITLE))
                val solution = state.visibleSolution
                if (solution != null) {
                    StardewFactCard(listOf(solution), Modifier.testTag(SecretNoteDetailMetric.SOLUTION_TAG))
                } else {
                    StardewButton(
                        title = SecretNoteDetailModel.REVEAL_TITLE,
                        onClick = onReveal,
                        modifier = Modifier.testTag(SecretNoteDetailMetric.REVEAL_TAG),
                    )
                }
                if (state.rewards.isNotEmpty()) {
                    StardewPlank(StardewPlankForm.Plain(SecretNoteDetailModel.REWARDS_TITLE))
                    Column(Modifier.fillMaxWidth()) {
                        state.rewards.forEach { reward ->
                            StardewRow(
                                title = reward.name,
                                sprite = sprite(reward),
                                showsSprite = true,
                                accessory = StardewRowAccessory.Opens,
                                onOpen = { onOpenReward(reward) },
                                modifier = Modifier.testTag(SecretNoteDetailMetric.rewardTag(reward.itemId)),
                            )
                        }
                    }
                }
                val villagers = state.villagersText
                if (villagers != null) {
                    StardewPlank(StardewPlankForm.Plain(SecretNoteDetailModel.VILLAGERS_TITLE))
                    StardewFactCard(listOf(villagers), Modifier.testTag(SecretNoteDetailMetric.VILLAGERS_TAG))
                }
                Spacer(Modifier.height(StardewSpace.xl))
            }
        }
    }
}

/**
 * Where a note's page keeps its one [SecretNoteDetailModel]: a [ViewModel] in the page's own back-stack entry, whose
 * [viewModelScope] is the model's scope. It ends when the page is popped (a new visit gets a new model, so the reveal
 * is gone), and outlives a reward's item pushed over the page. [model] is null for an id the table lacks.
 */
internal class SecretNoteDetailHolder(
    noteId: String,
    source: SecretNotesSource,
    displayOptions: ListDisplayOptionsStore,
) : ViewModel() {
    val model: SecretNoteDetailModel? = SecretNoteDetailModel.of(noteId, source, displayOptions, viewModelScope)
}

/**
 * The page's model for note [id] over [source] (null for an id the table lacks), held in the calling page's own entry
 * ([SecretNoteDetailHolder]). The holder is looked up once and remembered, so a recomposition while the page animates
 * out (its entry already popped) never touches the entry's store again.
 */
@Composable
internal fun rememberSecretNoteDetailModel(
    source: SecretNotesSource,
    displayOptions: ListDisplayOptionsStore,
    id: String,
): SecretNoteDetailModel? {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "A note's page needs a ViewModelStoreOwner" }
    val holder = remember(owner, source, displayOptions, id) {
        val factory = viewModelFactory { initializer { SecretNoteDetailHolder(id, source, displayOptions) } }
        ViewModelProvider.create(owner, factory)["$DETAIL_KEY/$id", SecretNoteDetailHolder::class]
    }
    return holder.model
}

private const val DETAIL_KEY = "secretNotes/detail"
