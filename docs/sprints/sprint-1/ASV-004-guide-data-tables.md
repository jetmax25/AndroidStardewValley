# ASV-004: Bring the iOS guide data tables into the app with a loader

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Guide data tables (decision A1)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Resources/*.json`, `Packages/GuideData/Resources/Packs/`, `Packages/GuideData/Sources/`, `tools/content/README.md`

## Scope

- `tools/sync_ios_content.py` (stdlib only): copies every `*.json` table and `Packs/` from the iOS repo at a given commit (default `034ccf35`, read via `git -C <ios> show`) into `app/src/main/assets/guidedata/`, writes `app/src/main/assets/guidedata/MANIFEST.json` (`iosCommit`, per-file sha256, `contentVersion`, `gameVersion`). `--check` mode exits non-zero if the assets differ from the manifest. Also add a JVM unit test that recomputes every asset's sha256 against `MANIFEST.json`, so `testDebugUnitTest` (and CI) catches hand edits. Do **not** edit `tools/check_reference_data.py` or `scripts/check_item_images.py` (ASV-005 owns them).
- Kotlin package `com.pickledgames.stardewvalleyguide.guidedata`: envelope model (`contentVersion`, `gameVersion`, `schemaVersion`, `table`, `rows`), a `GuideData` loader that lazily parses tables from assets off the main thread (Moshi, already a dependency — do not edit `app/build.gradle`), and typed row models for the tables S2–S3 need first: Items, Villagers, GiftTastes, Bundles, BundleSlots, Fish, Crops, Museum, Recipes, CraftingRecipes, Festivals, Schedules. Other tables load as untyped maps until their sprint types them.
- Unit tests: every table in the manifest parses; row counts equal the iOS files; every `GiftTastes` row references an existing villager and item id; sha256 check.

## Out of scope

- Wiring any screen to the new data; removing the old `res/raw` JSON (old screens still use it until cut-over); content-pack merging (S6); sprites (ASV-005).

## Acceptance criteria

- [x] `python3 tools/sync_ios_content.py --check` exits 0; editing one asset byte (tried and reverted) makes it and the sha256 JVM test fail — noted in Close-out.
- [x] JVM tests parse every table and assert the counts (quote test count line).
- [x] `app/build.gradle` unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Expected row counts live in `app/src/test/resources/guidedata/row_counts.json`, written by the sync script from the iOS files and re-checked by `--check`. | Tests must not read the iOS repo; the counts come from the iOS files at sync time, so a test asserting them is an iOS-count check. |
| `MANIFEST.json` `files` covers the 75 top-level tables + 4 `Packs/test/` files (79); `Localizable.xcstrings` is not copied. | Ticket says `*.json` tables and `Packs/`; strings are S9 (D9). |
| `contentVersion` / `gameVersion` in the manifest are the single values all top-level envelopes share (8, `1.6.15`); the sync fails if tables disagree. | One version per sync is what the manifest can state truthfully. |
| Loader is `suspend` on `Dispatchers.IO` (kotlinx-coroutines, reached transitively through `work-runtime-ktx`/Room), cached once per table. | Off-main-thread without editing `app/build.gradle`; RxJava would tie new Compose code to the old stack. Declaring coroutines explicitly is a follow-up for the build.gradle owner. |
| Reads go through a `GuideDataSource` (assets in the app, files in JVM tests). | JVM tests run without Robolectric; assets are not on the unit-test classpath. |
| Typed rows keep enum-like strings (season, taste, kind) as `String`; a field is nullable exactly when the iOS Swift decoder (`PipelineRows.swift`) or generator allows null or absence, whatever the pinned rows hold. | Mirrors the iOS decoders; closed enums belong to the sprint that renders them. |
| Default `--ios` path resolves `StardewValleyGuide` beside the main checkout via `git --git-common-dir`. | Works from git worktrees as well as the main checkout. |

## Close-out

- Sync: `python3 tools/sync_ios_content.py` → `synced 79 files from iOS 034ccf35 (content v8, game 1.6.15)`; `--check` → `guidedata check ok: 79 files match MANIFEST.json` (exit 0).
- Tamper test (tried and reverted): one byte added to `Pets.json` → `--check` printed `Pets.json: sha256 differs from MANIFEST.json` and exited 1; `GuideDataManifestTest` → `3 tests completed, 1 failed`. After restoring the file, `--check` exited 0.
- JVM tests: `GuideDataLoaderTest tests="5" failures="0"`, `GuideDataManifestTest tests="3" failures="0"`. Every manifest file parses (75 tables + 3 pack envelopes as untyped tables with row counts equal to the iOS files, pack `manifest.json` as JSON); the 12 typed tables parse with iOS counts (Items 1054, Villagers 34, GiftTastes 16048, …); all 16048 GiftTastes rows reference existing villager and item ids.
- `git diff origin/master -- app/build.gradle` is empty.
- Validate command: `BUILD SUCCESSFUL`, `Reference data ok. 830 image names checked, 0 use the placeholder.`, `checked 1466 image references / placeholders 0 / missing 0`.
- Debug APK carries 80 `assets/guidedata/` entries (~4.8 MB of JSON).

**Review round 1 fixes**
- `BundleSlotRow.standardBundleId`, `FestivalBringItem.categoryRule` and `FestivalBringItem.note` are now `String?`, matching the iOS generator and Swift decoders. `GuideDataContractTest` decodes a row with each of them null.
- `CropRow.regrowthDays` has a KDoc: `0` (or null) means the crop does not regrow.
- The loader parses straight from the stream (Okio `source().buffer()`), not from a `String`.
- Runtime envelope guard, as on iOS: a file whose `table` is not its name, or whose `schemaVersion` is not 1, is refused with an `IllegalStateException`. Both cases are covered in `GuideDataContractTest`.
- `--check` and `manifestListsExactlyTheAssetFiles` skip dotfiles. With an empty `.DS_Store` planted in `guidedata/` (removed afterwards), `--check` exited 0 and all tests passed.
- Validate: `BUILD SUCCESSFUL`; `GuideDataContractTest tests="4" failures="0"`, `GuideDataLoaderTest tests="5" failures="0"`, `GuideDataManifestTest tests="3" failures="0"`; `Reference data ok. 830 image names checked, 0 use the placeholder.`; `checked 1466 image references / placeholders 0 / missing 0`.

**Review round 2 fixes**
- KDocs corrected and added:
  - `TimeRange` is whole in-game hours on the 6–26 scale (used by fish and item sources).
  - `ScheduleEntry.time` is the 600…2600 `HHMM` game clock.
  - `FestivalRow.startTime` / `endTime` are 24-hour `"HH:MM"`.
  - `StatRow`: an inedible item is `0`/`0`; `null` means the value is not modelled. iOS keeps a quality's stats only when all three values are present.
- The sync's `ios_files()` also skips dotfiles. The docstring no longer claims CI runs `--check`.
- The contract-test fixture uses 24-hour `"HH:MM"` festival times.
- New test: a failed parse is not cached (a source that throws once, then a retry, then a cached third call), and parsing runs on the injected IO dispatcher (a named single thread).
- Validate: `BUILD SUCCESSFUL`; `GuideDataContractTest tests="5" failures="0"`, `GuideDataLoaderTest tests="5" failures="0"`, `GuideDataManifestTest tests="3" failures="0"`; `Reference data ok. 830 image names checked, 0 use the placeholder.`; `checked 1466 image references / placeholders 0 / missing 0`.
