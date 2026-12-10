# ASV-493: Read the farm's current state for an import, and prove the mapping and the screens agree

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-477 (`SaveImportMapping.kt`'s keys), S6a-ASV-405 (the viewed player, for `currentStateReadsTheHostWhoeverIsViewed`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/SaveImportMapping+Pipeline.swift` (`currentState` 161-187, `playerState` 189-230: read only, from the services); `AppShellCoordinator.swift:1489-1497` (`currentSaveImportState`: the **host's** rows whoever is viewed); tests `Packages/AppShell/Tests/AppShellTests/SaveImportMappingTests.swift` (`testCurrentStateReadsTheServices`), `SaveImportExtendedMappingTests.swift` (`testCurrentStateReadsTheFiveTrackers`).

## Scope

- New `…/saveimport/SaveImportFarmState.kt`: `currentState(farmId)`: the farm context plus the host's rows (`ProgressScope.HOST`) of every category under ASV-477's keys, read from `FarmStore` in one go (`progressByDomain`, one Room observer, then `first()`); `playerState(farmId, playerId)` for a farmhand (ASV-480 uses it and adds `knownCoopPlayers` here). The spouse is read from the fixed entity `current` (`FriendshipProgress.SPOUSE_ENTRY_ID`) with the villager id as text. Read only.

## Out of scope

- The mapping tables (ASV-477). Any write (ASV-478, 485). Known co-op players (ASV-480).

**Files:** new `…/saveimport/SaveImportFarmState.kt`; new `test/…/saveimport/SaveImportFarmStateTest.kt`. About 400 lines.

## Acceptance criteria

