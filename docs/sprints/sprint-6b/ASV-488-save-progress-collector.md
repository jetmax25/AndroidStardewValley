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
| iOS reads an item's first `key/…` and `value/…` leaf from an unordered Swift dictionary; Android takes the first in document order (`SaveProgressCollector.Item`). Same result for every save shape (one key, one value). | Determinism. |
| Divergence (Android only, hardening against a crafted file): an item leaf is recorded only within `MAX_ITEM_LEAF_DEPTH` = 4 elements below the section (`item` plus three; every path the snapshot reads fits: `value/Friendship/Points`, `value/ArrayOfInt/int`, `value/ArrayOfBoolean/boolean`, `key/Vector2/X`); a leaf's text is read only at a leaf; and of an item only the leaves a rule reads are kept (the first under `key`, the first at or under `value`, and `value/string`, `value/ArrayOfInt/int`, `value/ArrayOfBoolean/boolean`, `value/Friendship/{Points,Status,RoommateMarriage}`), with no path joined. Section matching compares names directly (the player sections by name under the player root or its `stats`; the root sections by name at depth 2), so every per-element step compares a fixed number of names, each at most `SaveXmlReader.MAX_NAME_LENGTH` long. iOS joins every leaf's path and keeps every leaf. | Reviews of #267: a 330 KB staircase (`<a><b/>` × 30 000 in an item's key) cost the square of its size (out of memory on a 512 MB heap); whitespace between closing tags in an item, read at every element end, cost the square of its size (5.7 s at 5 MB); distinct leaf names under a long-named element cost memory per leaf. Same precedent as ASV-474's `checkProlog`. |
| Divergence (Android only), an out-of-ticket edit to `SaveXmlReader.kt` (authorized by the orchestrator in the review of #267; listed under A19): an element or attribute name longer than `SaveXmlReader.MAX_NAME_LENGTH` = 256 characters (as written, prefix included) is `MalformedXml` with its line, checked in `startElement`. `checkProlog` is untouched. Evidence for 256: the longest element name in the fixtures (`app/src/test/resources/saves/*.xml`, iOS's copies) is 22 (`specificMonstersKilled`); the game's `XmlSerializer` names are its C# member and type names, tens of characters at most; 256 is over ten times that and under the JDK parser's own 1000-character limit, so the tests reach the reader's check on both parsers. | Review of #267: every per-element path join (`SaveXmlReader`'s wanted-path join, the collector's) costs the length of the names it joins, so one long-named element with many children was quadratic in time (600 KB → 13 s) and, with distinct leaf names, in memory (472 KB → out of memory at 512 MB). The JDK parser hides it (it refuses names over 1000 characters); Android's Expat has no name limit. Attribute names are checked too, since every element's attributes are copied for the sink. |
| Divergence (Android only), in `SaveXmlReader.kt`: an element with more than `SaveXmlReader.MAX_ATTRIBUTES` = 64 attributes is `MalformedXml`, checked before any attribute name is fetched. Evidence for 64: the most attributes on one element in all the fixtures is 2 (`xmlns:xsi` and `xmlns:xsd` on the root of `pc16.farm.xml`, `meadowlands16.farm.xml`, `v14`/`v15`; `xmlns:p3` and `p3:type` on `mobile16.farm.xml`'s `GameLocation`; `pc16`/`mobile16.SaveGameInfo.xml`'s root); the game writes at most `xmlns:*`, `xsi:type` and `xsi:nil`. The JVM cannot see the failure it guards; `tooManyAttributesAreRefusedBeforeAnyNameIsRead` pins the order. The constructor is `internal` for that test. | Round-3 review of #267 (row c, measured on an API 35 emulator): Android's Expat wrapper interns every attribute name fetched with `getQName` as one JNI global reference (ART's table holds 51,200), and this ticket's name check fetched every one, so one element with 52,000 distinct attribute names aborted even the header-only read and the preview. Rows a and b (distinct and colliding element names; on master before this ticket) are ASV-498's, by a unanimous 3-juror jury. |
| Notes for ASV-482: keep the item-leaf depth cap, the leaf-only text and `recordItemLeaf` when editing `didEnd`; match the farmhand roots with fixed-index name comparisons (no join), as `playerRoot` does for the host; a farmhand past the cap gets no `Sections` (only its name and id), so the skipped list stays bounded; the name ceiling and the attribute bound hold under the farmhand roots as under the host's. Add the long-name, staircase, whitespace and many-children (few distinct names) cases under both farmhand roots (1.6 `farmhands/Farmer`, pre-1.6 `…/indoors/farmhand`). | Reviews of #267. |
| Until ASV-482 adds farmhand roots, a farmhand's `goldenWalnutsFound` is not excluded (the walnut read skips only a farmhand player root, which this ticket does not yet recognise); farmhand sections (`SaveGame/farmhands/Farmer/fishCaught`) are never read, as no path matches them. | Scope: farmhands are ASV-482's. |

## Close-out

- Files: new `saveimport/SaveProgressCollector.kt`; `SaveFolderReader.kt` (`snapshot` × 3, one `opening`); `SaveImportItems.kt` (`read(items): SaveSnapshot`); new tests `SaveProgressRulesTest.kt`, `SaveFixtures.kt` (moved); `SaveImportReaderTest.kt` (reads the snapshot, `theItemsRuleReturnsTheSnapshot`); `SaveImportHeaderTest.kt` (fixture object moved out).
- `playerRoot(stack): Boolean?` returns true for `SaveGame/player` and null otherwise; `Player(isHost, isCapped)`, the walnut rule (`player?.isHost != false`) and the `isCapped` guard are in place, so ASV-482 adds the farmhand cases to `playerRoot`, the farmhand list and `snapshot`'s farmhand loop.
- Sanity read of `pc16.farm.xml` and `mobile16.farm.xml` through `SaveFolderReader.snapshot` (a throwaway test, deleted): the same snapshot for both, no warnings, no unmapped keys, decoys excluded (farmhand fish, the Farm-location bundles, the nested `CommunityCenter`), `Pantry/0` trimmed to 4 flags, mastery 15000 with perks {0, 2}. ASV-489 pins these.
- Reviews of #267 (Android only cases in `SaveProgressRulesTest`, each with `@Test(timeout)` where it guards time):
  - `aDeepStaircaseInsideAnItemSnapshotsAndLeavesTheOtherItemsAlone`: a 30 000-deep staircase inside a `fishCaught` item reads; the item beside it and `friendshipData` read as before; a key nested past the cap (`key/a/b/string`) is not read, whatever the heap.
  - `aNameOverTheCeilingIsMalformedThroughTheHeaderReadAndTheSnapshot`: a 257-character element or attribute name is `MalformedXml` through `SaveFolderReader.read` and `snapshot`; 256 reads.
  - `longNamesWithManyChildrenReadInLinearTime`: 256-character names with 60 000 children each (100 distinct names, reused: Android interns each distinct name) under the player root, under `stats`, at the root's depth 3 (the reader's wanted-path join) and 4, and inside an item's key and value; the fish, mastery and bundle beside them read, no key is unmapped.
  - `anElementWithTooManyAttributesIsMalformedThroughEveryRead`: 64 attributes read; 65 is `MalformedXml` through the header read, the snapshot and the `SaveGameInfo` preview.
  - `tooManyAttributesAreRefusedBeforeAnyNameIsRead`: drives `startElement` with counting attributes; 65 are refused with no `getQName` call.
  - Pinning cases (round 3; each kills a mutant the suite let through): `aBareKeyElementIsNotAKey`, `theFirstKeyAndTheFirstValueInDocumentOrderWin`, `valuesOutsideStatsAreNotTheStats`, `bundleDataBelowTheRootsChildrenIsNotRead`, `anElementNamedLikeValueIsNotTheValue`, `anIntUnderAnotherArrayIsNotTheFishCount`.
  - `whitespaceBetweenClosingTagsInsideAnItemReadsInLinearTime`: 8 000 nested `<a>` closed with 1 000 spaces after each (about 8 MB) inside an item key (about 0.06 s; 5 s timeout).
