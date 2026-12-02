# ASV-319: Port the Stardrops and Shipping Collection list models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-309, ASV-317 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionLists.swift:12-33` (list ids `perfection.stardrops` "Search stardrops", `perfection.shipping` "Search shipped items"; titles "Stardrops", "Shipping Collection"; planks "Stardrops, n of 7", "Shipped"; words "Computed", "Done"), 86-100 (a computed stardrop: badge "Computed", trailing "Done", no box; a box only when doable today or hand-ticked), 111-125 (shipping: subtitle seasons ", " then "Ginger Island" then "Any flavour", joined " · "; island-only row has no box without the island unless shipped; out-of-season keeps its box, only Relevant now hides it; a row links its item only when the item graph holds it), 133-246 (models; saved: sort, show-completed, Relevant now; refresh on farm change); tests `PerfectionScreenTests.swift` (stardrop box rules, shipping rules, list ids and placeholders, links only held items).

## Scope

Under `…/perfection/`:

- `PerfectionListModels.kt`: `StardropsListModel` and `ShippingListModel` over ASV-241's tracker-list rules (`ui/design/TrackerList.kt`), each with its list id, placeholder, plank, rows, Relevant now (= doable now), toggleable rules and item links; toggles (check-offs) through a trackers parameter of ASV-317's type, never a source of their own: ASV-321 passes the group's `PerfectionSource` (ASV-318), so the lists and the Perfection screen share one source (A14); computed stardrops from ASV-309's counts.

## Out of scope

- Screens (ASV-321).

## Acceptance criteria

- [x] `PerfectionListModelsTest` (`RoomTestDb`): ports the `PerfectionScreenTests` model cases by name: stardrop box rules (Fair, spouse, Krobus, Angler, ticked-not-doable, computed), shipping island and seasonal rules, list ids and placeholders, shipping links only held items; "Stardrops, 0 of 7" on a fresh farm.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The "trackers parameter" is a small interface in this file, `PerfectionListTrackers`: `snapshots()`, `suspend snapshot()` (a fresh read from the store), `toggleStardrop(id)`, `toggleShipped(id)`. ASV-321's adapter: the toggles delegate 1:1 to the merged `PerfectionSource`; `snapshots()` is one `PerfectionListSnapshot.forCurrentFarm` flow built in the group's holder (the source exposes no spouse or museum count); `snapshot()` is a fresh `forCurrentFarm(…).first()`. | Review of #174 round 1 (non-blocking 1): the source's own write names, so ASV-321's adapter is thin and every tick writes through the group's one source (A14); no edit to `PerfectionSource.kt` (ASV-353 holds it). |
| `PerfectionListSnapshot.observe` / `forCurrentFarm` build the read side (ticked stardrops, shipped slots, farm context, spouse, ASV-309's museum and fish `ProgressCount`s); computed stardrops, Krobus's gate and the doable-now rule are ASV-317's functions over it. | One read per list, re-emitted on every write to a domain it reads, so a tick shows without a manual reload (iOS `reload()`); no rule restated. |
| The models own the box's lock: `PerfectionListModels.toggleLock`, one companion-level `Mutex` shared by both lists (as `FriendshipProgress.giftLock`), around a fresh `snapshot()`, the `isToggleable` guard and the toggle. Tests `aDoubleTapOnATickedFairStardropBeforeTheFairUnticksItOnce` and `aDoubleTapOnAShippedIslandOnlyRowWithoutTheIslandUnshipsItOnce` fail with the lock removed (both, at the "re-ticked" assertions) and pass with it. | Review of #174 round 1 (blocking 1): the guard is a read then a write, and ASV-318's merged source has no lock, so a double tap on a row whose box exists only because it is ticked re-ticked it. |
| Rows are `StardropTrackerRow` / `ShippingTrackerRow` (iOS `StardropRow` / `ShippingRow`). | ASV-317 already uses `StardropRow` / `ShippingRow` for the table rows in this package. |
| The shipping model's item tap is `openLinkedItem(itemId)` with the host's `openItem` callback (as `KillGoalsModel.openItem`). | A function and a property both named `openItem` would read ambiguously at the call site. |
| The iOS museum and fish fakes are replaced by the bundled tables' rows ticked in the store (`donate(n)`, `catchEveryFish()`), and `testIslandOnly…`, `testSeasonal…`, `testShippingRowsLink…` use one- or two-row shipping tables like iOS's fixtures. | Same cases over the data the app ships and the real ASV-309 counts. |

## Close-out

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionListModels.kt` (new, 408 lines); `app/src/test/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionListModelsTest.kt` (new, 16 tests, `RoomTestDb`). Ported by iOS name: `testStardropAndShippedFlagsArePerFarm`, `testAlwaysDoableStardropsHaveABoxOnAFreshFarm` (plus "Stardrops, 0 of 7"), `testTheFairStardropWaitsForFall16Year1`, `testTheSpouseStardropNeedsASpouseOrRoommate`, `testKrobusStardropNeedsSixtyDonations`, `testMasterAnglerNeedsGingerIsland`, `testATickedRowKeepsItsBoxWhenNotDoable`, `testComputedStardropsAreDoneWithNoBox`, `testIslandOnlyShippingNeedsGingerIsland`, `testSeasonalShippingFollowsItsSeasons`, `testListIDsAndPlaceholders`, `testShippingRowsLinkOnlyItemsTheGraphHolds`, `testReadingWritesNothing` (the lists' half; the screen's half is ASV-320's); plus the shipping subtitle join and the two double-tap lock tests. Not ported here: the calculator, next-step and rendered-screen cases of `PerfectionScreenTests` (ASV-318, ASV-353, ASV-321). Ticket estimate was about 350 lines.
