# ASV-317: Type the Perfection tables, and store stardrops and shipped items

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionTrackers.swift:11, 19` (domains `stardrop`, `shipped`; id = table slug), 48-99 ("doable now" gates: Fair from Fall 16 year 1, spouse or roommate, museum donations ≥ 60 for Krobus, Ginger Island, season, island-only), 129-142 (a stardrop is done when hand-ticked **or** computed: museum collection once donations ≥ max(95, total), Master Angler once every counted fish is caught; Krobus never computed), 165-177 (`ShippedProgress`: shipped ∩ table rows); `PerfectionFeature.swift:163-169` (Great Friends: stored hearts ≥ the table's hearts, nothing stored = 0); `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:61, 64`; GuideData rows for `PerfectionCategories`, `Stardrops`, `ShippingCollection`, `PerfectionFriendship` (`Packages/GuideData/Sources/GuideData/`, grep the type names); tests `PerfectionCalculatorTests.swift` (stardrop and flag cases), `NextBestStepTests.swift` (the 7 gate tests).

## Scope

Under `…/perfection/`:

- `PerfectionRows.kt`: `PerfectionCategoryRow` (id → kind, name, weight, wikiTotal, inGameOrder; 11 rows), `StardropRow` (id, name, gate, festivalId, museumDonations, achievementId, source, inGameOrder; 7), `ShippingRow` (id, itemId, name, anyFlavor, seasons, islandOnly, inGameOrder; 154), `PerfectionFriendshipRow` (villagerId, hearts; 34), via `typedTable`; an unknown category id or gate drops the row.
- `PerfectionTrackers.kt`: `STARDROP = "stardrop"`, `SHIPPED = "shipped"` (per-player; tests on `ProgressScope.of`); toggles are check-offs (`FarmStore.toggleCompleted`); `StardropStatus` (hand-ticked, computed, done) using ASV-309's museum and fish counts **passed in** (this ticket takes them as plain values, so it does not wait on ASV-309); `PerfectionDoableNow` with the seven gates (farm date via `FarmDate`, spouse via `villagers/FriendshipProgress.kt:36` (`spouseId()`), Ginger Island via `FarmContext`); `greatFriendsCount` over the stored hearts (`villagers/FriendshipProgress.kt:48`) and `PerfectionFriendshipRow`.

## Out of scope

- The calculator, next best step (ASV-318), list models (ASV-319), screens. Save-import writes of `shipped` (S6). Co-op (S6).

## Acceptance criteria

- [ ] `PerfectionTrackersTest` (`RoomTestDb`): ports `ticking 3 stardrops → 3 / 7`, `museum stardrop computed`, `Krobus never computed`, `Master Angler computed`, `manual toggle`, `domain raw values`, `flags are per farm`, `Great Friends threshold` (cite the iOS names) and the seven `NextBestStepTests` gate tests (none, Fair, spouse, Krobus 60, Master Angler island, island shipping, seasonal shipping).
- [ ] `PerfectionRowsTest`: 11 / 7 / 154 / 34 rows; weights sum to 100.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/perfection/{PerfectionRows,PerfectionTrackers}.kt` (new); tests under `test/…/perfection/`. About 450 lines.
