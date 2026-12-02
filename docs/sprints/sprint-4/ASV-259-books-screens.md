# ASV-259: Build the Books checklist and the book page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-240, ASV-242, ASV-243, ASV-257 |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:85-143` (books list, book page), 46-81 (page title, column); `ExtrasFeature.swift:72-92`; `AppShellCoordinator.swift:2406-2411` (item detail "Books details" → the book page); tests `ExtrasScreenTests.swift` (books).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/extras/BooksListScreen.kt`: `StardewTrackerList` with plank "Books", pill row = Kind, sections "Power books" / "Skill books"; a row opens the book's item detail (on the same tab), whose "Books details" (ASV-240's `domainRoute`) opens the page.
- `ui/extras/BookDetailScreen.kt`: title; Read box with "Power book"/"Skill book" subtitle; "What it does", "Bookseller" (when sold there), "Where to find" fact cards.
- `ui/extras/ExtrasItemGroup.kt`: a plank and its item lines (an item line opens its item, a text line is static; iOS `ExtrasViews.swift:27-43`), used by the request page (ASV-260) and the pond page (ASV-261).
- `ui/extras/ExtrasRoutes.kt`: `books` and `book/{id}` render these.

## Out of scope

- Raccoon screens (ASV-260, same graph file, after this).

## Acceptance criteria

- [x] `BooksScreenTest`: plank "Books, 0 of 26", sections Power then Skill; Price Catalogue's row opens `item/(UNSOURCED)PriceCatalogue`, its "Books details" opens `book/price-catalogue` with Read unticked; ticking Read there shows the list's box ticked after back.
- [x] `ExtrasItemGroupTest`: a line with an item is a button that calls `open`; a line without one has no click action.
- [x] Goldens `books_list_{light,dark}`, `book_detail_light` (a Bookseller book on a Spring farm).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The Books row's route sits in a nested graph `tab/Checklists/books/group` whose back-stack entry holds a `BooksSourceHolder` ViewModel (`viewModelScope` = the one `BooksSource`'s scope), remembered through `rememberBooksSource` as Quests' holder. `book/{id}` looks the group up and uses it when the list is below it on the stack; otherwise (another tab, a lone test host) the page's own entry holds a source. The list and page models are per visit / per page (`rememberCoroutineScope`). | Binding note: one source per Extras screen group, page models scoped to their page, `book/{id}` still works from other tabs. The source follows the current farm itself (`forCurrentFarm` re-reads flags and season on a farm switch), so no extra farm-id key is needed. |
| Review of PR #142: `rememberBooksSource` remembers the **holder itself** (`ViewModelProvider.create(owner, viewModelFactory { … })[BooksSourceHolder.KEY, …]` inside `remember(deps, local)`), as ASV-253's `rememberQuestsSource`, so no recomposition reads the group entry's store again. Pinned by `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` (an owner that counts reads and throws once destroyed; the old per-recomposition `viewModel(...)` read it 7 times) plus the shell case `openedFromTheList_thenTheGroupPopped_theHolderIsNotReadAgain`. | Navigation throws when a destroyed entry's ViewModels are read, and a page still recomposes while it fades out after its group's entry was popped. In Robolectric the group entry stays `CREATED` through the fade, so the shell test alone cannot reproduce the throw; the fake owner pins the behavior deterministically. |
| ASV-240's placeholder `ui.extras.ExtrasStrings` renamed `ExtrasScreenStrings` (bar titles `BOOKS`, `RACCOON`). | It clashed by name with ASV-256's `extras.ExtrasStrings`; renaming the UI one keeps the models file untouched (same fix as ASV-252's `QuestsScreenStrings`). |
| The item-group composable is `ExtrasItemGroupView(group, tagPrefix, open)` (file `ExtrasItemGroup.kt`), tagging each line `<prefix>.<line id>`. | Avoids the clash with ASV-257's `ExtrasItemGroup` data class (iOS names it `ExtrasItemGroupView` too); `tagPrefix` and `open(line)` keep it general for ASV-260 and ASV-261. |
| The book page's Read stays on the page (no `rememberToggleThenGoBack`); its write is `launchEdit`. The row's tap and its box both toggle. | iOS `BookDetailContent` toggles in place (`onToggle` and `onOpen` both call `toggle()`), with no pop. |
| The list's search and Kind are held in `rememberSaveable` (Kind as its raw value), restored into the visit's model. | Kind is session state in the model (never saved with the list options), so it lasts while the screen is on the back stack, as the search does. |
| An unknown `book/{id}` shows the bar "Books" over the backdrop alone. | iOS `domainDetail` falls back to an empty `UIViewController`. |
| `BooksScreenTest`'s Read-then-back case turns "Relevant now" off for `extras.books` first. | "Relevant now" is on by default and hides a read book (iOS gate G3: relevant = unread); with it off the read book stays and its box shows ticked. |
| No assistant-bubble clearance under the page's column (iOS `ExtrasColumn`); a `space.l` bottom pad instead. | Android has no assistant bubble yet (S9). |

## Close-out

- `BooksListScreen`: bar "Books" + farm line, `StardewTrackerList` over `state.kindRows` (plank counts the kind shown, Kind pill redraws), pills `Kind`, row → `deps.openItem(itemId)` on the Checklists tab, box → `launchEdit { toggle }`.
- `BookDetailScreen`: bar = book name + farm line, page title, Read row ("Power book"/"Skill book"), fact cards "What it does", "Bookseller" (farm season's days, Bookseller books only), "Where to find".
- `ExtrasItemGroupView`: plank + rows; an item line is a button with the arrow calling `open`, a text line is static.
- `ExtrasRoutes.kt`: Books group graph, `book/{id}` → the page, holder + `rememberBooksSource`; Raccoon routes still Coming soon (ASV-260).
- Tests: `BooksScreenTest` (7 cases, shell + `RoomTestDb`), `ExtrasItemGroupTest` (3), `BooksScreenshotTest` (3 goldens).

Files: `…/ui/extras/{BooksListScreen,BookDetailScreen,ExtrasItemGroup}.kt` (new), `…/ui/extras/ExtrasRoutes.kt`; tests `app/src/test/…/ui/extras/{BooksScreenTest,ExtrasItemGroupTest,BooksScreenshotTest}.kt`, goldens. About 350 lines.
