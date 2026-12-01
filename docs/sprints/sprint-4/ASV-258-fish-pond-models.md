# ASV-258: Port the fish pond models: capacities, open quest, my ponds

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-241, ASV-256 |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasRows.swift:200-323` (`FishPondRow`, `MyPondRow`, `FishPondCatalog`: capacities 254-256, starting capacity 259-261, snap 264-266, open gate 269-271, option texts 274-287, gates line 289-295, fish rows 297-304, my pond rows 307-318); `ExtrasViewModels.swift:335-376` (root), 387-438 (lists `extras.fishPonds` / `extras.myPonds`), 444-542 (pond page); tests `ExtrasViewModelTests.swift` (pond cases).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/extras/FishPondModels.kt`:
  - Catalog: capacities = {1, each gate population, max} ascending; starting capacity = initial snapped down into them; open quest = the gate whose population equals the capacity; "Quests at 3, 5 and 7" / "Quest at N" / "No quests"; "One of: Coral ×3, …".
  - Root rows "My ponds" ("No ponds yet" / "1 pond" / "N ponds") and "Fish" ("73 fish").
  - Fish list (id `extras.fishPonds`, "Search fish"): reference rows, no box, badges "Legendary", "In my ponds"; `relevantNow` null.
  - My ponds (id `extras.myPonds`, "Search ponds"): "Capacity N · Quest, one of: …" or "· No quest open"; Relevant now = a quest is open; empty note. Both lists with no Completed section.
  - Pond page: Add (writes the starting capacity), step up/down through the allowed capacities only, Remove; gates groups "At N fish: one of"; produce lines "From N fish" / "…, when the first roll fails"; "Capacity N"; open-quest group or "No quest is open at this capacity.". Every write is `setValue` only.

## Out of scope

- Screens (ASV-261). More than one pond per species (iOS known limit).

## Acceptance criteria

- [x] `FishPondModelsTest` (against `FishPonds.json`): Goby capacities [1, 3, 5, 7, 10], Add stores 3 and the open quest is the population-3 gate; step up → 5, step up ×3 → 10 then stays 10; a legendary fish's capacities are [1]; Goby's fish-row subtitle "Quests at 3, 5 and 7"; root reads "No ponds yet" then "1 pond" after Add; no `fishPond` row ever has `completed = 1`.
- [x] Every iOS pond case in `ExtrasViewModelTests.swift` ported (cite names).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Tracker rows are `FishPondFishRow` and `MyPondRow`; page lines are `FishPondLine` / `FishPondLineGroup` (iOS `ExtrasItemLine` / `ExtrasItemGroup`). | ASV-256 already owns the name `FishPondRow` (the table row); ASV-257 runs in parallel and owns the shared extras line type, so pond-only names cannot clash. Unifying them with ASV-257's type is a follow-up. |
| A `FishPondSource` (one `ExtrasProgress` per current farm, shared reads, one write lock, each write guarded by a fresh read of the capacities and followed by a re-read) feeds the root, both lists and the page. | Same shape as ASV-250's `QuestsSource`: a fast double tap on Add or Remove never acts on a stale read (tested). |
| A step from an off-grid stored capacity snaps it down into the allowed capacities first, as iOS `step(up:)` does. | iOS parity; a value can only be off-grid if written elsewhere. |
| The Fish list offers no "Relevant now" section (no row has a relevance); My ponds does. Neither has "Completed". | iOS `makeMenu(showsCompletedSection: false)` and `TrackerListState` rules, through ASV-241's `trackerMenu`. |
| A failed `FishPonds.json` (or item graph) load throws from `FishPondSource.load`. | Project convention (iOS reads an empty table); tested. |
| Ported iOS `ExtrasFixtureTests` pond cases into `ExtrasRowsTest` (fixture pond gates `[8,3]` → `[3,8]`, `gate(10)` none; every bundled pond reference is an item). File outside the ticket's Files line. | Cases ASV-256 skipped; allowed by the dispatch. |

## Close-out

- `extras/FishPondModels.kt`: rows (`FishPondFishRow`, `MyPondRow`), `FishPondCatalog` (capacities, starting capacity, snap, open gate, option texts, gates line, fish rows, my pond rows), `FishPondSource`, `FishPondsRootModel`, `PondListModel` (`extras.fishPonds` / `extras.myPonds`), `FishPondDetailModel` (Add, step, Remove: `setValue` only).
- `FishPondModelsTest` (23 tests): the ticket's criteria and iOS `ExtrasViewModelTests` `testListIDsPlaceholdersAndDomainsAreTheGatesNames` (pond half), `testCapacitiesAreOneEachGateAndTheMax`, `testCapacityThreeShowsGateThreesOptionsAndTenShowsNone`, `testPondEditsNeverCheckOff`, `testTheFishLookupIsNeverFiltered`, `testStateOnFarmAIsAbsentOnFarmB` (pond half), plus double tap, no farm, farm switch, load failure.
- `ExtrasRowsTest` +2 (out of ticket, recorded above).

Files: `…/extras/FishPondModels.kt` (new); test `app/src/test/…/extras/FishPondModelsTest.kt`. About 450 lines.
