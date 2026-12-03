# ASV-487: Show a co-op save's players in the import preview, each with its own switch

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-480 (known players, farmhand writes), ASV-486 (`SaveImportScreen.kt`, `SaveImportRoutes.kt`; ASV-479's model and preview under it) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportViewModel.swift:46` (`turnedOffPlayers`) and the farmhand diffs made off the main actor; `SaveImportPreview.swift:267-275` ("Players: 2 new, 1 updated"), the skipped-farmhand warning lines (`:286-299`); `SaveImportViews.swift` (the Players card on a co-op save only); tests `SaveImportFeatureTests/SaveImportCoopTests.swift`.

## Scope

- `…/saveimport/SaveImportModel.kt` (after ASV-479): the farmhand diffs (ASV-484's `FarmhandImport.make` over ASV-480's known players) made off the main thread; one switch per farmhand, on by default, none for a removed one; "Apply" enabled when any category or any farmhand writes; the switched-on farmhands handed to the one apply.
- `…/saveimport/SaveImportPreview.kt` (after ASV-479): the Players card rows (the farmhand's name, "New" / the existing player's name / "Removed"), the applied line "Players: N new, M updated", skipped farmhands listed as warnings (blank cabin, no id, repeated id, over the limit).
- `ui/saveimport/SaveImportScreen.kt` (after ASV-486): the Players card on a co-op save only.

## Out of scope

- The writes themselves (ASV-480). Hand-adding or renaming players (S6a-406).

**Files:** `…/saveimport/{SaveImportModel,SaveImportPreview}.kt`, `ui/saveimport/SaveImportScreen.kt`; new `test/…/saveimport/SaveImportCoopTest.kt`; `test/…/ui/saveimport/SaveImportScreenshotTest.kt` (after ASV-486), `save_import_coop_light` golden. About 350 lines.

## Acceptance criteria

- [ ] `SaveImportCoopTest` ports `SaveImportCoopTests` by name: `testACoopSavePreviewListsThreePlayers`, `testApplyHandsTheFarmhandsLeftOnToTheSameWrite`, `testATurnedOffFarmhandIsNotWritten`, `testAFarmhandAloneMakesThePreviewApplicable`, `testASinglePlayerSaveShowsNoPlayers`, `testFarmhandDiffsAreMadeOffTheMainActor` (off the main thread), `testReadingShowsBeforeAnyStoreRead`, `testASinglePlayerSaveReadsNoCoopPlayers`, `testARemovedPlayerRowSaysSoAndHasNoSwitch`.
- [ ] Golden `save_import_coop_light` (ASV-482's co-op save against an empty farm), exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
