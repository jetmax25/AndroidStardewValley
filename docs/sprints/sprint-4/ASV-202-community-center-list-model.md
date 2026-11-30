# ASV-202: Port the Community Center list model: season, Missing | All, sort and search

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-201 |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterViewModel.swift:15-20` (sort, `showOnlyIncomplete`, `seasonFilter` default All, SVG-152), `:123-209` (`filteredByChoice`, `visibleItems`, `emptyState`, `plank`, `listID`, `seasonExtra`, `pillSections`, `apply`, `seasonSection`, `perform`); `CommunityCenterListViewController.swift:172-212` (`repaint`: a search keeps a bundle whose name matches whole, else the matching rows); `ItemInfoDetailViewController.swift:142-172` (the bundle screen's search over its own rows); tests `CommunityCenterDisplayOptionsTests.swift`, `CommunityCenterFeatureTests.swift`.

## Scope

- `…/checklists/communitycenter/CommunityCenterListModel.kt` (new), pure over ASV-201's `CcRoom`/`CcBundle`:
  - `apply(options: ListDisplayOptions)`: sort (`IN_GAME` via `villagers/CalendarSort.kt` `sortedInGameOrder` by item id, money rows after, A–Z; `ALPHABETICAL` by name), Missing | All (`showCompleted`), season extra `season` (`spring`…`winter`, absent = All).
  - `visibleItems(bundle)`: season keeps items available in that season **or with no season**; Hide completed clears a completed bundle whole; rooms and bundles keep order, only items move.
  - `sections(rooms, search)`: one section per bundle with its visible rows; search keeps a bundle whose name matches whole, else its matching rows; bundles with no row left out.
  - `emptyState(bundles, search)`: `ListEmptyState` resolved as iOS (`AllDone` with Hide completed, `NoMatches` with a season filter or search); `perform(state)`: `AllDone` → show completed, `NoMatches` → clear the season (the screen clears the search first).
  - `plank(bundle)`: `StardewPlankForm.Progress(name, null, completedCount, needed)`, the bundle's own count whatever is hidden.
  - `menu(store)` (placeholder "Search bundle items", iOS `StardewListHeader.swift:270`): `ListDisplayOptionsMenu.saved("communityCenter.items", …)` with a Season section (key `Season`, choices "All seasons"/pill "All" default, then Spring…Winter) and pill rows `[Season, Completed]` (iOS `pillSections`).
- Both the list (ASV-211) and the bundle screen (ASV-212) use this model and the **same** list id, as iOS does.

Files: `…/checklists/communitycenter/CommunityCenterListModel.kt`, `test/…/checklists/communitycenter/CommunityCenterListModelTest.kt`.

## Out of scope

- Composables. Joja and shopping list display options (ASV-203, 204).

## Acceptance criteria

- [x] `CommunityCenterListModelTest`: season Spring keeps Parsnip and every no-season row (count from `Bundles.json`); Hide completed with a finished bundle hides all its rows; search "spring crops" keeps the whole Spring Crops Bundle, search "parsnip" keeps only Parsnip rows; empty states and `perform` as iOS `CommunityCenterDisplayOptionsTests` (ported cases named in Close-out); the saved entry is `communityCenter.items` with extra `season` (JSON string asserted).
- [x] The plank count of a bundle stays `n / needed` with Missing on.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The model is a small stateful class (`apply(options)` sets `options`), as iOS's view model; `menu(store, onChange)` applies every choice before the screen's `onChange`. | Both screens redraw from `onChange`; applying first means they read the new options, as iOS `apply` then `repaint`. |
| Sections are a new `CcSection(bundle, rows)`, not `TrackerSection`. | `TrackerSection` needs `TrackerRow` rows and groups by title; the CC list is one section per bundle keyed by the bundle (its plank, slot header). |
| The bundle screen gets its own `bundleRows(bundle, search)` and `bundleEmptyState(bundle)`. | iOS's bundle screen searches only its rows (the bundle name keeps nothing whole) and shows "No results for …" (not a way-out state) when the search alone empties it; the list's `emptyState(bundles, search)` returns `NoMatches` there (SVG-485). |
| `emptyState(bundles, search)` returns the filters' state when the filters alone leave nothing, else `NoMatches` when the search empties the list. | iOS `repaint`: `emptyState` only when `!unsearched`, else `showsNoResults` drawn as `.noMatches` whose tap clears the search. |
| A saved `season` value this build does not know reads as All seasons. | Same rule as every other extra (`ListDisplayOptions` doc); iOS `GDSeason(rawValue:)` gives nil. |
| `SEARCH_PLACEHOLDER = "Search bundle items"` lives on the model. | One constant for ASV-211 and ASV-212, asserted here (iOS `CommunityCenterFeatureTests` asserts it on the header). |

## Close-out

- `CommunityCenterListModel.kt`: `apply`, `visibleItems`, `sections`, `bundleRows`, `emptyState`, `bundleEmptyState`, `filterEmptyState`, `plank`, `perform`, `menu`, `seasonSection`; constants `LIST_ID` (`communityCenter.items`), `SEASON_EXTRA` (`season`), `SEASON_SECTION_KEY`, `PILL_SECTIONS`, `SEARCH_PLACEHOLDER`. No persisted key or domain changed; `CommunityCenterRooms.kt` untouched.
- `CommunityCenterListModelTest` (29 cases, Robolectric). Ported from iOS `CommunityCenterDisplayOptionsTests`: `testInGameOrderWithinABundlePutsAnUnresolvedNameLast`, `testAToZDiffersFromInGameOrder`, `testRoomsAndBundlesKeepTheirOrder`, `testHideCompletedDropsAnItemAndShowingBringsItBack`, `testHideCompletedClearsACompletedBundleWhole`, `testYearRoundItemsAppearInEverySeason`, `testSeasonFilterKeepsInSeasonAndHidesOffSeasonItems`, `testNoSeasonShowsEverything`, `testAnItemWithNoSeasonStaysVisibleInEverySeason`, `testTheDefaultIsAllSeasonsAndNoRowIsHidden`, `testTheSeasonSectionNamesEverySeasonAndAChoicePersists`, `testAChoiceCarriesToTheNextBundle`, `testTheInlinePillsAreSeasonThenMissingAllAndSortIsInTheSheet`, `testTheCountDoesNotMoveWithHiddenRows`, `testThePlankNamesTheBundleAndItsCount`, `testAStoredSeasonShowsAsItsPillOnTheNextBundleAndClears`, `testAScreenComingBackKeepsWhatItsTwinSaved`, `testCheckingOffTheLastNeededRowLeavesAWayBack`, `testASeasonThatLeavesNothingSaysSoAndTheTapClearsIt`. From `CommunityCenterFeatureTests` (model half): `testTheListsSearchMatchesABundleOrAnItem` (real tables), `testASearchThatMatchesNothingUnderASeasonShowsNoMatchesWhoseTapClearsTheSearch`, `testNoMatchesClearsTheSearchFirstThenTheSeason`, `testTheListsHeaderIsThePatternsAndEachSectionMarksItsFallback`, `testTheBundleScreensSearchThatMatchesNothingSaysSo`. From `CommunityCenterRemixTests.testTheSavedKeysAreTheFrozenLiterals`: the `listID` / `seasonExtra` half (the domain half is in `CommunityCenterSlotsTest`).
- Not ported (UI, ASV-211/212): Report/bar placement, drawn header at 375, tap-acts-on-drawn-row, Details at accessibility sizes, stacked-row accessibility.
- Real-table cases: Spring keeps Parsnip and every no-season row on a standard and a remixed farm (expected count summed from `Bundles.json`); a finished Quality Crops Bundle (3 of 4) hides all its rows with Missing; "spring crops" keeps the whole Spring Crops Bundle, "parsnip" keeps only Parsnip rows; the plank stays `n / needed` with Missing on.
- The saved entry asserted as the JSON string `{"sort":"inGame","showCompleted":true,"extras":{"season":"spring"}}` under `communityCenter.items`.