- Mutation proof (each applied to `SaveProgressCollector.kt`, run against `SaveProgressRulesTest` + `SaveImportReaderTest`, then reverted; the file was compared byte for byte with the original after):

| Mutation | Result |
|---|---|
| No flag trim (the `flags.take(slots)` line disabled) | `testBundleFlagsAreTrimmedToTheSlotCount` fails |
| Roommate rule removed (`RoommateMarriage` check → `false`) | `testRoommateMarriageReadsAsRoommate` fails |
| An empty section treated as missing (warn when a seen section holds nothing) | `testAnEmptySectionIsNoWarningAndAnAbsentOneIs` fails |
| Flags trimmed before `bundleData` is parsed (the two loops swapped) | `testBundleFlagsAreTrimmedToTheSlotCount` fails |
| Item-leaf depth cap removed (review B1) | first run: `aDeepStaircaseInsideAnItemSnapshotsAndLeavesTheOtherItemsAlone` fails with `OutOfMemoryError: Java heap space`; after the second review it fails on the heap-independent assertion (`{(O)145=3}` expected, the nested key read), and `whitespaceBetweenClosingTagsInsideAnItemReadsInLinearTime` fails too |
| Name ceiling removed (both checks in `SaveXmlReader.startElement`) | `aNameOverTheCeilingIsMalformedThroughTheHeaderReadAndTheSnapshot` fails |
| Text read at every element end (`buffer.toString().trim()` before the leaf branches) | `whitespaceBetweenClosingTagsInsideAnItemReadsInLinearTime` times out at 5 s |

