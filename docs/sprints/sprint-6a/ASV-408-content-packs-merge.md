# ASV-408: Discover and merge content packs, hide fixture packs, and keep the merged item graph on standard bundles (BACKLOG 5.6, 8.3.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Content packs toggle
**Backlog:** `docs/sprints/BACKLOG.md` 5.6, 8.3.8 (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/ContentPacks.swift:12` (`fixture: true` = test data), `:33-35` (`maxPacks` 32, `maxRowsPerPackTable` 20,000), `:37-46` (`includesFixturePacks`, off by default), `:48-61` (`installedPacks`: fixtures hidden unless included), `:63-80` (`setActivePacks`: deduplicated, sorted, visible only, capped at 32; returns whether the set changed; `packGeneration`), `:81-110` (vanilla views for widgets), `:112-125` (manifest fields), `:204-250` (discovery: `Packs/<id>/manifest.json`, `id` equals the folder, non-blank fields, tables `X` or `X.json`, sorted by id), `:253-277` (per-table load; undecodable rows dropped; a table over the bound is not merged), `:280-301` (the merged view; the item graph from **standard-variant bundles only**, `:290`), `:315-409` (`ContentPackMerge`: add and override only — a pack villager whose name is taken is dropped with its gift rows; pack gift rows renamed to the villager's name; duplicate items and gifts dropped; overrides may set only `GiftTastes.taste`, to one of five tastes); `Packages/GuideData/Resources/Packs/test/` (= Android `assets/guidedata/Packs/test/`, synced by `tools/sync_ios_content.py`); tests `GuideDataTests/ContentPackMergeTests.swift` (14), `ContentPackBundleTests.swift`.

**The only S6a edit of `guidedata/GuideData.kt`.**

## Scope

- New `…/guidedata/ContentPacks.kt`: `ContentPackManifest` (with optional `fixture`), discovery over `Packs/` (a `list(path): List<String>` added to `GuideDataSource` **with a default body returning an empty list**, so the interface stays a `fun interface` and the test files that pass it as a SAM lambda (`GuideDataSource { path -> … }`) compile unchanged; `AssetGuideDataSource` overrides it with `AssetManager.list`, `FileGuideDataSource` with `File.list`; review of #204), per-table loading with the drop and bound rules, and `ContentPackMerge.merge(villagers, giftTastes, items, packs)` — pure, every loop bounded as iOS.
- `…/guidedata/GuideData.kt`:
  - constructor flag `includeFixturePacks: Boolean = false` (README decision 13; BACKLOG 5.6: fixtures never show to players);
  - `installedPacks()`, `setActivePacks(ids): Boolean`, `packGeneration: StateFlow<Int>` (bumps only when the set changes);
  - `villagers()` and `giftTastes()` return the merged rows while a pack is active and the vanilla rows otherwise (byte-identical output with no pack); `vanillaVillagers()` / `vanillaGiftTastes()` for S8 widgets;
  - `itemGraph()` rebuilds from the merged gift tastes and still passes only `STANDARD_BUNDLE_VARIANT` bundles (`GuideData.kt:75`; BACKLOG 8.3.8: the merged graph must re-apply the filter), cached per `packGeneration`.
- The active set lives in memory; which farm's list is applied is ASV-409.

## Out of scope

- Applying a farm's list, cache refreshes (ASV-409). Avatars (ASV-410). The Farm Settings switches (ASV-403). Attributions in More (S7).

**Files:** new `…/guidedata/ContentPacks.kt`; `…/guidedata/GuideData.kt` (and its `GuideDataSource` interface in the same file); tests new `test/…/guidedata/{ContentPackMergeTest,ContentPackBundleTest}.kt`. About 500 lines.

## Acceptance criteria

- [x] `ContentPackMergeTest` ports by name: `testWithThePackOffItsVillagerIsAbsentAndTheVanillaTasteHolds`, `testWithThePackOnItsVillagerShowsByNameAndItsOverrideApplies` (Abigail + `(O)66` → hate), `testTurningThePackOffRestoresVanillaAndDeletesNothing`, `testWithNoPackTheOutputIsByteIdenticalToVanilla`, `testAFixturePackIsHiddenAndInertUnlessFixturesAreIncluded`, `testAPackWithoutTheFixtureFlagIsListedWithFixturesOff`, `testAPackVillagerNamedLikeAVanillaOneIsDroppedWithItsRows`, `testEveryPackTableDecodes`, `testAnOverrideWithNoTargetOrAFieldNotAllowedIsSkipped`, `testOnlyMaxPacksFoldersAreRead`, `testATableOverTheRowBoundIsNotMerged`, `testTheVanillaViewsIgnoreTheActivePacks`; plus `theMergedItemGraphHasOnlyStandardBundles` (8.3.8: a remixed bundle never appears in "Needed for").
- [x] `ContentPackBundleTest`: `testTheTestPackManifestLoadsFromItsPacksFolder` (from `app/src/main/assets`), `testTheVanillaVillagersAreUnchangedByThePack`.
- [x] `setActivePacks` returns false and keeps `packGeneration` for an unchanged set, true and bumps it once for a change.
- [x] Validate command green; `python3 tools/sync_ios_content.py --check` unchanged.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fixture packs shown only through a constructor flag tests pass. | README decision 13. |
| `GuideDataSource.list` has a default body (empty). | `GuideDataSource` is a `fun interface` (`GuideData.kt` about line 19) built as a lambda in many test files in other lanes; an abstract second method would break them all. A source with no listing simply has no packs. |
| iOS's two timing tests, `testTheMergeAtItsBoundsIsTimed` and `testTurningThePackOnRebuildsWithinTheMainThreadBudget`, are not ported. | They time iOS's main-thread budget; Android merges off the main thread (ASV-409 applies packs from a coroutine), and the bounds themselves are pinned by `testOnlyMaxPacksFoldersAreRead` and `testATableOverTheRowBoundIsNotMerged`. A wall-clock test would be the CI flake class PROCESS removes. |
| No runtime fixture toggle: iOS `testAFixturePackIsHiddenAndInertUnlessFixturesAreIncluded` turns `includesFixturePacks` on and off on one loader; the port checks a default loader (hidden, `setActivePacks(["test"])` false, generation 0, output equal to vanilla) and a loader built with the flag (listed, `isFixture`, activatable). | The flag is a constructor parameter (README decision 13), so there is no "turn it off again" step to port. |
| `installedPacks()` and `setActivePacks()` are `suspend`. | Discovery reads `Packs/` through the source; `GuideData` never reads on the calling thread (its KDoc). |
| A `Packs/` entry is a pack folder only when the source lists children under it. | `AssetManager` has no "is directory"; a file lists nothing there and in `File.list`, so it is the one test both sources share (iOS filters `isDirectory` before the 32 cap). |
| Pack load errors are kept as `packLoadErrors()` on `GuideData`. | Android `GuideData` has no `loadErrors`; the iOS tests assert the messages, so the port does too, with iOS's wording. |
| The merged graph uses the merged items as well as the merged gift tastes; `items()` stays the vanilla table. | iOS `mergedPackTables` builds `ItemGraphIndex(items: result.items, …)` and keeps `vanillaItemRows` for the table; `itemGraph().allItems` is the merged list FarmCalc (ASV-416) reads. |
| `vanillaItemGraph()` added beside `vanillaVillagers()` / `vanillaGiftTastes()`. | iOS `vanillaLovedGifts(forVillager:)` reads the vanilla graph; S8 widgets need the same, and `testTheVanillaViewsIgnoreTheActivePacks` ports it through `vanillaItemGraph().lovedGiftItems`. |
| Standard bundles only: limited to the item graph (`GuideData.itemGraph`). | The ticket's Files line. BACKLOG 11.0.1 was decided by The Developer on 2026-12-03: Perfection counts the standard bundles on a remixed farm, as iOS does; ASV-448 implements it in the Perfection files. The graph's standard-only filter matches that decision. |
| Merged villager rows carry `id = name` (review of #212, finding 1). | iOS `GDVillager.id` is the name (`GDVillager.swift:11`); Android readers key on `VillagerRow.id` (Today's loved gifts, friendship writes), so a pack villager must read, join its renamed gift rows and persist under its name. Vanilla rows already have `id == name` (34/34). The two iOS assertions (`ContentPackMergeTests.swift:67, 69`) are ported. `ContentPackMerge.merge` keeps the raw rows as iOS `Result` does; `GuideData` maps them as iOS `dto` does. |
| iOS's search-entity assertion (`ContentPackMergeTests.swift:71-72`) moves to ASV-409. | Android's search index is built outside `GuideData` (`search/`), and ASV-409 owns its rebuild on `packGeneration`; its search test asserts `villager:<name>` for the pack villager. |
| Pack tables need `table`, `schemaVersion` and `contentVersion`; a listed table with no file logs `<label>: missing`; blank means spaces and tabs only (review of #212, findings 2-3). | iOS `PackTable` / `envelope(_:as:in:label:)` / `.whitespaces`. |
| The merged view is built once per generation under a `Mutex` (review of #212, finding 4). | Readers that ask together after a change (Today, search, Birthdays in ASV-409) share one build, and the merge's messages are logged once. |

## Close-out

- New `guidedata/ContentPacks.kt`: `ContentPack`, `ContentPackManifest` (optional `fixture`), `PackOverrideRow`, `DiscoveredPack`, `LoadedPack`; `ContentPacks` (discovery over `Packs/`, sorted, capped at 32, manifest checks; per-table reading row by row with undecodable rows dropped and counted, at most 20,001 rows decoded, a table over 20,000 marks the pack not merged); `ContentPackMerge.merge` (pure, iOS order and messages).
- `guidedata/GuideData.kt`: `GuideDataSource.list` (default empty; `AssetGuideDataSource` → `AssetManager.list`, `FileGuideDataSource` → `File.list`); constructor flag `includeFixturePacks = false`; `installedPacks()`, `setActivePacks(ids): Boolean`, `activePacks`, `packGeneration: StateFlow<Int>`, `packLoadErrors()`; `villagers()` / `giftTastes()` / `itemGraph()` merged while a pack is active and the vanilla objects themselves otherwise (`assertSame` in `testWithNoPackTheOutputIsByteIdenticalToVanilla`); `vanillaVillagers()`, `vanillaGiftTastes()`, `vanillaItemGraph()`; the merged view is built once per generation on the IO dispatcher and its graph re-applies `STANDARD_BUNDLE_VARIANT`.
- Tests: `ContentPackMergeTest` (16: the 12 iOS names, `theMergedItemGraphHasOnlyStandardBundles`, `setActivePacksBumpsTheGenerationOnlyOnAChange`, `aMissingOrIncompletePackTableIsLoggedAndNotMerged`, `concurrentReadersShareOneMergePerGeneration`), `ContentPackBundleTest` (2). Synthetic packs are written to a JUnit `TemporaryFolder`; the vanilla tables and the `test` pack are the committed `app/src/main/assets/guidedata/`; nothing reads the iOS repo.
- Evidence: `./gradlew testDebugUnitTest lintDebug` green; `ContentPackMergeTest` 16/16, `ContentPackBundleTest` 2/2; `python3 tools/sync_ios_content.py --check` → "guidedata check ok: 79 files match MANIFEST.json"; `check_reference_data.py`, `check_item_images.py`, `build_v4_id_map.py --check` ok. The screenshot and performance tasks of the validate command were left to CI (no ui or performance code changed).
