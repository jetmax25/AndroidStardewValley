# ASV-258: Port the fish pond models: capacities, open quest, my ponds

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-241, ASV-256 |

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

- [ ] `FishPondModelsTest` (against `FishPonds.json`): Goby capacities [1, 3, 5, 7, 10], Add stores 3 and the open quest is the population-3 gate; step up → 5, step up ×3 → 10 then stays 10; a legendary fish's capacities are [1]; Goby's fish-row subtitle "Quests at 3, 5 and 7"; root reads "No ponds yet" then "1 pond" after Add; no `fishPond` row ever has `completed = 1`.
- [ ] Every iOS pond case in `ExtrasViewModelTests.swift` ported (cite names).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/extras/FishPondModels.kt` (new); test `app/src/test/…/extras/FishPondModelsTest.kt`. About 450 lines.
