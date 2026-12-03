# ASV-482: Collect each farmhand's sections, and commit a co-op test save

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-475 (`SaveProgressCollector.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveProgressCollector.swift` (`farmhandLimit = 64` 37; `playerRoot` 148-157: `SaveGame/farmhands/Farmer` (1.6) and a pre-1.6 cabin's `…/indoors/farmhand`; `snapshot(header:)` 209-245: each farmhand's own player sections, skipped as `blankCabin`, `noUniqueMultiplayerID`, `duplicateID` (the host's or an earlier farmhand's id) or `overLimit`); `SaveSnapshot.swift:95-119` (`SaveFarmhand`, `SaveSkippedFarmhand.Reason`); the co-op fixture `StardewValleyGuideTests/CoopSaveImportTests.swift` from line 10 (`CoopSaveFixture`: pc16's `<farmhands>` block replaced by Ben `111111`, Ana `222222` and one empty cabin) and the inline XML in `Packages/SaveImport/Tests/SaveImportTests/CoopSaveRulesTests.swift:53`; tests `CoopSaveRulesTests.swift` (read half).

## Scope

- `…/saveimport/SaveProgressCollector.kt` (after ASV-475): the farmhand roots; each farmhand's player sections only (the world sections are read once, as the host's); up to 64; the four skip reasons; `SaveSnapshot.farmhands` and `skippedFarmhands` filled.
- Test helper `test/…/saveimport/CoopSaveFixture.kt`: builds the co-op save from `pc16.farm.xml` exactly as iOS's `CoopSaveFixture` does.
- **The demo's co-op save as a file:** commit `app/src/test/resources/saves/coop16/coop16` (the farm file, named like its folder, as the folder reader requires) and `app/src/test/resources/saves/coop16/SaveGameInfo` (a copy of `pc16.SaveGameInfo.xml`), written once from `CoopSaveFixture`. A test asserts the committed farm file equals what the helper builds, so the file cannot drift. The resources `README.md` records it as generated from pc16 (values invented, as iOS's). The sprint-6b exit demo pushes this folder to the emulator.

## Out of scope

- The farmhand diff (ASV-484), mapping (477), apply (480), the Players card (487).

**Files:** `…/saveimport/SaveProgressCollector.kt`; new `test/…/saveimport/{CoopSaveFixture,CoopSaveRulesTest}.kt`; new `app/src/test/resources/saves/coop16/{coop16,SaveGameInfo}`, `app/src/test/resources/saves/README.md` (after ASV-474). About 350 lines.

## Acceptance criteria

- [ ] `CoopSaveRulesTest` read half ports by name: `testTheCoopSaveYieldsThreePlayersWithTheirOwnFriendshipAndFish`, `testWalnutsAndBundlesAreReadOnceAsShared`, `testTheHostSnapshotIgnoresFarmhands`, `testAFarmhandWithoutAnIdOrWithARepeatedIdIsSkipped`, `testTheFarmhandCapHoldsAndParsingStaysQuick`, `testAPre16CabinFarmhandImportsThroughTheUnchangedReader`.
- [ ] `theCommittedCoopSaveIsTheFixture`: `saves/coop16/coop16` equals `CoopSaveFixture.farmXml()` byte for byte, and ASV-474's folder reader reads the `coop16` folder as a save with two farmhands and the blank cabin skipped.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The co-op save is committed as a folder named like its farm file. | The exit demo needs a real file to pick (plan review of #204), and the folder reader needs the farm file named like the folder (`SaveFolderReader.swift:38-48`). |

## Close-out

(Implementer fills.)
