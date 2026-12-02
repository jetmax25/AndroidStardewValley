# ASV-317: Type the Perfection tables, and store stardrops and shipped items

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionTrackers.swift:11, 19` (domains `stardrop`, `shipped`; id = table slug), 48-99 ("doable now" gates: Fair from Fall 16 year 1, spouse or roommate, museum donations ≥ 60 for Krobus, Ginger Island, season, island-only), 129-142 (a stardrop is done when hand-ticked **or** computed: museum collection once donations ≥ max(95, total), Master Angler once every counted fish is caught; Krobus never computed), 165-177 (`ShippedProgress`: shipped ∩ table rows); `PerfectionFeature.swift:163-169` (Great Friends: stored hearts ≥ the table's hearts, nothing stored = 0); `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:61, 64`; GuideData rows for `PerfectionCategories`, `Stardrops`, `ShippingCollection`, `PerfectionFriendship` (`Packages/GuideData/Sources/GuideData/`, grep the type names); tests `PerfectionCalculatorTests.swift` (stardrop and flag cases), `NextBestStepTests.swift` (the 7 gate tests).

## Scope

Under `…/perfection/`:

- `PerfectionRows.kt`: `PerfectionCategoryRow` (id → kind, name, weight, wikiTotal, inGameOrder; 11 rows), `StardropRow` (id, name, gate, festivalId, museumDonations, achievementId, source, inGameOrder; 7), `ShippingRow` (id, itemId, name, anyFlavor, seasons, islandOnly, inGameOrder; 154), `PerfectionFriendshipRow` (villagerId, hearts; 34), via `typedTable`; an unknown category id or gate drops the row.
- `PerfectionTrackers.kt`: `STARDROP = "stardrop"`, `SHIPPED = "shipped"` (per-player; tests on `ProgressScope.of`); toggles are check-offs (`FarmStore.toggleCompleted`); `StardropStatus` (hand-ticked, computed, done) using ASV-309's museum and fish counts **passed in** (this ticket takes them as plain values, so it does not wait on ASV-309); `PerfectionDoableNow` with the seven gates (farm date via `FarmDate`, spouse via `villagers/FriendshipProgress.kt:36` (`spouseId()`), Ginger Island via `FarmContext`); `greatFriendsCount` over the stored hearts (`villagers/FriendshipProgress.kt:48`) and `PerfectionFriendshipRow`.

## Out of scope

- The calculator, next best step (ASV-318), list models (ASV-319), screens. Save-import writes of `shipped` (S6). Co-op (S6).

## Acceptance criteria

- [x] `PerfectionTrackersTest` (`RoomTestDb`): ports `ticking 3 stardrops → 3 / 7`, `museum stardrop computed`, `Krobus never computed`, `Master Angler computed`, `manual toggle`, `domain raw values`, `flags are per farm`, `Great Friends threshold` (cite the iOS names) and the seven `NextBestStepTests` gate tests (none, Fair, spouse, Krobus 60, Master Angler island, island shipping, seasonal shipping).
- [x] `PerfectionRowsTest`: 11 / 7 / 154 / 34 rows; weights sum to 100.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Domain constants live in `PerfectionTrackers` (`STARDROP`, `SHIPPED`), not in `farm/TrackerDomains`; `ProgressScope` already lists both as per-player, so no edit outside the Files line. | Keeps the diff inside the ticket's two files; the raw strings equal iOS `TrackerDomain.stardrop` / `.shipped`. |
| Counts are returned as plain numbers (`doneCount`, `shippedCount`, `greatFriendsCount` give the completed side; the total is the table's size; `PerfectionBuildings.count` gives `(built, present)`), not ASV-309's `ProgressCount`. | ASV-309 is not merged; ASV-318 wraps them with `ProgressCount.counted`, which reads a total of 0 as "Unavailable" exactly as iOS does. |
| Museum and fish facts are parameters (`museumDonated`, `museumTotal`, `allFishCaught`; `PerfectionDoableNow.museumDonations`). | The ticket: this ticket does not wait on ASV-309. |
| Obelisks and the Gold Clock: `PerfectionBuildings` holds iOS's Buildings ids and `buildingCount`, with `NOT_TRACKED` (every id absent) as the input until S6's Buildings tracker, so both totals are 0 → "Unavailable". Golden Walnuts get no count (S7); `walnutsDoable` is ported. | Orchestrator's rule for this ticket (iOS `PerfectionFeature.swift:131-134, 171-175, 181-182`). |
| `StardropRow` and `ShippingRow` carry every iOS field (price, hearts, page, ids), and an unknown price currency drops a stardrop row and an unknown season a shipping row, as iOS `dto` does. | A superset of the ticket's field list, so ASV-319/321 need not reopen this file; the drop rules are iOS's (`PipelineRows.swift:1800-1880`). |
| The Fair gate compares `FarmDate`s and is false for a festival day outside 1…28 (iOS does the arithmetic without a check). | `FarmDate` throws on such a day; the bundled row is Fall 16. |
| The seven gate tests read the bundled `Festivals` and shipping rows (Pineapple, Amaranth) instead of iOS's fixtures; the spouse test reads `FriendshipProgress.spouseId()` from the store. | Same cases, over the data the app ships. |

## Close-out

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionRows.kt`, `PerfectionTrackers.kt` (new); `app/src/test/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionRowsTest.kt` (5 tests), `PerfectionTrackersTest.kt` (16 tests, `RoomTestDb`). No lock: every write is a single `toggleCompleted`. Ticket estimate was: `…/perfection/{PerfectionRows,PerfectionTrackers}.kt` (new); tests under `test/…/perfection/`. About 450 lines.
