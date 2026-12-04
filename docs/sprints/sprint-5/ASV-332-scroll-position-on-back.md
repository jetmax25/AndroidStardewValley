# ASV-332: Keep a list's scroll position on Back when its rows arrive after the screen

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-331 (`StardewTrackerList.kt`) |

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
| The held position is settled once, when the rows first arrive. A first measure with anything past the header (`totalItemsCount > 1`) has its rows: the `LazyListState` restored or clamped itself there, and the hold ends. Only a header-only first measure waits, for the first growth, then applies the position or **clamps to the last item** (not dropped). Either way a later growth (a pill tap, "Show completed") never jumps (#203 review, rounds 1 and 2). | Every app list that loads after the screen draws its header alone while it loads (Fishing, Cooking, Museum, Shopping, Bundle, Villagers, Gifts, Friendship, Heart Events); every other caller (the 11 trackers behind `isLoaded`, Crafting, Monsters, Kill Goals, Schedule, Compare Weapons) has its rows on its first frame. iOS keeps a table's offset clamped to its content. `shorterOnBack_thenGrowing_staysPut` (30 rows, clamp pinned) fails on `2960ed5` and with the clamp removed; `rowsOnTheFirstFrame_shorterOnBack_thenGrowing_staysPut` fails on `2960ed5` and `aacad63` (jumped to row 40). |
| While held, a save writes the held position, not the clamped one; a player's scroll before the rows arrive drops the hold. | A second push made after the placeholder measured still comes back to the place (`pushedAgainBeforeTheRowsArrive_stillComesBackToRow40` fails with the held branch removed, #203 finding 2); a scroll is the player's newer intent (`aScrollBeforeTheRowsArrive_dropsTheRestore` fails with the scroll check removed). |
| A list must draw its rows in one step (noted in the KDoc). A future list that drew more than its header while loading, or its rows in two steps, would lose the restore (as on `origin/master`): those two rule breaks lose the place, they never make it jump. A loaded list never draws its header alone: with no rows it draws its empty-state row (ASV-440). | No current caller does either (#203 round-2 review read each loader); losing the place is the old behaviour, a jump is not. |
| Shell cases pick a row about 30 items down (15 for Quests, 25 items long; grid row 8 for Villagers) by what is on screen, not a fixed name; Fishing uses Lingcod on a winter farm (the season pill hides it in spring). | Names far down depend on sort and data; a fixed index keeps the case meaningful (each asserts the list's first row is off screen before and after Back). |
| Quests and Crafting already kept their place (their rows are ready on the first frame); their cases pass on the old code and stay as regression guards. Fishing, Villagers and Gifts fail on the old code. | Measured by running the shell cases against `origin/master`'s `StardewList.kt`. |

## Close-out

Files: `app/src/main/java/…/ui/design/StardewList.kt` (`StardewListScrollState`: a saved `LazyListState` plus the restored position, held until the rows first arrive, then applied once or clamped to the last item); tests `app/src/test/java/…/ui/design/ListScrollRestoreTest.kt` (6 cases: rows one frame late, the header alone until then; a second push after the header-only list measured; a player's scroll before the rows arrive; shorter (30 rows) on Back then growing, with the rows late and with them on the first frame; a new list) and `app/src/test/java/…/ui/shell/ShellScrollRestoreTest.kt` (Fishing/Lingcod, Crafting, Quests, Villagers grid, Gifts). `StardewTrackerList.kt` unchanged (see Decisions).

Proofs (each run against a mutated `StardewList.kt`, the fix restored after):
- `origin/master`'s file: `scrolledToRow40…` and `pushedAgain…` and the Fishing, Villagers and Gifts shell cases fail (`ComposeTimeoutException`).
- `2960ed5`'s file (round 1): `shorterOnBack_thenGrowing_staysPut` and `rowsOnTheFirstFrame_shorterOnBack_thenGrowing_staysPut` fail.
- `aacad63`'s file (round 2): `rowsOnTheFirstFrame_shorterOnBack_thenGrowing_staysPut` fails (`no jump to row 40 expected:<false> but was:<true>`).
- Saver's held branch removed: `pushedAgainBeforeTheRowsArrive_stillComesBackToRow40` fails.
- Scroll check removed: `aScrollBeforeTheRowsArrive_dropsTheRestore` fails.
- Clamp removed: `shorterOnBack_thenGrowing_staysPut` fails.
With the fix all 11 cases pass, 5 times in a row with `--rerun`. No golden changed.
