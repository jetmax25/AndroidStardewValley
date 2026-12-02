# ASV-333: Create the first farm when the new shell opens on a farmless database

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.6 (deleted from the backlog by the sprint-5 plan); and 10.1.7 (Friendship and Heart Events empty with no farm), both deleted from the backlog by the sprint-5 plan.
**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (ticked; a new-shell gap found by the S4 exit demo)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/AppLaunchCoordinator.swift:87` (launch calls `ensureDefaultFarm()`), `StardewValleyGuide/StardewValleyGuide/SwiftData/SDFarmService.swift:164-178` (`ensureDefaultFarm`: when there is no farm, insert "Unnamed", standard type, primary, and make it current).

## Scope

- `farm/FarmStore.kt`: `ensureFirstFarm()`: in one transaction, when the `Farm` table is empty insert the same default farm the old app makes (`repositories/FarmRepository.kt:295-297`: "Unnamed", `FarmType.Standard`) and select it; a no-op otherwise; safe when the old `FarmRepository` load races it (the farm is never inserted twice: a test runs both at once).
- `app/src/debug/…/ui/shell/ShellActivity.kt`: call it before the shell's first farm read.
- Old screens: they then find a farm and never insert their own (D10; their first-farm branch stays for a database the new shell never opened).

## Out of scope

- Farm creation UI (S6).

## Acceptance criteria

- [ ] `FarmStoreTest`: an empty database gets exactly one farm "Unnamed", selected; a database with farms is unchanged; `ensureFirstFarm` racing `FarmRepository`'s first load leaves one farm.
- [ ] `ShellActivityTest` (new case): a fresh database opens the shell and the Community Center list shows its bundles with the bar "Unnamed Farm" (BACKLOG 9.1.6's demo state).
- [ ] Validate command green; `python3 tools/build_v4_id_map.py --check` unchanged (no migration change).

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/farm/FarmStore.kt`, `app/src/debug/…/ui/shell/ShellActivity.kt`; tests `test/…/farm/FarmStoreTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`. About 200 lines.