| Attribute bound removed (round 3) | `anElementWithTooManyAttributesIsMalformedThroughEveryRead` and `tooManyAttributesAreRefusedBeforeAnyNameIsRead` fail |
| Attribute bound checked after the `getQName` loop | `tooManyAttributesAreRefusedBeforeAnyNameIsRead` fails |
| A bare `<key>text</key>` taken as the key (`parts >= 1`) | `aBareKeyElementIsNotAKey` fails |
| The last key wins | `theFirstKeyAndTheFirstValueInDocumentOrderWin` and `longNamesWithManyChildrenReadInLinearTime` fail |
| The last value wins | `theFirstKeyAndTheFirstValueInDocumentOrderWin` fails |
| `Values` matched under any parent at the player's depth 2 | `valuesOutsideStatsAreNotTheStats` fails |
| `bundleData` matched at depth 2 to 4 | `bundleDataBelowTheRootsChildrenIsNotRead` fails |
| `valueX` taken as `value` (`startsWith("value")`) | `anElementNamedLikeValueIsNotTheValue` fails |
| `value/<any>/int` taken as `value/ArrayOfInt/int` | `anIntUnderAnotherArrayIsNotTheFishCount` fails |

The no-trim, roommate and empty-section mutations were re-run after the item rework: each still fails its test (the roommate one also fails the staircase case's Krobus assertion). Round-3 mutations ran against every `saveimport` test.

## Files outside Scope

- `test/…/saveimport/SaveImportHeaderTest.kt`: the `SaveFixtures` object moved to `SaveFixtures.kt` (nothing else changed).
- `…/saveimport/SaveXmlReader.kt`: the name-length ceiling (round 2) and the attribute bound (round 3), the `internal` constructor, and the KDoc line naming ASV-498's open gaps; authorized by the orchestrator in the reviews of #267. `checkProlog` is untouched.
- `docs/sprints/sprint-6b/ASV-498-save-reader-name-interning.md` (new), `LANES.md` (the ASV-498 row, 498 in ASV-486's Depends on and the graph), `README.md` (the ASV-498 row, ASV-486's Depends on, the ticket count): authorized in the round-3 review of #267.

- Validate: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` green locally (`-Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`).
