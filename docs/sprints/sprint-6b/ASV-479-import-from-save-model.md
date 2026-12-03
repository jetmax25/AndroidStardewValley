# ASV-479: Port the import preview's words and the help text

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-477 (the mapping's item names; the diff types under it) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportPreview.swift` (342 lines: `SaveImportPreview` 6-78, the fact rows Farmer / Farm / Date ("Summer 17, Year 3") / Farm type / Game version, one category row per changed category with its title (`title(_:)` 80) and counts ("Museum: +2 donated, 1 removed"), "Show N changes (X)" / "Hide changes (X)", "Removed: X"; `information(_:)` 98 for walnuts and achievements; `category(…)` 107-208; `date` 210, `farmType` 214, `warning` 278 and `sectionName` 289 ("<section> isn't in this save, so the app leaves it as it is."), `displayName(unmapped:itemName:)` 312 ("Remixed bundles aren't imported yet: X"), `spelledOut` 328; the player rows `player` 230, `skippedWarnings` 253 and `playersSummary` 268 are ASV-487's); `SaveImportHelp.swift` (39 lines: "Where are my saves?", every platform's folder including Android's `Android/data/com.chucklefish.stardewvalley/files/Saves`, the consoles line).

## Scope

- New `…/saveimport/SaveImportPreview.kt`: `SaveImportPreview.make(snapshot, diffs, farm)` as a pure function over the snapshot (ASV-488's type, from ASV-475), the per-category diffs (ASV-476/483/484) and the current farm state's names (ASV-477's mapping): the fact rows, category rows and counts, information rows, warnings, the "Not tracked by the app yet" rows (`displayName(unmapped:)`), and the help text. iOS strings verbatim, the help's Android paragraph as iOS writes it (alpha fence, no copy edits). The player rows are left for ASV-487.

## Out of scope

- The model and its phases (ASV-491, 492). The Players card (ASV-487). The screen and help sheet (ASV-486).

**Files:** new `…/saveimport/SaveImportPreview.kt`; new `test/…/saveimport/SaveImportPreviewTest.kt`. About 450 lines.

## Acceptance criteria

- [ ] `SaveImportPreviewTest`: `testRemixedBundlesReadAsNotImportedYet` (its direct `displayName(unmapped:)` half, `SaveImportExtendedPreviewTests.swift:104`); `eachCategoryTitleAndCountReadsAsIOS` (one row per category, iOS words); `theDateAndFarmTypeFactsReadAsIOS` ("Summer 17, Year 3", "Wilderness"); `everyWarningReadsAsIOS` (unrecognised farm type, SaveGameInfo mismatch, a missing section); `theHelpTextListsEveryPlatformAndTheConsoleLine` (the words; the model's test is ASV-491's).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The words are a pure function, tested directly here; the iOS tests that reach them through the view model (`SaveImportExtendedPreviewTests`) are ported with the model (ASV-491). About 370 iOS lines (`SaveImportPreview.swift` without the player rows about 330, help 39). | Plan review of #204 (round 2, finding 3): the model and the words together ported about 1,050 iOS lines. |

## Close-out

(Implementer fills.)
