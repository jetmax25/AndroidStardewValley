# ASV-332: Keep a list's scroll position on Back when its rows arrive after the screen

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-331 (`StardewTrackerList.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.9 (deleted from the backlog by the sprint-5 plan); and 10.1.3 (the same defect on the villager lists; this fix covers them, shared components), both deleted from the backlog by the sprint-5 plan.
**Parity row:** — (shared list components; every Checklists and Villagers list)
**iOS reference (at `034ccf35`):** UIKit/SwiftUI lists keep their offset across a push and pop (no reload on Back).

## Scope

- `ui/design/StardewList.kt` (`StardewListScreen`) and `ui/design/StardewTrackerList.kt`: the list's `LazyListState` is `rememberSaveable`; while the restored first-visible index is beyond the rows on screen (rows not loaded yet), hold the restore and apply it once the rows arrive (one shot per restore), so Back from a page lands where the player was (#113 rounds 1 and 2, note 3). No screen file changes, unless a screen builds its own `LazyListState`: then it passes the shared one.

## Out of scope

- Lists that already keep their place.

## Acceptance criteria

- [x] `ListScrollRestoreTest`: a `StardewTrackerList` whose rows arrive 1 frame after composition, scrolled to row 40, pushed over and popped back, shows row 40 at the top; it fails on the old code.
- [x] Shell cases: Fishing scrolled to Lingcod, open the fish page, Back → Lingcod still visible; same for Crafting, Quests, the Villagers grid and Gifts (`waitUntil` on the row, never on the database).
- [x] Every existing golden unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The fix lives in `StardewListScreen` alone (`StardewListScrollState`, internal, in `StardewList.kt`); `StardewTrackerList.kt` is unchanged. | `StardewTrackerList` draws through `StardewListScreen`, so one state covers every tracker, plain list and tile-grid list (Villagers, Gifts). No screen builds its own `LazyListState` for these lists, so no screen file changes. |
| The held position is settled once, when the rows first arrive: the item count first grows past the first measure's (the placeholder: header, plank). It is applied if the list has an item at its index; else the list **clamps to its last item** (not dropped). Either way the hold ends then, so a later growth (a pill tap, "Show completed") never jumps (#203 review, finding 1). | iOS keeps a table's offset clamped to its content, so a shorter list shows its end, the nearest place to where the player was. `shorterOnBack_thenGrowing_staysPut` fails on `2960ed5` (jumped to row 40). |
| While held, a save writes the held position, not the clamped one; a player's scroll before the rows arrive drops the hold. | A second push made after the placeholder measured still comes back to the place (`pushedAgainBeforeTheRowsArrive_stillComesBackToRow40` fails with the held branch removed, #203 finding 2); a scroll is the player's newer intent (`aScrollBeforeTheRowsArrive_dropsTheRestore` fails with the scroll check removed). |
| Left as is: a list whose first measure already holds its rows but is shorter than the saved index stays held until its first growth, which then lands at the saved index. | `StardewListScreen` cannot tell a loaded short list from a placeholder by its item count; this needs a list both shortened while its page was open and synchronous on Back. Recorded as a follow-up in the PR. |
| Shell cases pick a row about 30 items down (15 for Quests, 25 items long; grid row 8 for Villagers) by what is on screen, not a fixed name; Fishing uses Lingcod on a winter farm (the season pill hides it in spring). | Names far down depend on sort and data; a fixed index keeps the case meaningful (each asserts the list's first row is off screen before and after Back). |
| Quests and Crafting already kept their place (their rows are ready on the first frame); their cases pass on the old code and stay as regression guards. Fishing, Villagers and Gifts fail on the old code. | Measured by running the shell cases against `origin/master`'s `StardewList.kt`. |

## Close-out

Files: `app/src/main/java/…/ui/design/StardewList.kt` (`StardewListScrollState`: a saved `LazyListState` plus the restored position, held until the rows first arrive, then applied once or clamped to the last item); tests `app/src/test/java/…/ui/design/ListScrollRestoreTest.kt` (5 cases: rows one frame late; a second push after the rows-less list measured; a player's scroll before the rows arrive; shorter on Back then growing; a new list) and `app/src/test/java/…/ui/shell/ShellScrollRestoreTest.kt` (Fishing/Lingcod, Crafting, Quests, Villagers grid, Gifts). `StardewTrackerList.kt` unchanged (see Decisions).

Proofs (each run against a mutated `StardewList.kt`, the fix restored after):
- `origin/master`'s file: `scrolledToRow40…` and `pushedAgain…` and the Fishing, Villagers and Gifts shell cases fail (`ComposeTimeoutException`).
- `2960ed5`'s file (round 1): `shorterOnBack_thenGrowing_staysPut` fails (`no jump to row 40 expected:<false> but was:<true>`).
- Saver's held branch removed: `pushedAgainBeforeTheRowsArrive_stillComesBackToRow40` fails.
- Scroll check removed: `aScrollBeforeTheRowsArrive_dropsTheRestore` fails.
With the fix all 10 cases pass. No golden changed.
