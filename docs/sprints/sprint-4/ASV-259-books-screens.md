# ASV-259: Build the Books checklist and the book page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-240, ASV-242, ASV-243, ASV-257 |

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

- [ ] `BooksScreenTest`: plank "Books, 0 of 26", sections Power then Skill; Price Catalogue's row opens `item/(UNSOURCED)PriceCatalogue`, its "Books details" opens `book/price-catalogue` with Read unticked; ticking Read there shows the list's box ticked after back.
- [ ] `ExtrasItemGroupTest`: a line with an item is a button that calls `open`; a line without one has no click action.
- [ ] Goldens `books_list_{light,dark}`, `book_detail_light` (a Bookseller book on a Spring farm).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/extras/{BooksListScreen,BookDetailScreen,ExtrasItemGroup}.kt` (new), `…/ui/extras/ExtrasRoutes.kt`; tests `app/src/test/…/ui/extras/{BooksScreenTest,ExtrasItemGroupTest,BooksScreenshotTest}.kt`, goldens. About 350 lines.
