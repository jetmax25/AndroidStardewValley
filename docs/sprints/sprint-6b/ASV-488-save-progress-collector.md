# ASV-488: Collect a save's progress into a snapshot: the host's sections and the world's

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-475 (`SaveSnapshot.kt`, `SaveProgressValues.kt`), ASV-490 (`SaveImportItems.kt`; `SaveFolderReader.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveProgressCollector.swift` (the `SaveXMLEventSink` 4-8 riding ASV-474's pass; `Section` 24-32 in warning order: `CommunityCenter`, `LibraryMuseum`, `bundleData`, `mailReceived`, `fishCaught`, `cookingRecipes`, `recipesCooked`, `craftingRecipes`, `basicShipped`, `goldenWalnutsFound`, `collectedNutTracker`, `secretNotesSeen`, `friendshipData`, `specificMonstersKilled`, `achievements`, then the never-warned `bundles`, `areasComplete`, `museumPieces`, `Values`; `playerRoot` 148-157 for the host root `SaveGame/player`; `build` 247-360: item ids qualified, bundle flags trimmed to the slot count 314-322, hearts, roommate 339-349, mastery nil on 1.5 at 354-356); `SaveFolderReader.snapshot(…)` (the header and the snapshot from one pass); `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportReader.swift:55-65` (`read(_ items:) throws -> SaveSnapshot`); tests `Packages/SaveImport/Tests/SaveImportTests/SaveProgressRulesTests.swift` (the seven cases that read a save through its `snapshot(player:root:version:)` helper, 21-34).

## Scope

Under `…/saveimport/`:

- New `SaveProgressCollector.kt`: the event sink on ASV-474's `SaveXmlReader` pass; the host's player sections read relative to `SaveGame/player`; the world sections (`bundleData`, `collectedNutTracker`, the `CommunityCenter` / `LibraryMuseum` locations told apart by their `xsi:type` attribute, `goldenWalnutsFound` at any depth); a missing section → a `missingSection` warning and its category is never touched (an **empty** section is no warning); an unusable key goes to `unmappedKeys` as `field:raw`; bundle flags trimmed to the slot count; `Married` + `RoommateMarriage=true` reads as roommate; `mastery` nil on a 1.5 save, 0 on a 1.6 save without the stat. The player-root function is shaped so ASV-482 only adds the farmhand roots.
- `SaveFolderReader.kt` (ASV-474's file, after ASV-490): `snapshot(farm, saveGameInfo)` and the folder form's `snapshot`: the header and the snapshot from **one** read; the header equals the header-only read.
- `SaveImportItems.kt` (ASV-490's file): `read(items)` returns the `SaveSnapshot` (header inside), as iOS's `read` does, instead of the resolved streams ASV-490 returns. This is the one entry the model (ASV-491) calls.

## Out of scope

- Farmhands (ASV-482). The fixture tests (ASV-489). Comparing with the farm (ASV-476). Walnuts and achievements are read for the preview's information rows only.

**Files:** new `…/saveimport/SaveProgressCollector.kt`; `…/saveimport/SaveFolderReader.kt` (adds `snapshot`), `…/saveimport/SaveImportItems.kt` (returns the snapshot); new `test/…/saveimport/SaveProgressRulesTest.kt`; `test/…/saveimport/SaveImportReaderTest.kt` (its cases now read a snapshot; after ASV-490). About 450 lines.

## Acceptance criteria

- [ ] `SaveProgressRulesTest` ports the seven `SaveProgressRulesTests` cases that read a save, by name, with iOS's inline-XML helper: `testAWordIdQualifiesAndAnUnusableKeyGoesToUnmappedKeysWithItsField`, `testAnUnparsableBundleDefinitionIsKeptRawAndListedUnmapped`, `testAnEmptySectionIsNoWarningAndAnAbsentOneIs`, `testMasteryIsNilOn15AndZeroOn16WithoutTheStat`, `testTheHeaderReadIsTheSameWithAndWithoutTheProgressPass`, `testBundleFlagsAreTrimmedToTheSlotCount`, `testRoommateMarriageReadsAsRoommate`.
- [ ] `SaveImportReaderTest` (ASV-490's cases) still passes with `read(items)` returning a `SaveSnapshot`; `theItemsRuleReturnsTheSnapshot`: the files form over `pc16` returns the same snapshot as `SaveFolderReader.snapshot` over the same streams.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the value rules (ASV-475) and the fixture tests (ASV-489). About 440 iOS lines: the collector without the farmhand roots about 310, seven rules cases about 115, the snapshot read about 14. | Plan review of #204 (round 2, finding 3). |
| (Planning) ASV-490 lands the items rule returning the resolved streams; this ticket makes it return the snapshot. | The snapshot does not exist before this ticket; iOS's `read` returns a `SaveSnapshot` (`SaveImportReader.swift:55`). |

## Close-out

(Implementer fills.)
