# ASV-136: Put Today in the shell's Today tab

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-121, ASV-125, ASV-131, ASV-135 |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:627-680` (`makeTodayScreen`: rows push on the Today tab; open villager, crops, fishing, item, festival, schedule, to-do; `loadDay` built off the main thread; slider defaults); `:661-700` (`forageCheckOff`).

## Scope

- **S2 shell edit 2 of 3:** `ui/shell/StardewShell.kt`: the Today tab root becomes `TodayScreen` (replacing the placeholder) bound to `TodayViewModel` with `FarmTodayDataSource` (ASV-125) as `loadDay`, `FarmStore.advanceDay` (ASV-121) as Next day, ASV-123 forage boxes; item rows open `item/{id}` (ASV-131) on the Today tab; villager rows open `villager/{name}` (ASV-131) and schedule rows `villager/{name}/schedule` (ASV-131 adds it as Coming soon "Schedule" on every tab; S3 fills it); Crops, Fishing, festival and to-do rows open the named Coming soon route ("Crops", "Fishing", "Calendar", "Notes & To-dos") until their sprints bind them.
- `ui/today/TodayRoute.kt`: the binding composable (view model factory from `ShellEnvironment`).
- Update the shell's Today goldens.

Files: `ui/shell/StardewShell.kt`, `ui/today/TodayRoute.kt`, `app/src/testDebug/.../ui/shell/{ShellActivityTest,ShellScreenshotTest}.kt`, goldens `shell_today_{light,dark}`.

## Out of scope

- The S3 villager/schedule bindings (S3 ASV-167 replaces the Coming soon routes). Co-op player switcher on Today (S6).

## Acceptance criteria

- [ ] `ShellActivityTest`: launching on a Summer 13 Year 1 farm shows "Alex" under "Birthdays today"; tapping "Next day" shows "Summer 14, Year 1 · Sunday" and stores Summer 14 in the farm; a daily domain registered in the test is cleared; tapping a loved gift opens its item detail on the Today tab and back returns to Today.
- [ ] Goldens `shell_today_{light,dark}` re-recorded; the other `shell_*` goldens unchanged.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
