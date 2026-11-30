# ASV-205: Port the Museum list model over the farm's donations

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Museum
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumItem.swift:7-99` (categories in order mineral, lostBook, artifact; `sectionTitle`; `plankIconName` `Diamond`/`Artifact`/`Lost Book`); `MuseumViewModel.swift:6-95` (kind filter not stored, `items(in:)`, `summary`, `plank`, `emptyState`, `current`, `toggle`); `MuseumListViewController.swift:20-48` (`listID = "museum"`, `kindSectionTitle = "Kind"`, pill rows Completed then Kind), `:97-110` (Kind choices "All" first); tests `MuseumFeatureTests.swift`, `MuseumDisplayOptionsTests.swift`.

## Scope

- `…/checklists/museum/MuseumModel.kt` (new):
  - Rows from `Museum.json` (`GuideData.museum()`), donated from `museum` (entity = `Museum.json` row id, ASV-008; shared domain).
  - `MuseumCategory` MINERAL, LOST_BOOK, ARTIFACT (table `kind` `mineral`/`lostBook`/`artifact`; a row of another kind is dropped, as `CoreSearchEntities` does), section titles "Minerals"/"Lost Books"/"Artifacts", plank icons as iOS.
  - `sections(farm, options, kind, search)`: shown categories (all, or the Kind choice: session-only, "All" default, never saved); rows by in-game order (item id through the graph by name; lost books, which have none, after, A–Z) or A–Z; Hide completed; search by name; a category with no match left out while a search is up.
  - `summary(category)` / `plank(category)`: `Progress(sectionTitle, icon, donated, total)` over the whole category, whatever is hidden.
  - `emptyState`, `current(rowId)`, `toggle(farm, rowId)` via `FarmStore.toggleCompleted(TrackerDomains.MUSEUM, id)`.
  - `detail(rowId or itemId)`: the row for a `Museum.json` id, else the first row whose name maps to that item id through the graph (ASV-200's route contract); its header line "Mineral · 200g" (no price when 0 or absent), locations ("—" when none), description.
  - Menu: `ListDisplayOptionsMenu.saved("museum", …)`, pill rows `[Completed, Kind]`; placeholder "Search donations".

Files: `…/checklists/museum/MuseumModel.kt`, `test/…/checklists/museum/MuseumModelTest.kt`.

## Out of scope

- Screens (ASV-215, 216). Co-op player chip (S6).

## Acceptance criteria

- [x] `MuseumModelTest` (Robolectric, in-memory Room, real tables): 53 minerals, 21 lost books, 42 artifacts (counted from `Museum.json` in the test and asserted equal); donating `artifact:amphibian-fossil` writes `museum` / `artifact:amphibian-fossil` with `playerId = ""` and the Artifacts plank reads `1 / 42`; Hide completed does not change the plank; Kind "Lost Books" shows one section; `detail("(O)…")` for an artifact's item id resolves its row; a lost book's line has no price.
- [x] Ports `MuseumFeatureTests` / `MuseumDisplayOptionsTests` model cases (named in Close-out).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Keys are `Museum.json` row ids, not iOS's names. | ASV-008 fixed the `museum` domain this way (a recorded deviation: iOS keeps a museum service matched by name); every migrated donation uses it. |
| The model is split into `MuseumSnapshot` (pure: `sections`, `rows`, `summary`, `plank`, `emptyState`, `current`, `detail`) read from `MuseumModel.snapshot(farm)`, plus `MuseumModel.sections(farm, …)` and `toggle(farm, rowId)`. | One read of the donations serves every section, plank and detail; the pure snapshot lets the iOS stub-service cases run on iOS's own fixture rows. |
| The session-only Kind choice is a `MutableStateFlow<MuseumCategory?>` the screen owns and passes to `MuseumModel.menu` (Kind section) and `sections`. | iOS keeps `kindFilter` on the view model, never stored; a flow lets the Compose screen redraw on a pill without the menu's `onChange` (which is for saved options). |
| Item ids come only from the graph by name (`ItemGraph.itemNamed`), not `Museum.json`'s own `itemId`. | Ticket text and iOS `itemIDForName`; the test asserts all 95 minerals/artifacts resolve and no lost book does. |
| No custom sorts / High-Low (ASV-208) used. | iOS Museum's sort menu has only In-game order and A–Z (`MuseumDisplayOptionsTests.testThePillsAreMissingThenL17sKind`). |
| `sortedInGameOrder` is a private helper in the model file, not a shared one. | No Kotlin port of iOS `Sequence.sortedInGameOrder` exists yet and a shared file is outside the ticket's Files; a follow-up can hoist it when Fishing/Cooking need it. |

## Close-out

- `MuseumModel.kt`: `MuseumCategory` (raw kind, section title, detail kind word, plank icon), `MuseumEntry`, `MuseumSummary`, `MuseumSection`, `MuseumDetail`, `MuseumSnapshot`, `MuseumModel` (`snapshot`, `sections`, `toggle`, `menu`, `kindSection`, `LIST_ID = "museum"`, `PILL_SECTIONS = [Completed, Kind]`, `SEARCH_PLACEHOLDER = "Search donations"`).
- `MuseumModelTest` (32 cases, Robolectric, in-memory Room, real `Museum.json` and item graph). Ticket cases: table counts 53/21/42 read from the asset; donating `artifact:amphibian-fossil` writes `museum`/`artifact:amphibian-fossil`/`""` and the Artifacts plank reads 1/42; Hide completed leaves the plank; Kind Lost Books is one section; an artifact's `(O)…` item id resolves its row; a lost book's line is "Lost Book".
- Ported iOS `MuseumFeatureTests`: `testTranslator`, `testFilteringAndToggle`, `testSectionsKeepAFixedOrder`, `MuseumDetailLayoutTests.testTheHeaderFramesTheSpriteAndSaysTheKindAndPrice` (header line), `testALostBookKeepsItsOwnDetail`. View-controller cases (row taps, repaint, toggle titles, builders) belong to ASV-215/216.
- Ported iOS `MuseumDisplayOptionsTests`: `testInGameOrderWithinACategoryPutsAnUnresolvedNameLast`, `testLostBooksHaveNoIDAndSortAToZ`, `testAToZDiffersFromInGameOrder`, `testHideCompletedDropsAnItemAndShowingBringsItBack`, `testTheCountsDoNotMoveWhenCompletedRowsAreHidden`, `testHeadersReadAsWordsNotAsTheRawCategory`, `testAnEmptiedSectionKeepsItsMessageAndItsCountWhileTheOthersKeepTheirRows`, `testThePillsAreMissingThenL17sKind`, `testAKindPillShowsThatKindAloneAndStoresNothing`, `testTheMissingPillWritesWhatTheMenuWrote`, `testPlankFractionsAreTheWholeCategorysCount`, `testEachPlankAsksTheHostForLegacysIcon`, `testEachSectionMarksItsFallbackAndOneChangeCountsOne`, `testASearchThatMatchesNothingShowsNoMatchesAndItsTapClearsTheQuery` (model part), `testAListComingBackKeepsWhatItsTwinSaved`. Drawn-cell, sheet-presentation and header-view cases belong to ASV-215.

