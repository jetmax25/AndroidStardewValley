package com.pickledgames.stardewvalleyguide.ui.animals

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.pickledgames.stardewvalleyguide.animals.AnimalDetailModel
import com.pickledgames.stardewvalleyguide.animals.AnimalDetailState
import com.pickledgames.stardewvalleyguide.animals.AnimalProductRow
import com.pickledgames.stardewvalleyguide.animals.AnimalsText
import com.pickledgames.stardewvalleyguide.animals.RosterEntry
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A farm animal type's page, `animal/{typeId}` on any tab (ASV-468): iOS `AnimalsFeatureFactory.makeDetail(animalID:)`
 * and `AnimalDetailHostingController` / `AnimalDetailView` / `AnimalDetailContent`
 * (`Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalsFeature.swift`, `AnimalsViews.swift` at `034ccf35`) over
 * ASV-466's [AnimalDetailModel]. Search opens it (`animal:<id>`), on the searched tab. The bar is the type's name
 * alone (iOS sets only `title`); then the page ([AnimalPage]).
 *
 * - The tables are the page's own ([rememberAnimalPageHolder], A18): search pushes the page with no Animals group
 *   under it, and it reads no list. While they load, the backdrop alone; then the bar alone until the farm's Artisan is
 *   read. The model is this visit's, on the page's scope (A14).
 * - "Lives in: Coop" pushes the building's Buildings page on [tab] ([BuildingsRoutes.upgrade], LANES rule 5); a product
 *   row opens its item on [tab] ([FarmDependencies.openItem]).
 * - Artisan stays on the page, as iOS reloads in place (DECISIONS A12): the tap is an edit a quick Back press cannot
 *   cancel ([launchEdit], A13); the model flips the stored value for the player viewed at the tap (A20), and the switch
 *   follows the store. This screen reads no viewed player.
 * - An id the tables do not hold draws the Animals root in place, on this route ([AnimalsRootInPlace]; iOS
 *   `openSearchResult`: "an id the table no longer holds falls back to Animals").
 *
 * No Report button: iOS's animal detail is not a `ReportableScreen` (LANES rule 7). No co-op item until ASV-481.
 */
