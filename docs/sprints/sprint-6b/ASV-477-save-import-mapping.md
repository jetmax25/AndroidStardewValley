# ASV-477: Map a save onto Android's tracker ids, and read the farm's current state

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-476 |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/SaveImportMapping+Pipeline.swift` (`SaveImportKeys` 24-55, iOS's own store keys; `SaveImportMappingBuilder.mapping(loader:)` 63-112 from the bundled tables; `masteryIndex` 114 = `[0: farming, 1: fishing, 2: foraging, 3: mining, 4: combat]`; `emptyFarm` 118-157, every key known, nothing done; `currentState` 161-187 and `playerState` 189-230, read only; `date` / season / farm-type round trips 232-279; `quality(rarity)` 281-289 (common 0, silver 1, gold 2, iridium 4); `goldAmount` 291; `resolvedItemID` 298; museum kinds 308-314, lost books never); `AppShellCoordinator.swift:1489-1497` (`currentSaveImportState`: the **host's** rows whoever is viewed); tests `AppShellTests/SaveImportMappingTests.swift`, `SaveImportExtendedMappingTests.swift`.

## Scope

New `…/saveimport/SaveImportMapping.kt` (`SaveImportMappingBuilder`), reading `GuideData` and `FarmStore`, never writing. Keys are **Android's persisted ids** (sprint-6b README decision 5), so ASV-478 writes exactly the rows the screens read:

| Category | Android domain | Key |
|---|---|---|
| fish | `TrackerDomains.FISH` (`farm/ProgressScope.kt`) | the fish's item id, as `FishingModel.caught` / `toggle` store it (`checklists/fishing/FishingModel.kt:239, 270`) |
| cooking | `TrackerDomains.COOKED_DISHES` (`eventIds`) | `Recipes.json` `legacyKey` as a decimal string (`CookingModel.kt:44-49`) |
| museum | `TrackerDomains.MUSEUM` | `Museum.json` row id (`artifact:amphibian-fossil`); minerals and artifacts only, never a lost book |
| Community Center | `TrackerDomains.CC_STANDARD` | `CommunityCenterSlots.recordKeys(bundle)` (`farm/CommunityCenterSlots.kt:222-234`: `<bundleId>.<itemId ?: name>`, `#n` for a repeat) for the standard bundles only |
| crafting | `CraftingProgress.CRAFTING_LEARNED` / `CRAFTING` (`crafting/CraftingProgress.kt:108-111`) | `CraftingRecipes.json` id |
| shipped | `PerfectionTrackers.SHIPPED` (`perfection/PerfectionTrackers.kt:37`) | `ShippingCollection.json` id |
| secret notes | `SecretNotesDomains.SECRET_NOTE` (`secretnotes/SecretNotesProgress.kt:16`) | `SecretNotes.json` id (`note-<n>`); journal scraps skipped |
| mastery | `SkillsDomains.MASTERY` (`skills/SkillsProgress.kt:27`) | skill id by iOS's `masteryIndex` |
| monsters | `EradicationProgress.DOMAIN` (`eradication`, `monsters/EradicationProgress.kt:78`) | goal id, kills as an int; never `claimed.*` |
| friendship | `spouse` / `friendshipHearts` / `friendshipDating` (`villagers/FriendshipProgress.kt`) | villager id |

- `mapping(guideData)`: `SaveImportMapping` with the item / name tables iOS builds (save item id → key; monster name → goal; bundle definitions → `MappedBundle`s with each slot's quality and gold).
- `emptyFarm(guideData)`: every key, nothing done.
- `currentState(farmId)`: the farm context plus the host's rows (`ProgressScope.HOST`), read from `FarmStore` in one go (`progressByDomain`, one Room observer, then `first()`); `playerState(farmId, playerId)` for a farmhand (ASV-480 uses it).
- The builder is cached per `GuideData` instance (iOS caches the mapping and the empty farm, `AppShellCoordinator.swift:1431-1444`).

## Out of scope

- Any write (ASV-478). Remixed bundles (`ccRemixed`): never mapped, as iOS.

**Files:** new `…/saveimport/SaveImportMapping.kt`; new `test/…/saveimport/{SaveImportMappingTest,SaveImportExtendedMappingTest}.kt`. About 450 lines.

## Acceptance criteria

- [ ] `SaveImportMappingTest` ports `SaveImportMappingTests` by name: `testItemIdsMapToTheTrackersExistingKeys` (asserting the **Android** keys in the table above, for one row each), `testMuseumMapsMineralsAndArtifactsOnly`, `testStandardBundleSlotsAllResolve`, `testStandardBundlesAreDistinctAndKeysAreUnique`, `testKeysRoundTrip`, `testFarmTypesAndSeasonsRoundTrip`, `testCurrentStateReadsTheServices`, `testEmptyFarmKnowsEveryKeyAndHasNothingDone`.
- [ ] `SaveImportExtendedMappingTest` ports `SaveImportExtendedMappingTests` by name: `testCraftingShippingAndNotesMapFromTheBundledTables`, `testMasteryIndexIsTheGamesSkillIndex`, `testGameMonsterNamesReachTheirGoals`, `testEmptyFarmKnowsTheNewCategoriesKeys`, `testCurrentStateReadsTheFiveTrackers` (`testTrackerWritesSetEachDomainAndNeverToggle` is ASV-478's).
- [ ] One test per category writes a row through the feature's own writer (e.g. `FishingModel` toggle, `CommunityCenterSlots.toggle`) and asserts `currentState` reads it under the mapped key: the mapping and the screens agree.
- [ ] `currentState` with a farmhand viewed still reads the host (`currentStateReadsTheHostWhoeverIsViewed`).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Android's ASV-008 keys, not iOS's `SaveImportKeys` strings. | iOS's keys are its own SwiftData store's (`fishNames`, `bundle|item`); Android's screens read ASV-008's (README decision 5). |

## Close-out

(Implementer fills.)
