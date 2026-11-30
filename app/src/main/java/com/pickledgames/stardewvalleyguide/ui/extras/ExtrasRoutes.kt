package com.pickledgames.stardewvalleyguide.ui.extras

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Books' and Raccoon Requests' routes (ASV-240; iOS `makeBooksScreen`, `makeRaccoonScreen`, `extrasDeps`
 * `AppShellCoordinator.swift:962-979`, `domainDetail`'s Books case `2406-2411`). The Books and Raccoon Requests
 * screen tickets edit only this file to put their screens on these routes; until then each shows Coming soon naming
 * its hub row. Fish Ponds, the third Extras feature, has its own file ([FishPondsRoutes]).
 */

/** Books' and Raccoon Requests' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object ExtrasRoutes {
    const val ID: String = "id"

    /** The Books hub row's screen, on the Checklists tab. */
    val books: String get() = ChecklistsHubRoute.Books.route

    /** The Raccoon Requests hub row's screen, on the Checklists tab. */
    val raccoon: String get() = ChecklistsHubRoute.Raccoon.route

    /** The page of the book [id] (a `Books.json` id: `price-catalogue`), on [tab]. */
    fun book(tab: ShellTab, id: String): String = "${tab.route}/book/${Uri.encode(id)}"

    /** The page of the raccoon request [id] (a `RaccoonRequests.json` id), on the Checklists tab. */
    fun raccoonRequest(id: String): String = "${ChecklistsHubRoute.Raccoon.route}/${Uri.encode(id)}"

    /**
     * The `Books.json` id of the book whose `itemId` is [itemId] (iOS `ExtrasFeatureFactory.bookID(forItem:books:)`),
     * or null for an id that is not a book's form. Every book's item id is `(UNSOURCED)` plus its name in
     * UpperCamelCase, and its row id that name in kebab-case (`(UNSOURCED)PriceCatalogue` → `price-catalogue`,
     * `(UNSOURCED)WayOfTheWindPt1` → `way-of-the-wind-pt-1`); `PartBChecklistsRoutesTest` pins this against every
     * shipped `Books.json` row. Derived rather than looked up because the item screen's domain button builds its
     * route synchronously, with no tables, and only an item the tables already put in the Books domain shows it.
     */
    fun bookId(itemId: String): String? {
        val name = itemId.removePrefix(BOOK_ITEM_PREFIX)
        if (name == itemId || name.isEmpty() || !name.first().isUpperCase() || !name.all { it.isLetterOrDigit() }) {
            return null
        }
        return buildString {
            name.forEachIndexed { index, char ->
                val previous = name.getOrNull(index - 1)
                val boundary = previous != null && (char.isUpperCase() || char.isDigit() != previous.isDigit())
                if (boundary) append('-')
                append(char.lowercaseChar())
            }
        }
    }

    internal fun bookPattern(tab: ShellTab): String = "${tab.route}/book/{$ID}"
    internal val raccoonRequestPattern: String get() = "${ChecklistsHubRoute.Raccoon.route}/{$ID}"

    private const val BOOK_ITEM_PREFIX = "(UNSOURCED)"
}

/** The words this file's placeholders say: the hub rows' titles. English only until the languages ticket (S9, decision D9). */
object ExtrasStrings {
    const val BOOKS: String = "Books"
    const val RACCOON: String = "Raccoon Requests"
}

/** Books' and Raccoon Requests' routes on the Checklists tab only: their hub rows and a raccoon request's page. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.extrasTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(ExtrasRoutes.books) { ComingSoonScreen(feature = ExtrasStrings.BOOKS) }
    composable(ExtrasRoutes.raccoon) { ComingSoonScreen(feature = ExtrasStrings.RACCOON) }
    composable(
        ExtrasRoutes.raccoonRequestPattern,
        arguments = listOf(navArgument(ExtrasRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ExtrasStrings.RACCOON)
    }
}

/** Books' routes on every tab: `book/{id}`, Coming soon "Books". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.extrasDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        ExtrasRoutes.bookPattern(tab),
        arguments = listOf(navArgument(ExtrasRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ExtrasStrings.BOOKS)
    }
}
