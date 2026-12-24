package com.pickledgames.stardewvalleyguide.ui.extras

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
import com.pickledgames.stardewvalleyguide.extras.BookDetailModel
import com.pickledgames.stardewvalleyguide.extras.BookDetailState
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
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
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The book page's test tags (iOS accessibility identifiers). */
object BookDetailTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "extras.book"
    const val READ: String = "extras.book.read"
    const val EFFECT: String = "extras.book.effect"
    const val BOOKSELLER: String = "extras.book.bookseller"
    const val SOURCES: String = "extras.book.sources"
}

/**
 * A book's page, `book/{id}` (ASV-259): iOS `BookDetailView` / `BookDetailContent` and
 * `ExtrasFeatureFactory.makeBookDetail` (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:46-81,
 * 112-143`, `ExtrasFeature.swift:94-99` at `034ccf35`) over ASV-257's [BookDetailModel]. The bar is the book's name with
 * the farm line; then the page title, the Read row (a box, "Power book" / "Skill book" under "Read"; the row's tap
 * toggles too), and the fact cards "What it does", "Bookseller" (the farm season's possible days, only for a book the
 * Bookseller sells) and "Where to find" (one line per source).
 *
 * Read stays on the page, as iOS (no go-back): the write is an edit a quick Back press cannot cancel ([launchEdit]).
 * The source is the books group's when the page is opened above the Books list, else this page's own
 * ([rememberBooksSource]); the model is this page's. An id the table lacks shows the bar "Books" over the backdrop
 * alone, as iOS's empty view controller.
 */
@Composable
fun BookDetailScreen(deps: ChecklistsDependencies, id: String, modifier: Modifier = Modifier) {
    val source = rememberBooksSource(deps)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val scope = rememberCoroutineScope()
    val model = remember(source, id) { source?.let { BookDetailModel.of(id, it, scope) } }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                model?.title ?: ExtrasScreenStrings.BOOKS,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (model != null) {
                val state by model.state.collectAsState()
                if (state.isLoaded) {
                    BookDetailContent(
                        model = model,
                        state = state,
                        onToggle = { scope.launchEdit { model.toggle() } },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** The page's column (iOS `ExtrasColumn` in `ExtrasPage`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
private fun BookDetailContent(
    model: BookDetailModel,
    state: BookDetailState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(BookDetailTags.SCREEN)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
            modifier = Modifier.semantics { heading() },
        )
        StardewRow(
            title = BookDetailModel.READ_TITLE,
            subtitle = model.kindLine,
            isChecked = state.isRead,
            accessory = StardewRowAccessory.InPlace,
            onToggle = onToggle,
            onOpen = onToggle,
            modifier = Modifier.testTag(BookDetailTags.READ),
        )
        StardewPlank(StardewPlankForm.Plain(BookDetailModel.EFFECT_TITLE))
        StardewFactCard(listOf(model.effect), Modifier.testTag(BookDetailTags.EFFECT))
        state.booksellerLine?.let { line ->
            StardewPlank(StardewPlankForm.Plain(BookDetailModel.BOOKSELLER_TITLE))
            StardewFactCard(listOf(line), Modifier.testTag(BookDetailTags.BOOKSELLER))
        }
        if (model.sources.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(BookDetailModel.SOURCES_TITLE))
            StardewFactCard(
                model.sources,
                Modifier.testTag(BookDetailTags.SOURCES),
                // iOS reads the sources as one text joined by line breaks.
                spokenLabel = model.sources.joinToString("\n"),
            )
        }
    }
}
