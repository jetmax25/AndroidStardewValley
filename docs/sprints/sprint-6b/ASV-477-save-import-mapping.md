# ASV-477: Map a save onto Android's tracker ids, and build the empty farm

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-484 (every sub-diff's mapping fields), S6a-ASV-408 (`GuideData.packGeneration`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/SaveImportMapping+Pipeline.swift` (`SaveImportKeys` 24-55, iOS's own store keys; `SaveImportMappingBuilder.mapping(loader:)` 63-112 from the bundled tables; `masteryIndex` 114 = `[0: farming, 1: fishing, 2: foraging, 3: mining, 4: combat]`; `emptyFarm` 118-157, every key known, nothing done; `currentState` 161-187 and `playerState` 189-230, read only; `date` / season / farm-type round trips 232-279; `quality(rarity)` 281-289 (common 0, silver 1, gold 2, iridium 4); `goldAmount` 291; `resolvedItemID` 298; museum kinds 308-314, lost books never); `AppShellCoordinator.swift:1489-1497` (`currentSaveImportState`: the **host's** rows whoever is viewed); tests `AppShellTests/SaveImportMappingTests.swift`, `SaveImportExtendedMappingTests.swift`.

## Scope

New `…/saveimport/SaveImportMapping.kt` (`SaveImportMappingBuilder`), reading `GuideData` only, never the farm and never writing. Keys are **Android's persisted ids** (sprint-6b README decision 5), so ASV-478 writes exactly the rows the screens read:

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
| friendship | `friendshipHearts` / `friendshipDating` (`villagers/FriendshipProgress.kt`) | villager id (int hearts; text `on` for dating) |
| spouse | `spouse` | the fixed entity `current` (`FriendshipProgress.SPOUSE_ENTRY_ID`) with text = the spouse's villager id (the `TrackerDomains.SPOUSE` KDoc), not one row per villager |

- `mapping(guideData)`: `SaveImportMapping` with the item / name tables iOS builds (save item id → key; monster name → goal; bundle definitions → `MappedBundle`s with each slot's quality and gold).
- `emptyFarm(guideData)`: every key, nothing done.
- Reading the farm (`currentState`, `playerState`) is ASV-493's.
- The mapping and the empty farm are cached per `GuideData` instance **and its `packGeneration`** (S6a-ASV-408): a pack change drops them, as iOS's `dropContentSnapshots` drops its save-import caches (`AppShellCoordinator.swift:1808-1816`; the caches themselves `:1431-1444`).

## Out of scope

- Reading the farm's current state and the screens-agree tests (ASV-493). Any write (ASV-478). Remixed bundles (`ccRemixed`): never mapped, as iOS.

**Files:** new `…/saveimport/SaveImportMapping.kt`; new `test/…/saveimport/{SaveImportMappingTest,SaveImportExtendedMappingTest}.kt`. About 500 lines.

## Acceptance criteria

- [x] `SaveImportMappingTest` ports `SaveImportMappingTests` by name: `testItemIdsMapToTheTrackersExistingKeys` (asserting the **Android** keys in the table above, for one row each), `testMuseumMapsMineralsAndArtifactsOnly`, `testStandardBundleSlotsAllResolve`, `testStandardBundlesAreDistinctAndKeysAreUnique`, `testKeysRoundTrip`, `testFarmTypesAndSeasonsRoundTrip`, `testEmptyFarmKnowsEveryKeyAndHasNothingDone` (`testCurrentStateReadsTheServices` is ASV-493's).
- [x] `SaveImportExtendedMappingTest` ports `SaveImportExtendedMappingTests` by name: `testCraftingShippingAndNotesMapFromTheBundledTables`, `testMasteryIndexIsTheGamesSkillIndex`, `testGameMonsterNamesReachTheirGoals`, `testEmptyFarmKnowsTheNewCategoriesKeys` (`testCurrentStateReadsTheFiveTrackers` is ASV-493's; `testTrackerWritesSetEachDomainAndNeverToggle` is ASV-485's).
- [x] `aPackChangeRebuildsTheMapping`: after `packGeneration` moves, `mapping` returns a new instance; `theSpouseMapsToTheCurrentEntry`: the mapping's spouse key is entity `current` with the villager id as text.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Android's ASV-008 keys, not iOS's `SaveImportKeys` strings. | iOS's keys are its own SwiftData store's (`fishNames`, `bundle|item`); Android's screens read ASV-008's (README decision 5). |
| (Planning) Reading the farm (`currentState`, `playerState`, the agreement and spouse tests) split to ASV-493. This ticket ports about 500 iOS lines: `SaveImportMapping+Pipeline.swift` without `currentState` / `playerState` about 255, and the two mapping test files without their three current-state cases about 250. | Plan review of #204 (round 2, finding 3): about 750 iOS lines in one ticket. |
| (Implementation) Each key is taken from the screen's own model, not re-derived: fish `Fish.of(row).id` (`FishingModel.kt:66-67`, stored by `toggle` `:277-278`), cooking `Dish.entityId` (`CookingModel.kt:47-48`, stored `:215-216`), museum the `Museum.json` row id behind `MuseumModel.countsAsDonation` (`MuseumModel.kt:230-231, 240-241`), CC `CommunityCenterSlots.recordKeys` (`CommunityCenterSlots.kt:222-234`, `recordKeys` at 227), crafting the recipe id under `CraftingImportKey` (`CraftingProgress.kt:81-84`), shipped `ShippingRow.id` (`PerfectionTrackers.kt:197`), secret notes `SecretNoteRow.id` (`SecretNotesProgress.kt:68`), mastery `MasteryRow.id` (`SkillsProgress.kt:178-179`), monsters the goal id (`EradicationProgress.kt:60, 77-78`), friendship the villager id (`FriendshipProgress.kt:52-53, 78-94`). Each category has a test that writes through that model on an in-memory Room and asserts the stored row's domain and entity id equal the mapped key (`a…KeyIsWhatTheScreenWrites`, `theSpouseMapsToTheCurrentEntry`). | Orchestrator note: every key must be exactly the id the screen persists, proven per category. |
| (Implementation) Tables come from the screens' loaders, which apply iOS's loader rules: dishes `CookingModel.dishRows` (cooking rows with all three stats; iOS `recipeRows.filter { kind == "cooking" }.compactMap(\.dto)`, same 81 rows), crafting `craftingRecipeRows` (iOS `craftingRecipes()`), shipping `PerfectionTables.shippingCollection`, notes `secretNoteRows`, masteries `SkillsTables.masteries`, monsters / goals `MonstersTables`, roommates `VillagerTables.marriages`. Villagers and `resolvedItemId` read the merged (pack) view, as iOS's `villagers()` and `item(named:)` (`activeItemGraph`). | Parity with iOS's `PipelineGuideDataLoader` (`PipelineGuideDataLoader.swift:69-110, 304, 346, 364, 396-401, 523-526`). |
| (Divergence) Secret Notes are mapped and known only below `JOURNAL_SCRAP_INDEX` (1000). iOS maps every `secretNotes()` row (`SaveImport…Pipeline.swift:97, 144`). | Orchestrator note; the bundled table's 27 notes are all 1–27, so the output is identical. |
| (Divergence) `quality` takes `Bundles.json`'s `minQuality` word (`silver` 1, `gold` 2, `iridium` 4, anything else 0); iOS decodes it to `GDRarity` first (281-289). | Android keeps the raw string in `BundleItem`; same numbers for every value the table holds (`gold` ×21, `silver` ×1, none). |
| (Android only) `SaveImportKeys` names the domains (`flagDomain`, `craftingDomain`, `KILLS_DOMAIN`) and the two text rows (`spouse`: entity `current`, text the villager id; `dating`: text `on`), plus `dish` / `dishLegacyKey`. iOS's `SaveImportKeys` (23-55) encodes its own diff strings, which Android does not use. | Gives ASV-478 / ASV-485 / ASV-493 the exact rows to write and read from one place. |
| (Implementation) The caches are `WeakHashMap`s keyed by the `GuideData` instance, each entry holding the `packGeneration` read **before** the build; a different generation rebuilds. Two concurrent first calls may both build (pure, same result). | iOS `dropContentSnapshots` (`AppShellCoordinator.swift:1808-1816`); reading the generation first means a build racing a pack change is never served under the new generation. |
| (Implementation) The empty farm's crafting names are `"Learned: <name>"` / `"Crafted: <name>"` constants (`SaveImportKeys.LEARNED_NAME_PREFIX`, `CRAFTED_NAME_PREFIX`), English until D9. | iOS `String(localized:)` (138-139). |

## Close-out

- **Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/saveimport/SaveImportMapping.kt` (`SaveImportKeys`, `SaveImportMappingBuilder`: `mapping` / `emptyFarm` cached per `GuideData` and `packGeneration`, `buildMapping` / `buildEmptyFarm`, `masteryIndex`, the date / season / farm-type conversions, `quality`, `goldAmount`, `resolvedItemId`); new `app/src/test/java/com/pickledgames/stardewvalleyguide/saveimport/SaveImportMappingTest.kt` (the seven iOS cases by name, the two ticket cases, five Android-only `…IsWhatTheScreenWrites` cases); new `…/saveimport/SaveImportExtendedMappingTest.kt` (the four iOS cases by name, five Android-only `…IsWhatTheScreenWrites` cases); this ticket. No other file touched.
- **Evidence:** `SaveImportMappingTest` 14/14, `SaveImportExtendedMappingTest` 9/9 pass (Robolectric, in-memory Room, every `runBlocking` in `withTimeout`). The full CI validate command (`assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug`, then `performanceTest` and the four Python checks) green locally.
- **Key per category, what is pinned:** each `…IsWhatTheScreenWrites` case writes one item through the category's own write path on an in-memory Room and asserts the stored row's domain and entity id equal the mapped key. Fish, museum and the Community Center take the id from the screen's list model (`FishingModel.allFish`, `MuseumModel.snapshot`, `CommunityCenterSlots.checklistSlots`); cooking builds the `Dish` with `Dish.of` over `CookingModel.dishRows`, the rows and constructor the list uses. Friendship, crafting, shipped, secret notes, mastery and monsters pass an id the test picks from the table rows (or from the mapping) to the progress class the screens call (`FriendshipProgress`, `CraftingProgress`, `ShippedProgress`, `SecretNotesProgress`, `SkillsProgress`, `EradicationProgress`). That pins the domain and the entity-id form, not the list model's choice of id. Those list models key their rows by the same table ids (`ShippingRow.id`, `SecretNoteRow.id`, `MasteryRow.id`, `EradicationGoalRow.id`, `CraftingRecipeRow.id`, `VillagerRow.id`), so the Agent judged a list-model derivation not worth its setup cost. The spouse row is entity `current`, text the villager id.
- **Mutation proofs** (12, each applied alone by a script under `app/build/`, both test classes run, the file restored and compared byte-for-byte with `filecmp`; every one failed the run):
  1. Fish key is the name (`Fish.of(row).id` → `row.name`): `aFishKeyIsWhatTheScreenWrites`, `testItemIdsMapToTheTrackersExistingKeys`, `testEmptyFarmKnowsEveryKeyAndHasNothingDone` failed.
  2. Dish key is the item id (`entityId` → `row.id`): `aDishKeyIsWhatTheScreenWrites` and the same two failed.
  3. Lost books known in the museum (the `countsAsDonation` guard dropped from the empty farm): `testMuseumMapsMineralsAndArtifactsOnly` failed.
  4. CC key in iOS's `bundle|item` form: `aCommunityCenterKeyIsWhatTheScreenWrites`, `testKeysRoundTrip`, `testStandardBundleSlotsAllResolve` and two more failed.
  5. Shipped key is the name: `aShippedKeyIsWhatTheScreenWrites`, `testCraftingShippingAndNotesMapFromTheBundledTables` failed.
  6. Mastery index shifted by one (1 farming … 5 combat): `aMasteryKeyIsWhatTheScreenWrites`, `testMasteryIndexIsTheGamesSkillIndex` failed.
  7. A monster in no goal left out (the empty-list seed line removed): `testGameMonsterNamesReachTheirGoals` failed.
  8. The crafted flag not known in the empty farm: `aCraftingKeyIsWhatTheScreenWrites`, `testEmptyFarmKnowsTheNewCategoriesKeys` failed.
  9. The spouse as one row per villager (entity = villager id): `theSpouseMapsToTheCurrentEntry` failed.
  10. The cache ignores `packGeneration`: `aPackChangeRebuildsTheMapping` failed.
  11. Silver quality 2: `testStandardBundleSlotsAllResolve` failed.
  12. (Review of #281) The empty farm reads `vanillaVillagers()` instead of the merged `villagers()`: `aPackChangeRebuildsTheMapping` failed (before the review fix this mutation survived).
- **Divergence from iOS:** keys are Android's (README decision 5); Secret Notes filtered below 1000; `quality` from the raw word. All in Decisions; no behaviour difference on the bundled tables.
- **For ASV-493 (current state):** read the farm into `SaveImportMappingBuilder.emptyFarm(guideData)`'s template with the same keys. Every flag category is **the stored completed ids ∩ the empty farm's known keys** (iOS `playerState`, `SaveImportMapping+Pipeline.swift:193-226`; iOS test "only known fish are read", `SaveImportMappingTests.swift:141`): fish `completedIds(fish)` ∩ `fish.known`, cooking `completedIds(eventIds)` ∩ `cooking.known`, museum `completedIds(museum)` ∩ `museum.known` (lost books never known), CC `completedIds(ccStandard)` ∩ `communityCenter.known`, crafting `CraftingImportKey.learned(id)` for each `craftingLearned` id and `crafted(id)` for each `crafting` id, ∩ `crafting.known` (so `materials` drops out), shipped / secret notes / mastery `completedIds(SaveImportKeys.flagDomain(category))` ∩ their `known`. Friendship over `friendship.known` ids: hearts `friendshipHearts` ints, dating text `on`, spouse the `SaveImportKeys.spouse` row's text. **Monsters** (orchestrator decision, as iOS `:223`): `kills` holds the stored `eradication` count > 0 of each goal in `monsters.known` only (never a `claimed.*` id). `KillsState.known` itself never changes the diff: the reset of a goal the save no longer counts comes from `current.kills.keys`. Date and farm type through `SaveImportMappingBuilder.date` / `saveFarmType`. The host's rows whoever is viewed (iOS `AppShellCoordinator.swift:1489-1497`).
- **For ASV-478 (apply):** write each category's keys as they are, in `SaveImportKeys.flagDomain(category)` with sets, never `toggle`; the CC keys go to `ccStandard` only (never `ccRemixed` / `joja`); the spouse is the one `SaveImportKeys.spouse(id)` text row (null clears); dating `SaveImportKeys.dating`; hearts an int under the villager id; farm type / season back through `SaveImportMappingBuilder.farmType` / `season`. Call `mapping` / `emptyFarm` per import: they are cached and follow pack changes.
- **For ASV-485 (tracker writes, in ASV-478's `SaveImportApplier.kt`):** crafting keys split with `CraftingImportKey.decode`, domain `SaveImportKeys.craftingDomain` (`craftingLearned` / `crafting`), entity the recipe id; shipped `shipped`, secret notes `secretNote` (never `secretNoteSolved`), mastery `mastery`; monsters `FarmImportChange.Kills` as `setValue` in `SaveImportKeys.KILLS_DOMAIN` under the goal id, never a `claimed.` row. The empty farm for a new farm is `SaveImportMappingBuilder.emptyFarm`.
- **For the orchestrator's BACKLOG:** 9 `ShippingCollection.json` rows carry `(UNSOURCED)…` item ids (Carrot, Broccoli, Summer Squash, Powdermelon, Moss, Mystic Syrup, Dried Fruit, Dried Mushrooms, Smoked Fish). No save id maps to them, so shipping them never imports. iOS behaves the same (its mapping is also by item id). They need the game's ids in the table.
