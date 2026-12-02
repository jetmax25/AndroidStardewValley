# ASV-332: Keep a list's scroll position on Back when its rows arrive after the screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-331 (`StardewTrackerList.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.9 (deleted from the backlog by the sprint-5 plan); and 10.1.3 (the same defect on the villager lists; this fix covers them, shared components), both deleted from the backlog by the sprint-5 plan.
**Parity row:** — (shared list components; every Checklists and Villagers list)
**iOS reference (at `034ccf35`):** UIKit/SwiftUI lists keep their offset across a push and pop (no reload on Back).

## Scope

- `ui/design/StardewList.kt` (`StardewListScreen`) and `ui/design/StardewTrackerList.kt`: the list's `LazyListState` is `rememberSaveable`; while the restored first-visible index is beyond the rows on screen (rows not loaded yet), hold the restore and apply it once the rows arrive (one shot per restore), so Back from a page lands where the player was (#113 rounds 1 and 2, note 3). No screen file changes, unless a screen builds its own `LazyListState`: then it passes the shared one.

## Out of scope

- Lists that already keep their place.

## Acceptance criteria

- [ ] `ListScrollRestoreTest`: a `StardewTrackerList` whose rows arrive 1 frame after composition, scrolled to row 40, pushed over and popped back, shows row 40 at the top; it fails on the old code.
- [ ] Shell cases: Fishing scrolled to Lingcod, open the fish page, Back → Lingcod still visible; same for Crafting, Quests, the Villagers grid and Gifts (`waitUntil` on the row, never on the database).
- [ ] Every existing golden unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/design/{StardewList,StardewTrackerList}.kt`; tests `test/…/ui/design/ListScrollRestoreTest.kt` and a shell case file. About 250 lines.
