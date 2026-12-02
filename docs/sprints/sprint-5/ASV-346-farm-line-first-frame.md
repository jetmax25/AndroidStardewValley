# ASV-346: Draw the bar's farm line in the first frame

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.6 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared bar; every new screen)
**iOS reference (at `034ccf35`):** the navigation bar's two-line title is set before the screen appears (`Packages/CoreUI/Sources/CoreUI/` bar title, grep `farm`).

## Scope

- The two-line bar title (`chrome.barTitle`, `ui/design/StardewChrome.kt:12`) reads the farm name from a flow that starts empty, so the farm line appears one frame late on every new screen and on Today (#90). Give the shell's current-farm state an initial value read before the first composition (the shell already loads the farm for its environment) or hold the bar's farm line in the shell's state so a pushed screen starts with it. Pick the smallest change and record it.

## Out of scope

- The farmless database (ASV-333).

## Acceptance criteria

- [ ] `StardewBarTitleTest` (or a shell case): the first composed frame of a pushed Checklists screen and of Today already shows the farm line (`mainClock.autoAdvance = false`, one frame); it fails on the old code.
- [ ] No golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the bar title / shell state files changed; a test. About 150 lines.
