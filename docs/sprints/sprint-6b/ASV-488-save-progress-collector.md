# ASV-488: Collect a save's progress into a snapshot: the host's sections and the world's

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-475 (`SaveSnapshot.kt`, `SaveProgressValues.kt`), ASV-490 (`SaveImportItems.kt`; `SaveFolderReader.kt` order) |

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

- [x] `SaveProgressRulesTest` ports the seven `SaveProgressRulesTests` cases that read a save, by name, with iOS's inline-XML helper: `testAWordIdQualifiesAndAnUnusableKeyGoesToUnmappedKeysWithItsField`, `testAnUnparsableBundleDefinitionIsKeptRawAndListedUnmapped`, `testAnEmptySectionIsNoWarningAndAnAbsentOneIs`, `testMasteryIsNilOn15AndZeroOn16WithoutTheStat`, `testTheHeaderReadIsTheSameWithAndWithoutTheProgressPass`, `testBundleFlagsAreTrimmedToTheSlotCount`, `testRoommateMarriageReadsAsRoommate`.
- [x] `SaveImportReaderTest` (ASV-490's cases) still passes with `read(items)` returning a `SaveSnapshot`; `theItemsRuleReturnsTheSnapshot`: the files form over `pc16` returns the same snapshot as `SaveFolderReader.snapshot` over the same streams.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the value rules (ASV-475) and the fixture tests (ASV-489). About 440 iOS lines: the collector without the farmhand roots about 310, seven rules cases about 115, the snapshot read about 14. | Plan review of #204 (round 2, finding 3). |
| (Planning) ASV-490 lands the items rule returning the resolved streams; this ticket makes it return the snapshot. | The snapshot does not exist before this ticket; iOS's `read` returns a `SaveSnapshot` (`SaveImportReader.swift:55`). |
| `SaveImportReader.read(items): SaveSnapshot` is the public entry; ASV-490's lending form `read(items, block)` stays, `internal`, for the streams-closed test; `header(items)` is removed (its tests read `read(items).header`). | Orchestrator note: the ticket's "resolved streams" wording was stale; iOS has one `read`. |
| The items rule now reads the farm file and closes it before `SaveGameInfo` is opened (through `SaveFolderReader.snapshot(openFarm, openSaveGameInfo)`), so an unsupported farm file never opens `SaveGameInfo`; `aThrowStillClosesEveryOpenedStream` now expects `["Mira_1"]`. | iOS `read(saveGameInfo:farmFile:sink:)` reads the farm file first and the preview only after it succeeds. |
| One `opening` helper (`SaveFolderReader.opening`, `internal`) serves the folder, files and items forms; `SaveImportItems.kt`'s copy is gone. | Orchestrator note: two copies of one opener. |
| `SaveFolderReader` gets a `snapshot` twin of each `read` form (folder, openers, streams); the items rule resolves its own openers (`resolve` → `files`) and calls the openers form, so there is one folder-form entry. | iOS `snapshot(folderURL:)` / `snapshot(saveGameInfo:farmFile:)`. |
| `SaveFixtures` moved from `SaveImportHeaderTest.kt` to its own `test/…/saveimport/SaveFixtures.kt` (an out-of-ticket edit to `SaveImportHeaderTest.kt`: the block is moved, nothing else changes). | `SaveImportReaderTest.theItemsRuleReturnsTheSnapshot` reuses it (orchestrator note). |
| Divergence: numbers are parsed as Swift's `Int(text)` (sign + ASCII digits, 64-bit, `swiftInt`). A count past Kotlin's `Int` range (a `uint` stat, a points or walnut value) is clamped to it; an id past it (secret note, achievement, bundle index) goes to `unmappedKeys`. iOS keeps the 64-bit value. | `SaveSnapshot`'s fields are `Int` (ASV-475); no real save reaches 2^31. |
| Divergence (no effect on a game save): `unmappedKeys` sorts by UTF-16 code unit (Kotlin `sorted()`); Swift sorts `String` by Unicode canonical order. They differ only on non-ASCII text with canonically equivalent forms or characters past U+FFFF. | No portable equivalent in the JDK without a collator; save keys are ASCII. |
| iOS reads an item's first `key/…` and `value/…` leaf from an unordered Swift dictionary; Android takes the first in document order (`LinkedHashMap`). Same result for every save shape (one key, one value). | Determinism. |
| Divergence (Android only, hardening against a crafted file): an item leaf is recorded only within `MAX_ITEM_LEAF_DEPTH` = 4 elements below the section (`item` plus three; every path the snapshot reads fits: `value/Friendship/Points`, `value/ArrayOfInt/int`, `value/ArrayOfBoolean/boolean`, `key/Vector2/X`), and no path is joined for a deeper leaf; a leaf's text is read only at a leaf. iOS joins every leaf's path. **ASV-482 must keep the cap when it edits `didEnd`.** | Review of #267 (B1): a 330 KB staircase (`<a><b/>` × 30 000 in an item's key) cost the square of its size and ran out of memory on a 512 MB heap, breaking `SaveXmlReader`'s "deep nesting stays linear". Same precedent as ASV-474's `checkProlog`. Every other per-element step is bounded by depth already (the player-section join only within 2 levels, the root-section join only within 4). |
| Until ASV-482 adds farmhand roots, a farmhand's `goldenWalnutsFound` is not excluded (the walnut read skips only a farmhand player root, which this ticket does not yet recognise); farmhand sections (`SaveGame/farmhands/Farmer/fishCaught`) are never read, as no path matches them. | Scope: farmhands are ASV-482's. |

## Close-out

- Files: new `saveimport/SaveProgressCollector.kt`; `SaveFolderReader.kt` (`snapshot` × 3, one `opening`); `SaveImportItems.kt` (`read(items): SaveSnapshot`); new tests `SaveProgressRulesTest.kt`, `SaveFixtures.kt` (moved); `SaveImportReaderTest.kt` (reads the snapshot, `theItemsRuleReturnsTheSnapshot`); `SaveImportHeaderTest.kt` (fixture object moved out).
- `playerRoot(stack): Boolean?` returns true for `SaveGame/player` and null otherwise; `Player(isHost, isCapped)`, the walnut rule (`player?.isHost != false`) and the `isCapped` guard are in place, so ASV-482 adds the farmhand cases to `playerRoot`, the farmhand list and `snapshot`'s farmhand loop.
- Sanity read of `pc16.farm.xml` and `mobile16.farm.xml` through `SaveFolderReader.snapshot` (a throwaway test, deleted): the same snapshot for both, no warnings, no unmapped keys, decoys excluded (farmhand fish, the Farm-location bundles, the nested `CommunityCenter`), `Pantry/0` trimmed to 4 flags, mastery 15000 with perks {0, 2}. ASV-489 pins these.
- Review of #267 (B1): `SaveProgressRulesTest.aDeepStaircaseInsideAnItemSnapshotsAndLeavesTheOtherItemsAlone` (Android only) reads a 30 000-deep staircase inside a `fishCaught` item without error; the item beside it and `friendshipData` read as before.
- Mutation proof (each applied to `SaveProgressCollector.kt`, run against `SaveProgressRulesTest` + `SaveImportReaderTest`, then reverted; the file was compared byte for byte with the original after):

| Mutation | Result |
|---|---|
| No flag trim (the `flags.take(slots)` line disabled) | `testBundleFlagsAreTrimmedToTheSlotCount` fails |
| Roommate rule removed (`RoommateMarriage` check → `false`) | `testRoommateMarriageReadsAsRoommate` fails |
| An empty section treated as missing (warn when a seen section holds nothing) | `testAnEmptySectionIsNoWarningAndAnAbsentOneIs` fails |
| Flags trimmed before `bundleData` is parsed (the two loops swapped) | `testBundleFlagsAreTrimmedToTheSlotCount` fails |
| Item-leaf depth cap removed (review B1) | `aDeepStaircaseInsideAnItemSnapshotsAndLeavesTheOtherItemsAlone` fails with `OutOfMemoryError: Java heap space` |

- Validate: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` green locally (`-Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`).