- [x] `SaveImportFarmStateTest` (`RoomTestDb`) ports `testCurrentStateReadsTheServices` and `testCurrentStateReadsTheFiveTrackers` by name.
- [x] **The mapping and the screens agree:** one test per category (fish, cooking, museum, Community Center, crafting, shipped, secret notes, mastery, monsters, hearts, dating) writes a row through the feature's own writer (e.g. `FishingModel`'s toggle, `CommunityCenterSlots.toggle`, `CraftingProgress`) and asserts `currentState` reads it under ASV-477's key.
- [x] `currentStateReadsTheHostWhoeverIsViewed` (a farmhand viewed through S6a-405 still reads the host's rows); `aSpouseIsReadFromTheCurrentEntry` (a spouse set through `FriendshipProgress` reads back as that villager).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the mapping (ASV-477): it reads the farm, the mapping only the tables. About 250 iOS lines (`currentState` / `playerState` about 70, two cases, and the new per-category agreement tests). | Plan review of #204 (round 2, finding 3): ASV-477 ported about 750 iOS lines. |
| Every flag category is the stored completed ids ∩ the empty farm's known keys; crafting decodes each known key (`CraftingImportKey.decode`) and checks its own domain. | iOS `playerState` (`SaveImportMapping+Pipeline.swift:193-226`: `template.<category>.known.keys.filter`), "only known fish are read" (`SaveImportMappingTests.swift:141`); ASV-477 close-out "For ASV-493". |
| Monsters: each known goal's stored `eradication` int when above 0; a `claimed.` row is never read (skipped by prefix and never a known key). `KillsState.known` is the template's. | iOS `:223` (`for goal in template.monsters.known.keys where eradication.kills(goal) > 0`); orchestrator note; ASV-484 mutation 6 (the reset of an uncounted goal comes from `current.kills.keys`). |
| Hearts over the known villagers, clamped to 0…14 for the spouse and 0…10 for anyone else; the spouse is the one `current` row's text, unfiltered; dating is text `on`. | iOS `:197-207` (`min(max(value, 0), cap)`, `friendship.spouseID` read once); `FriendshipProgress.storedHearts`. |
| `currentState(farmId)` reads `ProgressScope.HOST` rows whoever is viewed; `playerState(farmId, playerId, farm)` reads only `PER_PLAYER_DOMAINS` (every one `ProgressScope.PER_PLAYER`, pinned by a test) and leaves the world categories and the context as the template has them. | iOS `AppShellCoordinator.swift:1489-1497`; iOS `playerState` doc ("The shared categories are left as they are"). |
| Museum and the Community Center are `museum` / `ccStandard` ∩ known (lost books, `ccRemixed` and `joja` never read), not iOS's two services. | Sprint-6b README decision 5 (Android's keys); ASV-477's `emptyFarm` never knows a lost book. |
| `currentState` returns null for a farm id the store does not hold. | Engineering: iOS always has a current context; Android reads by id. |
| Each read is one `progressByDomain` query then `first()`; the farm context comes from a separate `farms().first()`, so a write landing between the two reads can pair an older context with newer rows. Left as is: the import writes absolute values (sets, never toggles) and the re-read after an apply runs after its transaction commits, so a mixed read only shows a diff row the next pick settles. A one-read fix needs a new `FarmStore.kt` query (ASV-495's file), out of this ticket's files. | Ticket scope ("one Room observer"); the farm row is not a tracker row; review of #283. |
| The pure halves (`currentState(template, context, rows)`, `playerState(farm, rows)`) are public on the companion. | Lets ASV-478's re-diff tests and ASV-480 reuse the rules without a second query shape. |

## Close-out

- **Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/saveimport/SaveImportFarmState.kt` (`SaveImportFarmState(store, guideData)`: `currentState(farmId)`, `playerState(farmId, playerId, farm)`; companion `PER_PLAYER_DOMAINS`, `WORLD_DOMAINS`, `DOMAINS` and the pure `currentState(template, context, rows)` / `playerState(farm, rows)`); new `app/src/test/java/com/pickledgames/stardewvalleyguide/saveimport/SaveImportFarmStateTest.kt` (18 cases); this ticket. No other file touched.
- **Evidence:** `SaveImportFarmStateTest` 18/18 pass (Robolectric, `RoomTestDb` (A15), every `runBlocking` in `withTimeout`): the two iOS cases by name (`testCurrentStateReadsTheServices` also asserts the rows are unchanged after the read), eleven "the mapping and the screens agree" cases (`a<Category>ScreenWriteIsRead`: fish, cooking, museum, Community Center, crafting, shipped, secret notes, mastery, monsters, hearts, dating), each writing through the screen's own writer (`FishingModel.toggle` with an id from `allFish`, `CookingModel.toggle` with `Dish.of` over `dishRows`, `MuseumModel.toggle` with an id from `snapshot`, `CommunityCenterSlots.toggle` with a `checklistSlots` key, `CraftingProgress.toggleLearned` / `toggleCrafted`, `ShippedProgress.toggle`, `SecretNotesProgress.toggleFound`, `SkillsProgress.toggleMastery`, `EradicationProgress.setKills`, `FriendshipProgress.setHearts` / `setDating`) and storing a row under an id no table lists that must not be read; `currentStateReadsTheHostWhoeverIsViewed` (a farmhand viewed through `CoopPlayers.setViewedPlayer`, written through `FishingModel` with `ChecklistPlayer(coop)`), `aSpouseIsReadFromTheCurrentEntry`, and three Android-only cases (`playerStateReadsOnlyThePerPlayerCategories`, `theReadDomainsKeepTheirScope`, `aMissingFarmReadsNull`). The full CI validate command green locally.
- **Mutation proofs** (12, each applied alone by `app/build/asv493-mutations/run.py`, the test class run, the file restored and compared byte for byte with `filecmp`; every one failed the run):
  1. `currentState` reads the viewed (farmhand) player's rows instead of the host's: `currentStateReadsTheHostWhoeverIsViewed` failed.
  2. Unknown ids not filtered (`done = stored`): fish, cooking, museum, CC, shipped, secret notes, mastery agreement cases and `testCurrentStateReadsTheServices` failed.
  3. `claimed.*` rows counted (every stored `eradication` row, no claimed skip): `aMonsterScreenWriteIsRead` failed.
  4. The spouse read per villager (entity = villager id): `aSpouseIsReadFromTheCurrentEntry`, `testCurrentStateReadsTheServices` failed.
  5. Crafting read from the wrong domain (crafted ↔ learned): `aCraftingScreenWriteIsRead`, `currentStateReadsTheHostWhoeverIsViewed` failed.
  6. `playerState` includes the world categories (every domain and the context): `playerStateReadsOnlyThePerPlayerCategories` failed.
  7. Hearts not clamped: `aHeartsScreenWriteIsRead`, `aSpouseIsReadFromTheCurrentEntry` failed.
  8. A known goal at 0 kills listed: `aMonsterScreenWriteIsRead` failed.
  - Review of #283 (four mutations that survived the first suite, each now failing after a case was added):
  9. (O4) Hearts clamped at the top only (`coerceAtMost(cap)`): `aHeartsScreenWriteIsRead` failed (a raw −3 must read 0, iOS `min(max(value, 0), cap)`, `:204`).
  10. (O9) A negative kill count listed (`count != 0`): `aMonsterScreenWriteIsRead` failed (a raw −5 on a known goal).
  11. (O8) The spouse filtered by the known villagers: `aSpouseIsReadFromTheCurrentEntry` failed (iOS reads `spouseID` unfiltered).
  12. (O6) Any dating text reads as dating: `aDatingScreenWriteIsRead` failed (text `off` is not dating).
- **Divergence from iOS:** keys are Android's (README decision 5); museum / CC read from `museum` / `ccStandard` rows rather than iOS's two services; `currentState` returns null for a missing farm. No behaviour difference on the bundled tables. All in Decisions.
- **For ASV-478 (apply):** the re-diff tests read the farm back with `SaveImportFarmState(store, guideData).currentState(farmId)!!` after `applyImport`; diffing the same save against it must be empty. It reads `ccStandard` only, so a write to `ccRemixed` / `joja` would not show (as intended: never write them). The spouse must be the `current` row; hearts above the cap read as the cap.
- **For ASV-480 (co-op):** add `knownCoopPlayers` to this class; read each known farmhand with `playerState(farmId, playerId)`, passing the farmhand's progress id (the `playerId` their rows are stored under), never `PlayerRecord.hostId` (`host-<farmId>` is a roster entity id; the host's rows are under `ProgressScope.HOST`, so that id reads nothing) (the empty farm by default; pass `farm` to keep a template). It reads `PER_PLAYER_DOMAINS` only, so the world categories and the date stay the template's; `theReadDomainsKeepTheirScope` fails if a shared domain is added there. The pure `playerState(farm, rows)` takes rows in `progressByDomain`'s shape, for a read inside `ImportWrites.rows`.
- **For ASV-491 / ASV-492 (model):** diff against `currentState(farmId)` for the current farm (host's rows whoever is viewed; never pass the viewed player), and re-read it after an apply for "Already up to date". A null result means the farm is gone: treat as nothing to diff. `SaveImportMappingBuilder.emptyFarm` stays the template for "Create New Farm from Save".
