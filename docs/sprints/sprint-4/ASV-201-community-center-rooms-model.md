# ASV-201: Build the Community Center rooms, bundles and slot choices over the farm's progress

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — (S2 ASV-123 merged) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterModels.swift:9-229` (`Room`, `CommunityCenterBundle`, `BundleItem`, `numItemsCompleted`, `pickNote`, `init(remixed:)`, `init(standard:)`); `CommunityCenterViewModel.swift:46-121` (`isRemixed`, `rooms`, `currentPlacement`, `changeOptions`, `choose`, `itemID(of:)`, `bundle(id:)`), `:211-219` (`toggleItem`); `CommunityCenterRemix.swift:9-101` (`ccRemix`, `ccRemixed`, `CommunityCenterRemixKeys`, `CommunityCenterSlotResolver.changeOptions` `83-89`); tests `CommunityCenterRemixTests.swift`, `CommunityCenterRemixCompletionTests.swift`, `CommunityCenterFeatureTests.swift`.

## Scope

- `…/checklists/communitycenter/CommunityCenterRooms.kt` (new), over `FarmStore`, `GuideData` and ASV-123's `CommunityCenterSlots` helpers:
  - `rooms(farm): Flow<List<CcRoom>>`: standard farm = the 31 standard bundles in ASV-123's record order, grouped by room; remixed farm (`FarmContext.remixedBundles` and `BundleSlots.json` not empty) = one bundle per slot from `CommunityCenterSlotResolver.placement` over `ccRemix` `slot.<slotId>`, rooms in record order then any only `BundleSlots.json` has, each room's bundles in slot order, an empty room left out, reward from the record or the table's `roomReward` (iOS `rooms`, `58-84`). Empty on the Joja route is **not** applied here (ASV-203/213 switch the screen).
  - `CcBundle`: id (stable across re-reads), name, `bundleId`, `slotId` (null on standard), `needed` (standard `needed`; remixed-only `min(needed, itemPickCount ?: needed)`), `itemPickCount`, items, `completedCount` (an `alternativeGroup` counts once), `isCompleted`, `pickNote` ("The game uses N of these" when `itemPickCount` is set).
  - `CcItem`: name, quantity, `displayLabel` ("Parsnip ×5" when quantity > 1), item id (row's, else by name through the item graph; null for money rows), seasons, guide (non-empty lines joined by newline), `travelingMerchant`, `alternativeGroup`, `key: CcKey` (ASV-123's: `ccStandard` for a standard bundle's row, `ccRemixed` for a remixed-only bundle's row, `<bundleId>.<itemId ?: name>` with `#n` for a repeat), `isCompleted`.
  - `changeOptions(farm, slotId)`: the slot's options in table order less those a sibling slot holds, each `(bundleId, name, isChosen)`; empty on a standard farm and for a slot with one option (iOS `92-98`, resolver `83-89`). Add `changeOptions(slotId, placement)` to `CommunityCenterSlotResolver` in `farm/CommunityCenterSlots.kt`.
  - `choose(farm, slotId, bundleId): Boolean`: writes `ccRemix` / `slot.<slotId>` = bundle id through `FarmStore.setText`, only when it is one of `changeOptions`; check-offs untouched (iOS `100-110`).
  - `toggle(farm, item)`: `FarmStore.toggleCompleted(item.key)` (ASV-123's one-transaction flip).
- Persisted names unchanged: `ccStandard`, `ccRemixed`, `ccRemix` (`slot.<slotId>`), ASV-008 keys.

Files: `…/checklists/communitycenter/CommunityCenterRooms.kt`, `…/farm/CommunityCenterSlots.kt` (resolver `changeOptions` only), `test/…/checklists/communitycenter/CommunityCenterRoomsTest.kt`.

## Out of scope

- Sort, season filter, search, display options (ASV-202). Joja (ASV-203). Shopping list (ASV-204). Any UI. The check-off sound and review prompt (S8).

## Acceptance criteria

- [x] `CommunityCenterRoomsTest` (Robolectric, in-memory Room, real `guidedata/` tables):
  - a standard farm lists 31 bundles over the standard rooms; Spring Crops Bundle holds Parsnip `(O)24` with key `ccStandard` / `spring-crops-bundle.(O)24`; `construction-bundle.(O)388#2` ("More Wood") is its own row;
  - a remixed farm with no choices shows `chefs-bundle` in `bulletin-board-1` (its `standardBundleId`); `changeOptions` for that slot is its 11 `remixOptionIds` less any a sibling slot holds (computed from `BundleSlots.json`, not a literal); `choose(…, "spirits-eve-bundle")` writes `ccRemix` / `slot.bulletin-board-1` = `spirits-eve-bundle` and the room now shows it; choosing an id not in the options writes nothing and returns false;
  - toggling a row of a remixed-only bundle writes `ccRemixed` / `<bundleId>.<itemId>`; switching the slot back and forth keeps that check;
  - alternative groups: two checked rows of one `alternativeGroup` count as one; `remixed-adventurers-bundle` needs `min(2, 4)` = 2 (from `Bundles.json`);
  - `pickNote` is set exactly for bundles with `itemPickCount` (count from the table).
- [x] Ports the iOS cases of `CommunityCenterRemixTests` / `CommunityCenterRemixCompletionTests` that test `rooms`, `changeOptions`, `choose` and completion (names listed in Close-out).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Built beside `CommunityCenterSlots` (ASV-123) rather than inside it; only the resolver gains `changeOptions`. | ASV-123 is merged and used by Today and item detail; the screen model needs more fields (quantity, seasons, guide, slot id) than its `ChecklistSlot`. |
| A standard bundle missing from the farm's records (iOS `init(standard:)`) does not arise on Android: `ccStandard` rows are keyed from the table, so every standard bundle always has its rows. | Android has no per-farm record copy (ASV-006/008). |
| `CcBundle.id` is `bundleId` on a standard farm and `<slotId>.<bundleId>` on a remixed one. | Stable across re-reads and unique even if one bundle could sit in two rooms' slots; iOS's `room.index.name` relied on its record copy. |
| `itemPickCount` (and so `pickNote`) is carried only for a remixed-only bundle. | iOS sets it only in `init(remixed:)`; no standard row has one in the shipped table, so the visible result is the same. |
| `changeOptions` and `choose` are `suspend` one-shot reads of the current `ccRemix` choices, not Flows; `rooms` is the Flow. | The menu is read when opened (iOS reads on demand); `choose` must check against the choices stored at write time. |
| `pickNote` is an English Kotlin string for now. | Logic layer; strings move to resources with the S9 languages work (D9). Listed as a follow-up. |
| Tests run on the real tables instead of iOS's 3-slot fixture; the fixture is used only for the resolver's `changeOptions`. Two tests pin `bulletin-board-2` before moving `bulletin-board-1` away from Chef's and back. | Real `BundleSlots.json` gives 11 shared options in Bulletin Board: unset `bulletin-board-2` would take Chef's as soon as slot 1 leaves it (iOS's same test pins slot 2 the same way). |

## Close-out

- Files: `…/checklists/communitycenter/CommunityCenterRooms.kt` (new: `CcRoom`, `CcBundle`, `CcItem`, `CcChangeOption`, `CommunityCenterRooms` with `rooms`, `changeOptions`, `choose`, `toggle`); `…/farm/CommunityCenterSlots.kt` gains only `CommunityCenterSlotResolver.changeOptions(slotId, placement)`; `test/…/checklists/communitycenter/CommunityCenterRoomsTest.kt` (26 tests, all pass; `CommunityCenterSlotsTest` 18 still pass).
- Keys, order and placement reuse ASV-123's `recordKeys`, `neededCount`, `slotKey`, `CC_REMIX` and the resolver; no persisted name changed.
- Ported iOS cases (`CommunityCenterRemixTests`): `testStandardModeShowsExactlyTheServicesStandardBundles`, `testRemixedModeShowsOneBundlePerSlotTheDefaultWhenUnset`, `testRemixedModeShowsTheSavedChoiceAndTheSiblingsDefaultMovesOffIt`, `testAStaleOrDuplicateSavedChoiceFallsBackToTheDefault`, `testTheChangeMenuOffersTheSlotsOptionsLessASiblingsAndMarksItsOwn`, `testStandardModeOffersNoChange`, `testAChoicePersistsPerFarmAndSurvivesANewViewModel`, `testChoosingABundleASiblingHoldsOrOneNotOfferedWritesNothing`, `testProgressSurvivesSwitchingModeAndSlot`, `testTheSetFollowsTheFarmsFlagAndTheModeIsNeverStored`, `testARemixedOnlyBoxTogglesCcRemixedAndNeverTheService`, `testAStandardBoxInRemixedModeStillTogglesTheServiceByNameAndBundleName`, `testARoomTheRecordsLackShowsAfterTheirs` (as record order on the real tables), `testABundleThatListsMoreThanTheGameUsesSaysSoAndCompletesAtN`, `testEveryRemixedRowOfTheRealTableHasAnItemIDSoItsKeyIsBundleAndItem`, `testUnsetSlotsOfARoomNeverShareABundleOnTheRealTable` (menu half; placement half is ASV-123's), `testTheMissingBundleShowsInBothModesOnTheRealTables`. (`CommunityCenterRemixCompletionTests`): `testRemixedQualityCropsCompletesAtNeededNotAtItsPickCount`, `testRemixedAdventurersCompletesAtNeededNotAtItsPickCount`, `testRemixedDyeCountsBothAlternativesOfAGroupOnce`, `testARemixedRowCarriesItsAlternativeGroupAndAStandardRecordRowNone`.
- Not ported: `testRemixedOnWithoutATrackerOrSlotsIsStillStandard` (Android always has the store; an empty slot table is covered by the same `isEmpty` branch as ASV-123), `testAStandardBundleTheRecordsLackIsDrawnFromTheTableAndTogglesTheService` (cannot arise, see decisions), `testAToZDiffersFromInGameOrderOnARemixedOnlyBundle` and `testHideCompletedHides…` (ASV-202), `testACompletedRemixedAdventurersContributesNoShoppingLines` (ASV-204), `testTheSavedKeysAreTheFrozenLiterals` (already in `CommunityCenterSlotsTest`).
- Validate command green: `BUILD SUCCESSFUL`, `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`. (A first run failed only `SearchKeystrokePerformanceTest` at 162 ms with machine load average ~66 from parallel agents; the re-run passed. Not touched by this ticket.)
- Follow-ups: `pickNote` string to resources with S9 languages (D9).
