# ASV-240: Bind the part-B rows, detail routes, search kinds and Books details in the Checklists nav graph

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-200 |

**Parity row:** `docs/parity/MATRIX.md` → Crafting, Quests + special orders, Secret notes + lost books, Raccoon requests / books / fish ponds (routing for all four)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` — hub rows 222 (Quests), 224 (Secret Notes), 226 (Raccoon Requests), 232 (Crafting), 234 (Books), 264 (Fish Ponds, Farm tab); `craftingDeps` 1066-1080 (friendship unlock → villager on the same stack 1075-1078); `secretNotesDeps` 854-875 (Museum row 867-870); `extrasDeps` 962-979; `openSearchResult` 2180-2203; `domainDetail` Books 2406-2411.

**No shell edit.** ASV-200 is the only S4 ticket that edits `ui/shell/StardewShell.kt` and `ShellHubs.kt`; ASV-240 does not edit `ui/search/SearchRouting.kt` either, but updates `SearchRoutingTest.kt` (shared with ASV-200 and S3 ASV-173: LANES "Files both sprints edit"). This is part B's only edit to `ui/checklists/ChecklistsNavGraph.kt` (claim it at dispatch; part B screen tickets never touch it).

## Scope

Paths under `app/src/main/java/com/pickledgames/stardewvalleyguide/`.

- `ui/checklists/ChecklistsNavGraph.kt` (ASV-200's):
  - The Quests, Secret Notes, Raccoon Requests, Crafting and Books rows' Checklists-tab routes (the slugs ASV-200 gives them) call the part-B feature route functions below instead of `ComingSoonScreen`.
  - `checklistDestinations(tab, …)` also calls the part-B every-tab routes: `crafting/{id}`, `quest/{id}`, `secretNote/{id}`, `book/{id}`, and the Fish Ponds routes `fishPonds`, `fishPonds/list/{kind}`, `fishPonds/pond/{id}` (so they exist on the Farm tab's graph without a shell edit). `fishPonds` replaces ASV-200's placeholder of the same route, which moves into `FishPondsRoutes.kt` (registered once per graph).
  - `ChecklistsRoutes.searchRoute`: `CRAFTING` → `crafting/{recipeId}`, `QUEST` → `quest/{id}`, `SECRET_NOTE` → `secretNote/{id}`, ids from the existing `CraftingSearchProvider.recipeId`, `QuestsSearchProvider.questId`, `SecretNotesSearchProvider.noteId` (iOS 2180-2203).
  - `ChecklistsRoutes.domainRoute`: `Books` → `book/{Books.json id}` for the `Books.json` row whose `itemId` is the item (iOS 2406-2411).
- New part-B route files, each registering its routes with `ComingSoonScreen` naming the feature until its screen ticket (which then edits only that file): `ui/crafting/CraftingRoutes.kt` (`crafting`, `crafting/materials`, `crafting/{id}`), `ui/quests/QuestsRoutes.kt` (`quests`, `quests/orders/{board}`, `quest/{id}`), `ui/secretnotes/SecretNotesRoutes.kt` (`secretNotes`, `secretNote/{id}`), `ui/extras/ExtrasRoutes.kt` (`books`, `book/{id}`, `raccoon`, `raccoon/{id}`), `ui/extras/FishPondsRoutes.kt` (the three Fish Ponds routes). Builders tab-prefixed, arguments `Uri.encode`d, pushed with ASV-200's `ChecklistsDependencies.push(route)`; villagers via `ShellRoutes.villager(tab, name)`; the Museum via ASV-200's `MuseumRoutes`.

## Out of scope

- Real screens (ASV-246…261). Any shell, `ShellHubs.kt` or `SearchRouting.kt` edit.
- **The Farm hub's "Fish Ponds" row binding**: done by ASV-200 (Farm row 7 → `tab/Farm/fishPonds`, with a Coming soon placeholder on that route). ASV-240 only moves the route into `FishPondsRoutes.kt`; ASV-261 puts the screen on it.

## Acceptance criteria

- [x] `PartBChecklistsRoutesTest` (Robolectric): the Quests, Secret Notes, Raccoon Requests, Crafting and Books hub rows open their routes (asserted with `ShellNavigator.currentRoute()`, the back-stack route with its arguments, **never** the screen's text, so a screen ticket never edits this test); the Farm hub's "Fish Ponds" row still opens `tab/Farm/fishPonds`; `crafting/(BC)10`, `quest/a-dark-reagent`, `secretNote/note-1`, `book/price-catalogue` and `fishPonds/pond/goby` push on the Today, Explore and Farm tabs (parentheses round-trip).
- [x] Same test: search results `crafting:(BC)10`, `quest:a-curious-substance`, `secretNote:note-3` open their routes on the searched tab; item detail of `(UNSOURCED)PriceCatalogue` (a `Books.json` row) → "Books details" opens `book/price-catalogue`.
- [x] ASV-200's `ChecklistsNavGraphTest`, `ShellHubsTest`, `ShellActivityTest` and every `shell_*` golden green and unchanged. `SearchRoutingTest` updated only where the routing changes (the CRAFTING, QUEST and SECRET_NOTE rows of its kind table, `SearchRoutingTest.kt:33-36`, now `SearchDestination.Route`); every other case unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Part B binds everything in one edit of `ChecklistsNavGraph.kt`, then one route file per feature. | ASV-200 is the only shell writer (orchestrator, 2026-11-30); screen tickets then edit only their own route file and run in parallel. |
| Fish Ponds' routes registered through `checklistDestinations` (every tab). | Puts them on the Farm graph without a shell edit; only the Farm hub row needs ASV-200's `ShellHubs.kt`. |
| Books' `domainRoute` derives the `Books.json` id from the item id (`ExtrasRoutes.bookId`: `(UNSOURCED)PriceCatalogue` → `price-catalogue`) instead of looking the row up; `PartBChecklistsRoutesTest` pins it against all 26 shipped rows. | `domainRoute` is synchronous and table-free and its caller is the shell (`StardewShell.kt:383`), which this ticket must not edit; every row follows the rule, and only items the tables put in the Books domain (`ItemDomain`) show the button. A future row that breaks the rule fails the test. |
| Every-tab: `crafting/{id}`, `quest/{id}`, `secretNote/{id}`, `book/{id}`, the three Fish Ponds routes. Checklists-only: the five hub rows, `crafting/materials`, `quests/orders/{board}`, `raccoon/{id}`. | As the ticket lists; the Checklists-only pages are reached only from their hub screens. No every-tab route equals a hub row route, so each is registered once per graph. |
| Books and Raccoon Requests both registered by `extrasTabDestinations` (once, on the Books row; the Raccoon row's branch is a no-op). | One route file for both (ticket); registering it from both rows would register every route twice. |
| `ChecklistsStrings` (only `FISH_PONDS`) removed; the title moves to `FishPondsStrings.TITLE`. | The placeholder moved into `FishPondsRoutes.kt`; no other user. |

## Close-out

- Bound the five part-B hub rows and the part-B every-tab routes in `ChecklistsNavGraph.kt`; added `CraftingRoutes.kt`, `QuestsRoutes.kt`, `SecretNotesRoutes.kt`, `ExtrasRoutes.kt` (Books, Raccoon Requests) and `FishPondsRoutes.kt`, each Coming soon until its screen ticket.
- `searchRoute`: CRAFTING, QUEST, SECRET_NOTE now open their routes; `domainRoute`: Books → `book/{id}`.
- Tests: new `PartBChecklistsRoutesTest` (7 tests); `SearchRoutingTest` changed only in its CRAFTING, QUEST, SECRET_NOTE kind rows (now `:41-44`). `ChecklistsNavGraphTest`, `ShellHubsTest`, `ShellActivityTest` and goldens untouched and green.

Files: `…/ui/checklists/ChecklistsNavGraph.kt`; new `…/ui/crafting/CraftingRoutes.kt`, `…/ui/quests/QuestsRoutes.kt`, `…/ui/secretnotes/SecretNotesRoutes.kt`, `…/ui/extras/ExtrasRoutes.kt`, `…/ui/extras/FishPondsRoutes.kt`; tests new `app/src/test/…/ui/checklists/PartBChecklistsRoutesTest.kt`, updated `app/src/test/…/ui/search/SearchRoutingTest.kt`. About 350 lines.
