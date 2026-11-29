# ASV-004: Bring the iOS guide data tables into the app with a loader

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Guide data tables (decision A1)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Resources/*.json`, `Packages/GuideData/Resources/Packs/`, `Packages/GuideData/Sources/`, `tools/content/README.md`

## Scope

- `tools/sync_ios_content.py` (stdlib only): copies every `*.json` table and `Packs/` from the iOS repo at a given commit (default `034ccf35`, read via `git -C <ios> show`) into `app/src/main/assets/guidedata/`, writes `app/src/main/assets/guidedata/MANIFEST.json` (`iosCommit`, per-file sha256, `contentVersion`, `gameVersion`). `--check` mode exits non-zero if the assets differ from the manifest. Also add a JVM unit test that recomputes every asset's sha256 against `MANIFEST.json`, so `testDebugUnitTest` (and CI) catches hand edits. Do **not** edit `tools/check_reference_data.py` or `scripts/check_item_images.py` (ASV-005 owns them).
- Kotlin package `com.pickledgames.stardewvalleyguide.guidedata`: envelope model (`contentVersion`, `gameVersion`, `schemaVersion`, `table`, `rows`), a `GuideData` loader that lazily parses tables from assets off the main thread (Moshi, already a dependency — do not edit `app/build.gradle`), and typed row models for the tables S2–S3 need first: Items, Villagers, GiftTastes, Bundles, BundleSlots, Fish, Crops, Museum, Recipes, CraftingRecipes, Festivals, Schedules. Other tables load as untyped maps until their sprint types them.
- Unit tests: every table in the manifest parses; row counts equal the iOS files; every `GiftTastes` row references an existing villager and item id; sha256 check.

## Out of scope

- Wiring any screen to the new data; removing the old `res/raw` JSON (old screens still use it until cut-over); content-pack merging (S6); sprites (ASV-005).

## Acceptance criteria

- [ ] `python3 tools/sync_ios_content.py --check` exits 0; editing one asset byte (tried and reverted) makes it and the sha256 JVM test fail — noted in Close-out.
- [ ] JVM tests parse every table and assert the counts (quote test count line).
- [ ] `app/build.gradle` unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
