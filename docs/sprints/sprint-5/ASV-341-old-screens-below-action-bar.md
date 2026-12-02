# ASV-341: Keep the old screens below the action bar on API 35

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 2.12 (carried from S2/S4; deleted from the backlog by the sprint-5 plan). The row also names the old Friendships tab's sub-tabs (sprint-3 exit demo); this ticket covers them too.
**Parity row:** — (old-screen fix, D11: `master` stays releasable)
**iOS reference (at `034ccf35`):** none (old Android screens).

## Scope

- Since `targetSdkVersion 35` (`6379f4e`) the old screens draw edge to edge under the action bar: the Checklists header (farm name, arrows, section tabs) answers only below the bar; on Edit Farms the first farm row is hidden and cannot be tapped (sprint-2 exit demo); the Friendships tab's Villagers / Gifts / Birthdays sub-tabs sit partly under it (sprint-3 exit demo).
- Fix in the old activity / fragment layer (window insets on the old activity's content, or `fitsSystemWindows` on the old root layouts: pick the smallest change that fixes every old screen at once and record it), e.g. `activities/MainActivity.kt` and its layout, `fragments/EditFarmsFragment.kt`, `fragments/ChecklistsFragment.kt`, `fragments/FriendshipsFragment.kt`. The new Compose shell (`ShellActivity`) is not touched.

## Out of scope

- Any redesign of old screens (D4: replaced in S9, not extended).

## Acceptance criteria

- [x] Robolectric test at `sdk = 35` with system-bar insets injected (Robolectric's default insets are zero, so without them the test passes on the old code): on Edit Farms the first farm row's top is at or below the action bar's bottom and a click on it opens the edit dialog; the Checklists header's top is below the bar. It fails on the old code (record how). The emulator screenshot is the orchestrator's, at the exit demo (step 9), not this ticket's.
- [x] Validate command green; no new-shell golden changes.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fix: `android:fitsSystemWindows="true"` on the root of `activity_main.xml`, nothing else. | Smallest change that fixes every old screen at once: every old fragment (Friendships, Checklists, Edit Farms, pushed pages) lives in that root's `container`. On API 35 AppCompat 1.8's `ActionBarOverlayLayout` pads its own bar below the status bar and hands the content insets of status bar + bar height (measured: 240 px top, 144 px bottom in the test), but the content does not apply them; the root now does. Below API 35 the window consumes the insets, so nothing moves there. |
| Not `android:windowOptOutEdgeToEdgeEnforcement` in a `values-v35` theme. | It is deprecated and ignored once `targetSdkVersion` reaches 36, so the bug would come back with the next target bump. |
| The root's bottom padding also lifts the bottom navigation and banner above the system navigation bar. | Same insets, same cause (edge to edge); it is the pre-35 layout, not a redesign (D4). |
| The test injects insets through an `OnApplyWindowInsetsListener` on the decor that swaps in a 72 px status bar / 144 px navigation bar on each dispatch. | Robolectric re-dispatches its own zero insets on every layout pass, so a one-time `dispatchApplyWindowInsets` was overwritten (the bar measured 168 px, not 240). |
| Added a third case for the Friendships sub-tabs. | The ticket covers them (backlog 2.12 row); one assertion. |

## Close-out

- Files: `app/src/main/res/layout/activity_main.xml` (one attribute and a comment), `app/src/test/java/com/pickledgames/stardewvalleyguide/activities/OldScreensBelowActionBarTest.kt` (new, 3 tests).
- Test: the real `MainActivity` (real `StardewApp` graph, ads start stubbed) at `sdk = 35`, `w411dp-h891dp-xxhdpi`, with system-bar insets injected. Checks the Friendships sub-tabs and the Checklists section tabs start at or below the action bar bottom; on Edit Farms the first farm row starts at or below it and a touch at the row centre, dispatched through the window, opens `EditFarmDialogFragment`.
- Fails on the old code (fix removed, all three fail): "Checklists section tabs top 0 must be at or below the action bar bottom 240", "Friendships … tabs top 0 …", "first farm row top 0 …". With the position check skipped, the tap check also fails on the old code ("a tap on the first farm row opens the Edit Farm dialog"): the action bar container takes the touch.
- Validate: green (`BUILD SUCCESSFUL`, the four Python checks ok) after one re-run: the first run failed only `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen`, a PROCESS known flake. No golden changed (the new-shell goldens do not use `activity_main.xml`).
