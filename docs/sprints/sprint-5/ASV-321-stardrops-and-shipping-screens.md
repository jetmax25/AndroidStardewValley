# ASV-321: Build the Stardrops and Shipping Collection lists

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-319, ASV-320 (`PerfectionRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionListViews.swift:1-105` (both lists on the tracker list), `PerfectionLists.swift:86-125`; tests `PerfectionScreenTests.swift` (rendered lists toggle and open items; titles).

## Scope

- `ui/perfection/StardropsListScreen.kt` and `ui/perfection/ShippingListScreen.kt`: `StardewTrackerList` with bar title + farm line, plank, search, Relevant now; a computed stardrop shows "Computed" and trailing "Done" with no box; a box → `launchEdit { toggle }` (stays); a shipping row with a held item opens it (`deps.openItem`), else no action.
- `ui/perfection/PerfectionRoutes.kt`: `perfection/stardrops` and `perfection/shipping` render these inside ASV-320's Perfection group, handing ASV-319's models the trackers of the group's one `PerfectionSource` (A14), so a tick writes through the same source and Back to the Perfection screen shows the new counts.

## Out of scope

- Shipped status on the item page (iOS also says "Not tracked yet").

## Acceptance criteria

- [x] `PerfectionListsScreenTest` (`RoomTestDb`): tick Old Master Cannoli → "Stardrops, 1 of 7" → Back → the Stardrops row reads "1 / 7"; with Relevant now off, Krobus has no box below 60 donations; shipping: Parsnip's row opens `item/<id>`, an island-only row has no box on a farm without the island; search text survives Back from an item page.
- [x] Goldens `stardrops_list_{light,dark}`, `shipping_list_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| **(a) Adapter** `PerfectionSourceListTrackers` (in `PerfectionRoutes.kt`, built by `PerfectionSourceHolder.listTrackers`): `snapshots()` is one `PerfectionListSnapshot.forCurrentFarm` flow `shareIn` the holder's `viewModelScope`; `snapshot()` is a fresh `forCurrentFarm(…).first()` on a new flow; writes call `PerfectionSource.toggleStardrop` / `toggleShipped`; one `PLAYER_ID` (host) for the source and the lists. | Binding amendment (a), PR #174's contract. |
| The shared snapshot flow uses `WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0)`. | It reads museum and fish counts: no work while only the Perfection screen is open, and a list opened later never starts from an older visit's replay. |
| Farm-switch window **recorded, not fixed**: the guard reads the store's current farm afresh; the write uses `source.farm`'s replay. During a farm switch they could differ for the instant before the source sees the switch. | Making them agree cheaply needs either reading the farm id from `source.farm` (breaks the binding "`forCurrentFarm(…).first()`") or waiting inside the lock for `source.farm` to catch up (can hang the lock if the farm switches twice). A farm switch happens on another screen, so a tap cannot coincide with it in practice. |
| **(b)** Double-tap tests through the real adapter live in a new `PerfectionSourceListTrackersTest` (adapter built by `PerfectionSourceListTrackers.create`, as the holder builds it, over a real `PerfectionSource`). | A model-level test drives two taps at once deterministically; a UI double click does not. File outside the Files line, recorded. |
| **(c)** The holder test is in `PerfectionListsScreenTest` (`thePerfectionScreenAndBothLists_shareTheGroupsOneHolder`). | Review of #191, note 2; the Skills/Books form. |
| **(d)** `PerfectionScreen.kt` (added to Files by the orchestrator): per-row bar as ASV-303's `KillGoalBar` (4 dp, `progressTrack` / `progressFill`), drawn on rows with a count and on the overall card; figure tint `textSuccess` when complete, `textSecondary` for "Unavailable", else `textPrimary`; overall card is "Perfection" + percent on one line (`RowTitle`), bar, caption. Row titles keep `RowTitle`, the figure `RowTitleCompact` (as `StardewRow`'s detail). TalkBack labels unchanged. | Review of #191, note 1. The role table makes all three text tints white in both appearances, so the tint shows no colour difference in the goldens (token parity only). |
| The row bar is feature-local, not a shared component. | Same choice as ASV-303; a shared bar would touch `ui/design` (another lane). |
| A shipping row without a held item toggles its box on tap (no item to open). | iOS `TrackerRowView`: primary = open, else item, else toggle; "else no action" read as "no item action". |
| The lists' tables load with `runCatching`; a failed load shows the bar alone. | As a list whose table is missing; never crashes the group. |

## Close-out

- Files: `…/ui/perfection/{StardropsListScreen,ShippingListScreen}.kt` (new), `…/ui/perfection/PerfectionRoutes.kt` (holder `listTrackers`, adapter, routes), `…/ui/perfection/PerfectionScreen.kt` (amendment (d)); tests `test/…/ui/perfection/{PerfectionListsScreenTest,PerfectionListsScreenshotTest,PerfectionSourceListTrackersTest}.kt`; goldens `stardrops_list_{light,dark}`, `shipping_list_light` (new), `perfection_{light,dark,progress_light}` (re-recorded, checked by eye: bars, one-line overall card, Unavailable rows without a bar).
- `PerfectionListsScreenTest`: 7 tests, 0 failures (Cannoli tick → "Stardrops, 1 of 7" → Back → "1 / 7"; computed stardrop; Krobus no box at 59 donations, box at 60 with Relevant now off; Parsnip → `tab/Checklists/item/(O)24`; Ginger no box without the island; search "Parsnip" survives Back from the item page; holder test).
- `PerfectionSourceListTrackersTest`: 3 tests, 0 failures. Proofs (throwaway, reverted): with `snapshot()` = `shared.first()` both double-tap tests FAIL; with `toggleLock.withLock {` → `run {` in `PerfectionListModels.kt` both FAIL; restored, all pass.
- Planned: Files: `…/ui/perfection/{StardropsListScreen,ShippingListScreen}.kt` (new), `…/ui/perfection/PerfectionRoutes.kt`; tests `test/…/ui/perfection/{PerfectionListsScreenTest,PerfectionListsScreenshotTest}.kt`, goldens. About 400 lines.
