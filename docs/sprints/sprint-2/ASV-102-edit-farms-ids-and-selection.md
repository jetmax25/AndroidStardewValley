# ASV-102: Keep the right farm id when adding, editing and deleting farms on the Edit Farms screen

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** — (bug in the old Android Edit Farms screen; no iOS counterpart)

**Files:** `app/src/main/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepository.kt`, `app/src/main/java/com/pickledgames/stardewvalleyguide/fragments/EditFarmsFragment.kt`; new test `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryEditFarmsTest.kt`

Source: `docs/sprints/BACKLOG.md` items 1.2 and 1.3. Grouped because both live in `FarmRepository.deleteFarm` / `updateFarm`, the two calls the Edit Farms screen makes by list position. Citations are `master` at `33b07fd`.

## Bug 1.2: deleting a farm saves the deleted farm's id as the selected farm

1. `FarmRepository.deleteFarm` (`repositories/FarmRepository.kt:90-102`), when the deleted farm is the selected one, sets `selectedFarmId = farms[0].id` (line 97) but writes `putLong(SELECTED_FARM_ID, farm.id)` (line 98): the **deleted** farm's id.
2. It also tests `selectedFarmId == farm.id` (line 95), but `selectedFarmId` is only read at construction (line 27); `toggleSelectedFarm` writes the preference (line 40) and never the field. So after the player switches farms, the field names an old choice.
3. When a farm *before* the selected one is deleted, `selectedFarmIndex` is not decremented, so the old screens now point at the next farm down the list; ticks go to the wrong farm.
4. No `selectedFarmSubject` emission, so open checklist screens keep showing the deleted farm.

Effect: `SELECTED_FARM_ID` names a farm that no longer exists. Both UIs fall back to the first farm (`FarmRepository.kt:132-140` keeps index 0; `FarmStore.currentFarm`, `farm/FarmStore.kt:47-49`, uses `firstOrNull()`), so the visible damage is the wrong-farm index (point 3) and the stale choice (point 2), not a crash.

**Root cause:** line 98 writes the wrong variable; the selection is tracked in two fields (`selectedFarmIndex`, `selectedFarmId`) that drift apart; the index is not adjusted for removals above it.

## Bug 1.3: a farm added on Edit Farms is listed with id 0

