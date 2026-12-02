# ASV-346: Give pushed screens the shell's farm name so the bar's farm line draws in the first frame, starting with Today

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-333 (`ShellActivity.kt`, file order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.6 (deleted from the backlog by the sprint-5 plan); moving the other screens onto the mechanism stays as BACKLOG 10.1.8.
**Parity row:** — (shared bar; every new screen)
**iOS reference (at `034ccf35`):** the navigation bar's two-line title (`Packages/CoreUI/Sources/CoreUI/Components/StardewBarTitle.swift`) is set before the screen appears.

## Scope

Today each new screen starts its farm line at null in its own `produceState(null) { deps.farmStore.currentFarm().collect … }` (about 28 screens, e.g. `ui/checklists/cooking/CookingScreen.kt:61-63`, `FishingScreen.kt:68`, `CraftingListScreen.kt:68`, `VillagersGridScreen.kt:75-77`), so the line appears one frame late. The shell already collects the farm name (`app/src/debug/…/ui/shell/ShellActivity.kt:56-57`).

- Mechanism: `ui/shell/ShellEnvironment.kt` carries the shell's farm name as a `StateFlow<String?>` seeded from that collection, a new field **with a default** (`MutableStateFlow(null)`), so the 24 test files that build `ShellEnvironment(guideData, store, feedback)` stay unchanged; a helper `rememberShellFarmName()` (new file `ui/shell/ShellFarmName.kt`) reads it with `collectAsState(initial = flow.value)`, so a pushed screen's first frame already has the name. `ShellActivity.kt` passes it in.
- Adopted here by **Today only** (`ui/today/TodayScreen.kt` / `TodayRoute.kt`), the screen the backlog row names besides the lists.
- Not here: the other screens (files owned by lanes B2, L, V and ASV-348): BACKLOG 10.1.8 moves them, in one later ticket, once those lanes are done. S5's own screen tickets keep the existing pattern (their deps carry the store) unless this ticket has merged before they start, in which case they use the helper (no ordering imposed).

## Out of scope

- The farmless database (ASV-333). The ~27 other screens (10.1.8).

## Acceptance criteria

- [ ] `ShellFarmNameTest`: with the shell's farm loaded, a newly pushed composable reading `rememberShellFarmName()` shows the name in its first composed frame (`mainClock.autoAdvance = false`); a `produceState(null)` control in the same test shows null (so the test can fail).
- [ ] `TodayScreenTest` (one added case): Today's bar shows the farm line in its first composed frame on the shell's first open (Today's name comes from its view model, `TodayScreen.kt:111-114`, `TodayRoute.kt:123`, so the case is chosen where the old code shows null); it fails on the old code (record how).
- [ ] No golden changes; validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Descoped to the mechanism plus Today; the rest is BACKLOG 10.1.8. | Every list screen belongs to another lane; changing them here would serialise the sprint (plan review of #154, finding 4). |

## Close-out

(Implementer fills.) Files: `…/ui/shell/ShellEnvironment.kt`, new `…/ui/shell/ShellFarmName.kt`, `app/src/debug/…/ui/shell/ShellActivity.kt`, `…/ui/today/TodayScreen.kt` (or `TodayRoute.kt`); tests. About 150 lines.
