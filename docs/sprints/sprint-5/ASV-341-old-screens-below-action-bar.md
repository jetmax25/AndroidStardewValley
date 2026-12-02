# ASV-341: Keep the old screens below the action bar on API 35

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 2.12 (carried from S2/S4; deleted from the backlog by the sprint-5 plan). The row also names the old Friendships tab's sub-tabs (sprint-3 exit demo); this ticket covers them too.
**Parity row:** — (old-screen fix, D11: `master` stays releasable)
**iOS reference (at `034ccf35`):** none (old Android screens).

## Scope

- Since `targetSdkVersion 35` (`6379f4e`) the old screens draw edge to edge under the action bar: the Checklists header (farm name, arrows, section tabs) answers only below the bar; on Edit Farms the first farm row is hidden and cannot be tapped (sprint-2 exit demo); the Friendships tab's Villagers / Gifts / Birthdays sub-tabs sit partly under it (sprint-3 exit demo).
- Fix in the old activity / fragment layer (window insets on the old activity's content, or `fitsSystemWindows` on the old root layouts: pick the smallest change that fixes every old screen at once and record it), e.g. `activities/MainActivity.kt` and its layout, `fragments/EditFarmsFragment.kt`, `fragments/ChecklistsFragment.kt`, `fragments/FriendshipsFragment.kt`. The new Compose shell (`ShellActivity`) is not touched.

## Out of scope

- Any redesign of old screens (D4: replaced in S9, not extended).

## Acceptance criteria

- [ ] Robolectric test at `sdk = 35` with system-bar insets injected (Robolectric's default insets are zero, so without them the test passes on the old code): on Edit Farms the first farm row's top is at or below the action bar's bottom and a click on it opens the edit dialog; the Checklists header's top is below the bar. It fails on the old code (record how). The emulator screenshot is the orchestrator's, at the exit demo (step 9), not this ticket's.
- [ ] Validate command green; no new-shell golden changes.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the old activity / layout files changed; one test. About 150 lines.