@Composable
fun AnimalPageScreen(deps: FarmDependencies, tab: ShellTab, typeId: String, modifier: Modifier = Modifier) {
    val holder = rememberAnimalPageHolder(deps)
    val tables by holder.tables.collectAsState()
    val loaded = tables
    if (loaded == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val player = rememberChecklistPlayer()
    val scope = rememberCoroutineScope()
    val currentDeps by rememberUpdatedState(deps)
    val model = remember(loaded, typeId, deps.farmStore, player, tab) {
        AnimalDetailModel.of(
            RosterEntry.Kind.ANIMAL, typeId, entryId = null, loaded.book, loaded.catalog, deps.farmStore, player, scope,
            openItem = { id -> currentDeps.openItem(id) },
            showBuilding = { ref -> currentDeps.push(animalBuildingRoute(tab, ref)) },
        )
    }
    if (model == null) {
        AnimalsRootInPlace(deps, tab, modifier)
        return
    }
    AnimalPageFrame(
        model = model,
        graph = loaded.graph,
        onArtisan = { scope.launchEdit { model.flipArtisan() } },
        onRemove = {},
        modifier = modifier,
    )
}

/**
 * A roster entry's page, `animals/entry/{uuid}` on any tab (ASV-468): iOS `AnimalsFeatureFactory.makeDetail(entry:)`,
 * the type's page titled by the entry's name ("Clucky", "White Cow ×2"), with the type's name on the fact card when it
 * differs, plus "Edit" (it pushes `animals/edit/{uuid}` on [tab]) and "Remove animal".
 *
 * - The tables are the Animals group's when the page is pushed over My animals on [tab] ([rememberAnimalsSource] and
 *   its [AnimalsSourceHolder.pageTables]), else the page's own entry's (A18). While they load and until the entry is
 *   read, the backdrop alone (the bar's title is the entry's name, not known before). The model is this visit's
 *   ([AnimalDetailModel.ofEntry]): a page drawn again after its form closed reads the entry again.
 * - **One way out.** "Remove animal" acts once per visit and only while the page is in front
 *   ([rememberToggleThenGoBack]'s guard: a second tap, or a tap during the exit fade, does nothing, A12); its write is
 *   an edit Back cannot cancel ([launchEdit]). The page leaves through [AnimalsLeave] alone: the model's `onRemoved`
 *   and its `isRemoved` (the entry removed elsewhere, or another farm current) both only ask, and the one Back runs
 *   once, when the page is in front. The bar keeps the entry's last name while it leaves.
 * - An entry the current farm does not hold when the page opens (removed on another tab, or a row tapped as it was
 *   removed) draws the Animals root in place, on this route ([AnimalsRootInPlace]): no stale page, no crash. iOS
 *   pushes nothing there (`AnimalsFeature.swift`, `openEntry`'s `guard`); Android's route is already pushed.
 *
 * No Report button (LANES rule 7); no co-op item until ASV-481.
 */
@Composable
fun AnimalEntryPageScreen(deps: FarmDependencies, tab: ShellTab, entryId: String, modifier: Modifier = Modifier) {
    val holder = rememberAnimalsSource(deps, tab)
    val tables by holder.pageTables.collectAsState()
    val loaded = tables
    val player = rememberChecklistPlayer()
    val scope = rememberCoroutineScope()
    val currentDeps by rememberUpdatedState(deps)
    val visit by produceState<AnimalEntryVisit?>(null, loaded, entryId, deps.farmStore, player, tab) {
        value = loaded?.let { tables ->
            val leave = AnimalsLeave()
            val model = AnimalDetailModel.ofEntry(
                entryId, tables.book, tables.catalog, deps.farmStore, player, scope,
                openItem = { id -> currentDeps.openItem(id) },
                showBuilding = { ref -> currentDeps.push(animalBuildingRoute(tab, ref)) },
            )
            model?.openEditor = { currentDeps.push(AnimalsRoutes.edit(tab, entryId)) }
            model?.onRemoved = leave::ask
            AnimalEntryVisit(model, leave)
        }
    }
    val shown = visit
    val model = shown?.model
    when {
        loaded == null || shown == null -> Box(modifier.fillMaxSize().stardewBackground())
        model == null -> AnimalsRootInPlace(deps, tab, modifier)
        else -> {
            // The entry gone (removed here or elsewhere, another farm current): ask to leave. `onRemoved` asks too;
            // the page goes back once whichever came first.
            LaunchedEffect(shown) {
                model.state.first { it.isLoaded && it.isRemoved }
                shown.leave.ask()
            }
            AnimalsLeaveEffect(shown.leave)
            // The helper's once-per-visit and in-front guard; leaving is the model's `onRemoved`, not the helper's.
            val removeOnce = rememberToggleThenGoBack(scope) {}
            AnimalPageFrame(
                model = model,
                graph = loaded.graph,
                onArtisan = { scope.launchEdit { model.flipArtisan() } },
                onRemove = { removeOnce { model.remove() } },
                modifier = modifier,
            )
        }
    }
}

/** One visit of an entry's page: its model (null when the farm does not hold the entry) and its one way out. */
private class AnimalEntryVisit(val model: AnimalDetailModel?, val leave: AnimalsLeave)

/** "Lives in" opens the building's page on the tab the animal's page is on (iOS `showBuilding`). */
internal fun animalBuildingRoute(tab: ShellTab, ref: UpgradeRef): String = BuildingsRoutes.upgrade(tab, ref)

/**
 * A screen's one way out after a write (the form's save, the page's remove): the model's callback only [ask]s, any
 * number of times; [AnimalsLeaveEffect] then goes back at most once ([claim]).
 */
internal class AnimalsLeave {
    private val asked = CompletableDeferred<Unit>()
    private val left = AtomicBoolean(false)

    /** The screen should leave. Safe to call twice, and from a write that outlives the screen. */
    fun ask() {
        asked.complete(Unit)
    }

    suspend fun await() = asked.await()

    /** True the first time only. */
    fun claim(): Boolean = left.compareAndSet(false, true)
}

/**
 * Goes back (iOS `popViewController`, through the activity's Back as every page does) once [leave] was asked, and
 * only once this screen is in front (`RESUMED`): a screen already leaving (its entry popped by a Back press before the
 * write finished) is never `RESUMED` again, so its late callback cannot pop the screen beneath; a screen covered or in
 * the background leaves when it is back in front.
 */
@Composable
internal fun AnimalsLeaveEffect(leave: AnimalsLeave) {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(leave, lifecycle, dispatcher) {
        leave.await()
        lifecycle.withResumed { if (leave.claim()) dispatcher?.onBackPressed() }
    }
}

/** The bar and the page under it; the page waits for the farm's read, so nothing below the bar jumps. */
@Composable
private fun AnimalPageFrame(
    model: AnimalDetailModel,
    graph: ItemGraph?,
    onArtisan: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by model.state.collectAsState()
    // A type's name is known at once; an entry's name only once its farm is read.
    val barTitle = if (model.entryId == null) model.typeName else state.title.takeIf { state.isLoaded }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            if (barTitle != null) StardewBarTitle(barTitle, Modifier.padding(vertical = StardewSpace.s))
            if (state.isLoaded) {
                AnimalPage(
                    model = model,
                    state = state,
                    graph = graph,
                    onArtisan = onArtisan,
                    onRemove = onRemove,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * The page's column (iOS `AnimalDetailContent`): `space.l` at the sides, `space.m` on top and apart. The title; the
 * fact card (the type's name under an entry's own name, how it is obtained, "Grown in N days · Marnie sells it for
 * Ng"); the rows "Lives in: <building>" (a link when the model can show the building, else plain text), and for an
 * entry "Edit" and "Remove animal"; then, for an animal with products, the "Products" plank, the "Artisan" switch, each
 * product's row (it opens the item) over its card (the condition, then a line per quality) and the Rancher note.
 *
 * The scroll state is made here, inside the loaded branch, so Back to the page finds its place again.
 */
@Composable
internal fun AnimalPage(
    model: AnimalDetailModel,
    state: AnimalDetailState,
    graph: ItemGraph?,
    onArtisan: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .testTag(AnimalPageMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            state.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle).copy(color = StardewTheme.colors.textPrimary),
            modifier = Modifier.semantics { heading() },
        )
        AnimalsFactCard(
            listOfNotNull(model.typeName.takeIf { it != state.title }, model.obtainText, model.factsText),
            Modifier.testTag(AnimalPageMetric.FACTS_TAG),
        )
        Column {
            model.buildingTitle?.let { building ->
                if (model.buildingIsLink) {
                    StardewRow(
                        title = building,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = model::openBuilding,
                        modifier = Modifier.testTag(AnimalPageMetric.BUILDING_TAG),
                    )
                } else {
                    StardewRow(
                        title = building,
                        accessory = StardewRowAccessory.None,
                        modifier = Modifier.testTag(AnimalPageMetric.BUILDING_TAG),
                    )
                }
            }
            if (model.entryId != null) {
                StardewRow(
                    title = AnimalsText.EDIT,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = model::edit,
                    modifier = Modifier.testTag(AnimalPageMetric.EDIT_TAG),
                )
                StardewRow(
                    title = AnimalsText.REMOVE_ANIMAL,
                    accessory = StardewRowAccessory.InPlace,
                    onOpen = onRemove,
                    modifier = Modifier.testTag(AnimalPageMetric.REMOVE_TAG),
                )
            }
        }
        if (state.products.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(AnimalsText.PRODUCTS))
            StardewSwitch(
                title = AnimalsText.ARTISAN,
                checked = state.artisan,
                // The drawn value is not handed over: the model flips the stored one (ASV-497).
                onCheckedChange = { onArtisan() },
                modifier = Modifier.testTag(AnimalPageMetric.ARTISAN_TAG),
            )
            state.products.forEach { product ->
                Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
                    StardewRow(
                        title = product.name,
                        subtitle = product.subtitle,
                        sprite = ItemSprite.of(graph, product.itemId, product.name),
                        showsSprite = true,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = { model.open(product) },
                        modifier = Modifier.testTag(AnimalPageMetric.productTag(product)),
                    )
                    AnimalsFactCard(listOf(product.condition) + product.values.map { it.text })
                }
            }
            AnimalsFactCard(listOf(AnimalsText.RANCHER_NOTE))
        }
    }
}

/**
 * Facts on glass (iOS `AnimalsFactCard`, `AnimalsViews.swift`): [lines] in `body` on one [StardewCard], `space.xs`
 * apart. Each line is its own TalkBack stop, as iOS (its card sets no combined element), so a quality line is read
 * and found by itself.
 */
@Composable
internal fun AnimalsFactCard(lines: List<String>, modifier: Modifier = Modifier) {
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary)
    StardewCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs), modifier = Modifier.fillMaxWidth()) {
            lines.forEach { line -> Text(line, style = style, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

/** The page's tags. */
object AnimalPageMetric {
    const val SCREEN_TAG: String = "animals.detail"
    const val FACTS_TAG: String = "animals.detail.facts"
    const val BUILDING_TAG: String = "animals.detail.building"
    const val EDIT_TAG: String = "animals.detail.edit"
    const val REMOVE_TAG: String = "animals.detail.remove"
    const val ARTISAN_TAG: String = "animals.detail.artisan"

    /** A product row's tag (`animals.detail.product.(O)176`). */
    fun productTag(product: AnimalProductRow): String = "animals.detail.product.${product.id}"
}
