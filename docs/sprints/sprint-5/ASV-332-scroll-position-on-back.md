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
| The held position is cancelled by a player's scroll before the rows arrive, and is what a save writes while it is held. | A scroll is the player's newer intent; saving the held (not the clamped) position keeps it across a second push made before the rows arrive (tested). |
| Shell cases pick a row about 30 items down (15 for Quests, 25 items long; grid row 8 for Villagers) by what is on screen, not a fixed name; Fishing uses Lingcod on a winter farm (the season pill hides it in spring). | Names far down depend on sort and data; a fixed index keeps the case meaningful (each asserts the list's first row is off screen before and after Back). |
| Quests and Crafting already kept their place (their rows are ready on the first frame); their cases pass on the old code and stay as regression guards. Fishing, Villagers and Gifts fail on the old code. | Measured by running the shell cases against `origin/master`'s `StardewList.kt`. |

## Close-out

Files: `app/src/main/java/…/ui/design/StardewList.kt` (`StardewListScrollState`: a saved `LazyListState` plus the restored position, held until the list has an item at its index and then applied once); tests `app/src/test/java/…/ui/design/ListScrollRestoreTest.kt` (3 cases: rows one frame late, a second push before the rows arrive, a new list) and `app/src/test/java/…/ui/shell/ShellScrollRestoreTest.kt` (Fishing/Lingcod, Crafting, Quests, Villagers grid, Gifts). `StardewTrackerList.kt` unchanged (see Decisions).

On `origin/master`'s `StardewList.kt`, `ListScrollRestoreTest`'s two restore cases and the Fishing, Villagers and Gifts shell cases fail (row 40 / the row never shows again: `ComposeTimeoutException`); with the fix all 8 pass. No golden changed.
