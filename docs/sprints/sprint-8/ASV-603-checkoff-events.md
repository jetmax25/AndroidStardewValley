# ASV-603: Report check-offs from the farm store

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Ads rules + UMP consent; Review prompt policy
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/CheckOffServices.swift`, `AppShellCoordinator.swift:1576` (gift); tests `Packages/AppShell/Tests/AppShellTests/{TrackerCheckOffTests,NotesTodosCheckOffTests}.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/farm/FarmWrite.kt` and `…/farm/FarmStore.kt`: `val writes: SharedFlow<FarmWrite>`, emitted after the transaction commits (buffered, never suspends the writer):
  - `CheckOff(farmId, domain, entityId, playerId, checked, changed, completedMilestone)` from `setCompleted`, `toggleCompleted` and `toggleCompletedIf` (only when it wrote). `changed` compares with the value read in the same transaction; for the to-do domain, checked over checked counts as changed (iOS SVG-405).
  - `QuietOnly` from a new `noteCheckOff()`.
  - `Imported(farmId)` from `applyImport` (never a check-off).
- The three writers take `checkOff: Boolean = true` (edits pass false) and `completedMilestone: Boolean = false`.
- `completedMilestone`: true only for a check-on in the standard Community Center domain that newly completes its bundle (so bundles done + rooms done rises, iOS `completedMilestoneCount`). Put the pure rule next to the bundle tables (`farm/CommunityCenterSlots.kt`) and have the caller pass it; use the same "bundle complete" rule as the Community Center screen.
- Audit **every** caller of the three writers (`grep -rnE 'setCompleted|toggleCompleted' app/src/main`). Check-off unless iOS writes it past its wrapper. Edits include `caveguide/MinesPrepChecklist.kt` `removeCustomItem` and `resetChecks` and the luck writes in `caveguide/SkullCavernProgress.kt`; every site whose comment says "edit, not a check-off" or names S8 is checked against iOS. Each site gets the one-line comment (sprint-7a LANES rule 17) and a row in a Close-out table.
- `villagers/FriendshipProgress.logGift` calls `noteCheckOff()` only when it writes (BACKLOG 10.5.1). The `ItemStatus.toggle` path is covered by the writer hook (BACKLOG 8.3.6; fix the ASV-133 reason text noted there).
- The legacy adapter and save import do not report check-offs.

**Files:** new `…/farm/FarmWrite.kt`, `test/…/farm/FarmWriteTest.kt`; edited `…/farm/{FarmStore,CommunityCenterSlots}.kt`, `…/caveguide/{MinesPrepChecklist,SkullCavernProgress}.kt`, `…/villagers/FriendshipProgress.kt`, other writer call sites found by the audit (comment or flag only). About 300 lines.

## Out of scope

- Sound, ad quiet period, review record (ASV-604, 606, 607).

## Acceptance criteria

- [ ] `FarmWriteTest` (`RoomTestDb`) ports: a tracker toggle reports; `setCompleted` to the stored state reports `changed = false`; values, texts and daily reset report nothing; a to-do tick over a set flag reports changed; an edit (`checkOff = false`) and an import report no check-off; a gift reports quiet only; a bundle's completing slot sets the milestone and an extra slot does not. Fails if a check-on emits nothing.
- [ ] Close-out table lists every writer call site as check-off or edit, with the iOS line for each edit.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Hook in `FarmStore`, not in each screen. | About 40 call sites; new screens are covered by default. |
| `AchievementsColumnsCheckOffTests` not ported. | Android has one column; the writer test covers the path. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