1. **Add** (`fragments/EditFarmsFragment.kt:46-55`) builds `Farm("Unnamed", Standard)` (id defaults to 0, `models/Farm.kt:31`), calls `farmRepository.addFarm(farm)`, and on success lists `farm` (line 52), not the returned farm. `addFarm` returns the farm with its Room id (`FarmRepository.kt:104-114`, line 107).
2. The player taps the new row: `EditFarmDialogFragment.kt:48` copies `farm.id` (0) into the edited farm; `EditFarmsFragment.updateFarm` (line 126) calls `FarmRepository.updateFarm(farm, position)`.
3. `FarmRepository.updateFarm` (`FarmRepository.kt:80-88`): the rename is `UPDATE … WHERE id = 0` (`FarmDao.kt:52`), which matches no row; line 85 replaces the cached farm with the id-0 copy; `checklists.stage` / `persist(0)` (lines 81, 84) start tracking farm 0.
4. Old screens now get the id-0 farm from `getSelectedFarm` (`FarmRepository.kt:55-74`); every tick is persisted under `farmId = 0` (`LegacyChecklistAdapter.persist`, `farm/LegacyChecklistAdapter.kt:110-130`; an untracked farm's base is empty, line 113, so every checked id is written).
5. On restart the real farm (its Room id) is still "Unnamed" with no progress; the rows under farm 0 belong to no farm. Deleting the id-0 row (`FarmRepository.deleteFarm` → `FarmDao.deleteFarm`, `FarmDao.kt:30-34`) deletes nothing, so the farm returns after restart.

**Root cause:** `EditFarmsFragment.kt:52` lists the unsaved argument instead of the saved result; `FarmRepository.updateFarm` / `deleteFarm` trust the caller's id even though the repository's own cached list (which `addFarm` filled with the real id) is authoritative for the same position.

## Scope

- `EditFarmsFragment.kt:52-54`: list the farm `addFarm` returns (`it`), and log its name.
- `FarmRepository`:
  - One source of truth for the selection: `toggleSelectedFarm`, `addFarm`, `deleteFarm` and the first load keep `selectedFarmIndex` and `selectedFarmId` in step, and every change of selection writes `SELECTED_FARM_ID` with the selected farm's id.
  - `deleteFarm(farm, position)`: if the deleted farm is the selected one, select the first remaining farm, write its id and emit it on `selectedFarmSubject`; if it sat above the selection, decrement `selectedFarmIndex` so the same farm stays selected.
  - `updateFarm(farm, position)` and `deleteFarm(farm, position)`: a farm with id `0` (never a saved farm; Room ids start at 1) is resolved to the cached farm at `position` before anything is written, staged, cached or deleted. A non-zero id is used as given.
- KDoc on both methods for the id rule.

## Out of scope

- The "Unnamed twice" first load (ASV-103) and live refresh (ASV-104).
- Deleting the orphaned rows under farm 0 that existing installs may already hold (none can exist on a released build: the bug arrived with ASV-006's `tracker_progress`, not yet released).
- Any change to `EditFarmDialogFragment`, `FarmsAdapter` or the old layout.

## Acceptance criteria

Tests in `repositories/FarmRepositoryEditFarmsTest.kt` (Robolectric, in-memory `StardewDatabase`, set up like `farm/LegacyChecklistAdapterTest.kt:27-37`; "restart" = a new `FarmRepository` and `LegacyChecklistAdapter` on the same database and preferences). Seed farms with `farmDao.insertFarm` and clear the preferences before building the repository, so the tests do not depend on ASV-103's first-load fix. Each fails on `33b07fd`.

- [x] `deletingTheSelectedFarmSelectsTheFirstRemainingOne`: farms A, B, C; `toggleSelectedFarm(RIGHT)` selects B; `deleteFarm(B, 1)`. `SELECTED_FARM_ID` = A's id, `getSelectedFarm()` = A, `FarmStore.currentFarm().first()?.id` = A's id, and `getSelectedFarmChanges()` emitted A.
- [x] `deletingAFarmAboveTheSelectionKeepsTheSelection`: farms A, B, C, D; toggle RIGHT twice (C); `deleteFarm(A, 0)`. `getSelectedFarm()` = C and `SELECTED_FARM_ID` = C's id.
- [x] `aStaleRestoredChoiceIsNotUsedAfterTheSelectionMoved`: preference = A's id, restart; toggle RIGHT twice (C); `deleteFarm(A, 0)`. `getSelectedFarm()` = C and `SELECTED_FARM_ID` = C's id.
- [x] `anEditOfAFarmListedWithIdZeroIsSavedOnTheRealFarm`: `addFarm(Farm("Unnamed", Standard))` (position 1); `updateFarm(Farm("Renamed", Forest, fishes = mutableSetOf("Pufferfish")), 1)` (id 0, as the dialog builds it); then the old screen ticks `"Anchovy"` on `getSelectedFarm()` and calls `updateSelectedFarm`. After restart, farm 1 is `"Renamed"` / `Forest` with fishes `{Pufferfish, Anchovy}`; `trackerDao.allRows(0)` and `trackerDao.legacyRows(0)` are empty.
- [x] `deletingAFarmListedWithIdZeroDeletesTheRealFarm`: `addFarm(...)` (position 1); `deleteFarm(Farm("Unnamed", Standard), 1)`. After restart, one farm is listed.
- [x] Existing `LegacyChecklistAdapterTest` (4) and `FarmStoreTest` (6) pass unchanged.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The `EditFarmsFragment.kt:52` fix has no fragment test; the repository's id-0 rule is the tested fix, and the fragment line is checked by the reviewer. | Launching the fragment needs `MainActivity`, Dagger and the ads stack (`InnerBaseFragment` casts the activity); a fragment harness is out of proportion to a one-word change. The repository rule also protects any other caller that passes an unsaved copy. |
| Id 0 resolves by position; a non-zero id is trusted. | After this ticket the fragment's list and the repository's list add and remove at the same positions; position is used only when the caller's id cannot be a saved farm. |
| Selecting the first remaining farm after deleting the selected one. | Matches the current fallback in both UIs (`FarmRepository.kt:132-140`, `FarmStore.kt:47-49`). |
| No Robolectric fragment test added (implementer re-checked). | `EditFarmsFragment` extends `InnerBaseFragment`, whose `setup` path casts the activity to `MainActivity` and needs Dagger injection; still out of proportion for a one-word change. |
| `addFarm` now writes `SELECTED_FARM_ID` (it already moved the old screens' selection to the new farm). | Scope: "every change of selection writes `SELECTED_FARM_ID`". Effect: a farm added on Edit Farms becomes the current farm on the new UI too, matching the old screens. |
| First load with a restored id that names no farm sets `selectedFarmId` to the farm at the index (the first), without writing the preference. | Keeps the two fields in step; loading is not a change of selection, and both UIs already fall back to the first farm. |
| "Deleted farm is the selected one" is decided by id only (the old "or the index equals the position" test is dropped). | With the fields in step the two tests agree; the id test cannot misfire on a position the caller got wrong. |

## Close-out

Branch `parity/ASV-102-edit-farms-ids` from `origin/master` at `72ff71f` (includes ASV-101).

**Changes**
- `FarmRepository.kt`: private `select(farm, index)` sets `selectedFarmIndex`, `selectedFarmId` and writes `SELECTED_FARM_ID`; used by `toggleSelectedFarm`, `addFarm` and `deleteFarm`. First load sets `selectedFarmId` from the resolved index. `deleteFarm` selects and emits the first remaining farm when the selected one is deleted, else decrements the index for a removal above it. Private `resolve(farm, position)`: id 0 resolves to the cached farm at `position` in `updateFarm` and `deleteFarm`, before staging, writing, caching or deleting. KDoc on both methods.
- `EditFarmsFragment.kt:52-54`: lists and logs the farm `addFarm` returns (`it`).

**Tests added** `repositories/FarmRepositoryEditFarmsTest.kt` (5).

Fail before the fix (test file alone on `72ff71f`; `./gradlew testDebugUnitTest --tests '*FarmRepositoryEditFarmsTest'` → `5 tests completed, 5 failed`):

| Test | Failure on `72ff71f` |
|---|---|
| deletingTheSelectedFarmSelectsTheFirstRemainingOne | `expected:<1> but was:<2>` (`SELECTED_FARM_ID` = deleted B) |
| deletingAFarmAboveTheSelectionKeepsTheSelection | `expected:<3> but was:<4>` (selection slid to D) |
| aStaleRestoredChoiceIsNotUsedAfterTheSelectionMoved | `expected:<3> but was:<2>` (stale A matched, reset to index 0) |
| anEditOfAFarmListedWithIdZeroIsSavedOnTheRealFarm | `expected:<[Re]named> but was:<[Un]named>` |
| deletingAFarmListedWithIdZeroDeletesTheRealFarm | `expected:<1> but was:<2>` |

After the fix: `FarmRepositoryEditFarmsTest` 5/0 failures, `FarmRepositoryTickTest` 3/0, `LegacyChecklistAdapterTest` 4/0, `FarmStoreTest` 6/0 (unchanged files).

**Validate command** (`.claude/sprint-config.json`), exit 0:
```
BUILD SUCCESSFUL in 55s
63 actionable tasks: 28 executed, 35 up-to-date
Reference data ok. 830 image names checked, 0 use the placeholder.
checked 1466 image references
guidedata check ok: 79 files match MANIFEST.json
v4 id map and seed databases up to date
```

**Left:** the `EditFarmsFragment` line has no automated test (see Decisions); the reviewer checks it by reading the diff. Screenshots: none (layer `logic`).
