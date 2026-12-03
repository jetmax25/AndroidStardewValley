# ASV-493: Read the farm's current state for an import, and prove the mapping and the screens agree

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-477 (`SaveImportMapping.kt`'s keys), S6a-ASV-405 (the viewed player, for `currentStateReadsTheHostWhoeverIsViewed`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/SaveImportMapping+Pipeline.swift` (`currentState` 161-187, `playerState` 189-230: read only, from the services); `AppShellCoordinator.swift:1489-1497` (`currentSaveImportState`: the **host's** rows whoever is viewed); tests `Packages/AppShell/Tests/AppShellTests/SaveImportMappingTests.swift` (`testCurrentStateReadsTheServices`), `SaveImportExtendedMappingTests.swift` (`testCurrentStateReadsTheFiveTrackers`).

## Scope

- New `…/saveimport/SaveImportFarmState.kt`: `currentState(farmId)`: the farm context plus the host's rows (`ProgressScope.HOST`) of every category under ASV-477's keys, read from `FarmStore` in one go (`progressByDomain`, one Room observer, then `first()`); `playerState(farmId, playerId)` for a farmhand (ASV-480 uses it and adds `knownCoopPlayers` here). The spouse is read from the fixed entity `current` (`FriendshipProgress.SPOUSE_ENTRY_ID`) with the villager id as text. Read only.

## Out of scope

- The mapping tables (ASV-477). Any write (ASV-478, 485). Known co-op players (ASV-480).

**Files:** new `…/saveimport/SaveImportFarmState.kt`; new `test/…/saveimport/SaveImportFarmStateTest.kt`. About 400 lines.

## Acceptance criteria

- [ ] `SaveImportFarmStateTest` (`RoomTestDb`) ports `testCurrentStateReadsTheServices` and `testCurrentStateReadsTheFiveTrackers` by name.
- [ ] **The mapping and the screens agree:** one test per category (fish, cooking, museum, Community Center, crafting, shipped, secret notes, mastery, monsters, hearts, dating) writes a row through the feature's own writer (e.g. `FishingModel`'s toggle, `CommunityCenterSlots.toggle`, `CraftingProgress`) and asserts `currentState` reads it under ASV-477's key.
- [ ] `currentStateReadsTheHostWhoeverIsViewed` (a farmhand viewed through S6a-405 still reads the host's rows); `aSpouseIsReadFromTheCurrentEntry` (a spouse set through `FriendshipProgress` reads back as that villager).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the mapping (ASV-477): it reads the farm, the mapping only the tables. About 250 iOS lines (`currentState` / `playerState` about 70, two cases, and the new per-category agreement tests). | Plan review of #204 (round 2, finding 3): ASV-477 ported about 750 iOS lines. |

## Close-out

(Implementer fills.)
