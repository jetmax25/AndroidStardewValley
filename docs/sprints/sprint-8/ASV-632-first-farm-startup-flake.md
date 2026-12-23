# ASV-632: Give the debug shell's one-second first-farm wait a test seam (BACKLOG 16.4.3)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | ASV-604 (last of the `ShellActivity.kt` chain 622 → 625 → 604), ASV-631 (`docs/parity/PROCESS.md`) |

**Parity row:** `docs/parity/MATRIX.md` → none (test health)
**iOS reference (at `034ccf35`):** none

## Scope

- `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`: `firstFarmName` waits `FIRST_FARM_TIMEOUT_MS` (1 000 ms of real time), which a slow runner misses. Read the bound from a companion `@VisibleForTesting var` that defaults to 1 000, as `backdropPrewarm` is a seam. The app's behaviour is unchanged.
- `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityTest.kt`: `aShellRecreatedOnAFarmlessDatabase_makesTheFirstFarm_andDrawsItsLineInItsFirstFrame` sets a long bound (30 000 ms) and restores it after. Any test that asserts the bound itself keeps 1 000.
- `docs/parity/PROCESS.md`: remove the 16.4.3 row.

## Out of scope

- Changing the production bound or the start-up order.

**Files:** edited the three files above. About 25 lines.

## Acceptance criteria

- [ ] With a temporary 2 s delay in the first-farm step, the named test passes with the seam set and fails without it (recorded, then reverted).
- [ ] `ShellActivityTest` passes; the default is 1 000 ms.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A seam, not a longer production wait. | The 1 s bound keeps start-up far from an ANR (ASV-346). |

## Close-out

(Implementer fills.)
