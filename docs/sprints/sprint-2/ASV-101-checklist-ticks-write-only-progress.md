# ASV-101: Stop old-screen checklist ticks from re-saving the farm's name and type

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** — (bug in the old Android screens; iOS never writes the farm row on a tracker tick: `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift`)

**Files:** `app/src/main/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepository.kt`; new test `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryTickTest.kt`

Source: `docs/sprints/BACKLOG.md` item 1.1 (ASV-006 review). Citations are `master` at `33b07fd`.

## The bug

Reproduction by reading the code:

1. The new UI changes a farm's type: `FarmStore.updateContext` writes `farmType` with the rest of the context (`farm/FarmStore.kt:52-60`, `farmType = :farmType` in `database/FarmDao.kt:54-62`).
2. The old screens still hold the `Farm` they loaded at process start (`repositories/FarmRepository.kt:116-117`: the list is cached and never re-read).
3. The player ticks an item in an old checklist: `CommunityCenterFragment.kt:203-212`, `FishingFragment.kt:263-271` and `MuseumFragment.kt:203-212` call `farmRepository.updateSelectedFarm(farm)`.
4. `FarmRepository.updateSelectedFarm` (`FarmRepository.kt:45-53`) calls `farmDao.updateFarm(farm)` at line 48, which is `UPDATE Farm SET name = :name, farmType = :farmType` with the cached values (`FarmDao.kt:49-52`).
5. The farm type the new UI saved is overwritten with the stale cached type. The same happens to a name written by anything other than this repository instance.

**Root cause:** a checklist tick is routed through the same path as a farm edit. A tick changes only checklist progress, which `checklists.stage` / `checklists.persist` already write to `tracker_progress` (`FarmRepository.kt:46, 49`); the farm-row write at line 48 is left over from DB v4, when the checklists lived in the `Farm` row. ASV-006 narrowed that write to name and type (`FarmDao.kt:45-52`) but kept it on the tick path.

## Scope

- `FarmRepository.updateSelectedFarm` no longer calls `farmDao.updateFarm`. It stages and persists the checklists exactly as today and keeps `farms[selectedFarmIndex] = farm`.
- Keep the signature `Single<Int>` (the three fragments and `LegacyChecklistAdapterTest` call it; no caller reads the value). It emits `0` (farm rows written); say so in its KDoc.
- `FarmRepository.updateFarm(farm, position)` (the Edit Farms dialog) still writes name and type: that is the player's own edit.
- Update the class KDoc (`FarmRepository.kt:13-17`): a tick writes only `tracker_progress` / `legacy_unmapped`; only the Edit Farms dialog writes the farm row.

## Out of scope

- The Edit Farms dialog showing a stale type when the new UI changed it (the cache refresh is ASV-104).
- Any change to `FarmDao`, `FarmStore` or `LegacyChecklistAdapter`.
- Changing `updateSelectedFarm` to `Completable` (would touch the three fragments).

## Acceptance criteria

Tests in `repositories/FarmRepositoryTickTest.kt` (Robolectric, in-memory `StardewDatabase`, `FarmStore` with `Dispatchers.Unconfined`, set up like `farm/LegacyChecklistAdapterTest.kt:27-37`; seed the farm with `farmDao.insertFarm` before building the repository, so the tests do not depend on ASV-103). Each fails on `33b07fd` except the one marked as a guard.

- [x] `aTickAfterANewUiFarmTypeEditKeepsTheNewType`: the old repository loads the farm; `FarmStore.updateContext(id, NEW_FARM_DEFAULT.copy(farmType = Forest, year = 3))`; the old screen adds `"Pufferfish"` to the cached farm's `fishes` and calls `updateSelectedFarm(...).blockingGet()`. `store.farms().first()` shows `farmType = Forest`, `year = 3`, and `store.completedIds` contains the fish's key. (Before the fix: `Standard`.)
- [x] `aTickKeepsANameWrittenElsewhere`: after load, `farmDao.updateNameAndType(id, "Elsewhere", "Standard")`; a tick through `updateSelectedFarm` leaves the stored name `"Elsewhere"`. (Before the fix: `"Unnamed"`.)
- [x] `anEditFarmsRenameStillWritesNameAndType`: `updateFarm(farm.copy(name = "Renamed", farmType = Beach), 0)` stores `"Renamed"` / `Beach` (guards the intended write path; passes before and after).
- [x] Existing `LegacyChecklistAdapterTest` (4) and `FarmStoreTest` (6) pass unchanged.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Remove the write rather than re-read the row before writing. | A tick never changes name or type; re-reading would still race a concurrent `FarmStore.updateContext`. |
| Keep `Single<Int>` and emit 0. | Keeps the ticket to one main file; no caller uses the value. |
| Test farm seeded with `farmDao.insertFarm` in a field initialiser; each test builds its own repository. | Matches the ticket's set-up note; the repository's first-launch farm (ASV-103) never runs. |
| Ticket file copied into `docs/sprints/sprint-2/` on this branch. | The sprint-2 folder does not exist on `master` yet; the dispatch asked for the copy. |

## Close-out

**Tests added:** `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryTickTest.kt` (3).

**Before the fix** (test file only, `FarmRepository.kt` as on `33b07fd`):
`./gradlew testDebugUnitTest --tests '*FarmRepositoryTickTest'`

```
FarmRepositoryTickTest > aTickAfterANewUiFarmTypeEditKeepsTheNewType FAILED
    java.lang.AssertionError: expected:<Forest> but was:<Standard>
FarmRepositoryTickTest > aTickKeepsANameWrittenElsewhere FAILED
    org.junit.ComparisonFailure: expected:<[Elsewhere]> but was:<[Unnamed]>
3 tests completed, 2 failed
```

`anEditFarmsRenameStillWritesNameAndType` (the guard) passed before the fix, as intended.

**After the fix**, full validate command (`.claude/sprint-config.json`):

```
BUILD SUCCESSFUL in 1m 12s
Reference data ok. 830 image names checked, 0 use the placeholder.
placeholders 0
missing 0
guidedata check ok: 79 files match MANIFEST.json
v4 id map and seed databases up to date
```

JUnit XML: `FarmRepositoryTickTest` tests=3 failures=0; `LegacyChecklistAdapterTest` tests=4 failures=0; `FarmStoreTest` tests=6 failures=0. No screenshots (logic layer). Nothing left.
