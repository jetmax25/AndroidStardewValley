# ASV-635: The item page reads and writes the viewed player's "Caught" and "Cooked", and Back cannot cancel its write

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#396) | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info; Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `AppShellCoordinator.swift:2485-2520` (`itemStatus`); `SDFarmProgressService.swift:45-75` (`toggleFish` writes the viewed farmhand's row), `:104-113` (`toggleDish`, the same); `SDTrackerProgressService.swift:174-193` (`farmhandID()`; DECISIONS A20)

`…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`, `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## The fault (new shell only)

The item page read and wrote the host's rows whoever was viewed: `currentFarmStatus` passed `ProgressScope.HOST`, and `ItemStatus.toggle` wrote the key that read had built. With farmhand Sam viewed, a fish showed the host's box and a tap flipped the host's row. The write also ran in a plain `viewModelScope.launch`, so leaving the page could cancel it.

## Scope

- "Your status" reads the viewed player (`ChecklistPlayer.viewedOn`) and re-reads on a switch. "Donated" and the bundle rows are shared, so `FarmStore` keeps them on the host's row.
- A tap writes the player viewed when the write runs (`ChecklistPlayer.forWrite`, A20). `ItemStatusKey` no longer carries a player.
- The view model's toggle runs through `launchEdit` (A13) and keeps the re-read after it.

## Out of scope

- The old release screens, `HeartEventProgress` defaults.

**Files:** edited `…/itemdetail/{ItemStatus,ItemDetailViewModel}.kt`, `…/ui/itemdetail/ItemDetailScreen.kt`, `test/…/itemdetail/{ItemStatusTest,ItemDetailViewModelTest}.kt`, `test/…/ui/itemdetail/ItemDetailScreenshotTest.kt`; new `test/…/ui/itemdetail/ItemDetailCoopTest.kt`. About 450 lines.

## Acceptance criteria

- [x] With Sam viewed the page shows Sam's caught and cooked state, and a switch of player refreshes the open page's rows (`ItemDetailCoopTest`).
- [x] A tap changes Sam's row and leaves the host's alone, for caught and cooked (`ItemDetailCoopTest`).
- [x] A tap writes the player viewed when it runs, not the one the row was read for (`ItemStatusTest.aToggleWritesThePlayerViewedWhenItRuns_notTheOneTheRowWasReadFor`).
- [x] "Donated" and bundle rows still write the shared row (`ItemDetailCoopTest`).
- [x] Leaving the page during a held write still writes (`ItemDetailCoopTest.leavingThePageDuringAHeldWrite_stillWritesSamsRow`).
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51425482245 passed on `d5374a9e`; not run locally.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `ItemStatusKey.playerId` is removed, and `ItemStatus` takes the `ChecklistPlayer` and resolves the writer itself. `entries` has no default player. | A player held on the key or defaulted is the fault this ticket fixes (A20; ASV-633 removes the same kind of default). |
| Test edits outside the new cases are mechanical: the key loses its player, `ItemStatus` and the view model gain a player argument, and `ItemStatusTest`'s two farmhand cases now view the farmhand before the tap. | The signatures changed. |
| `test/…/goals/GoalDataTest.kt` (outside the Files line): passes `ChecklistPlayer.HOST` and `ProgressScope.HOST`. | ASV-611 (#393) merged first and calls the two signatures this ticket changes; the test is single-player. |

## Close-out

No other production caller of `ItemStatus` or `currentFarmStatus` exists; every route to the item page mounts `ItemDetailScreen`, which now passes the shell's co-op service.

Each new test was seen to fail, then the code was restored:

| Broken code | Tests that failed |
|---|---|
| Old `app/src/main` (from `origin/master`; the held-write case built with the old constructor) | 7 of 8 `ItemDetailCoopTest` cases: all but the "Donated" one, which already wrote the shared row |
| `viewModelScope.launch` in place of `launchEdit` | `leavingThePageDuringAHeldWrite_stillWritesSamsRow` |
| Toggle writes the player last read | `aToggleWritesThePlayerViewedWhenItRuns_notTheOneTheRowWasReadFor` |
| Museum and Community Center made per-player | `aDonatedTapWithSamViewed_…`, `withSamViewed_theBundleRowStaysShared_…` |

Command results:

| Command | Result |
|---|---|
| `testDebugUnitTest` (`*ItemDetail*`, `*ItemStatusTest`, `*ShowOnMap*`, `*VillagerArtTest`, `*SprintSixRoutesTest`) with `assembleDebug lintDebug`, before `d5374a9e` | `BUILD SUCCESSFUL in 12m 21s` |
| `check_reference_data.py` | `Reference data ok. 830 image names checked, 38 use the placeholder` |
| `check_item_images.py` | `missing 0` |
| `sync_ios_content.py --check` | `guidedata check ok: 79 files match MANIFEST.json` |
| `build_v4_id_map.py --check` | `v4 id map and seed databases up to date` |
| CI run 51425482245 on `d5374a9e` | `build pass 23m44s` |
| `testDebugUnitTest` (`GoalDataTest`, `ItemDetailCoopTest`) after merging `origin/master` | `BUILD SUCCESSFUL in 8m 32s` |
