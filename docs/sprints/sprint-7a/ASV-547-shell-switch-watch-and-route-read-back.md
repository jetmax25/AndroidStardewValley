# ASV-547: Key the shell's switch pop on the farm's own viewed player, read routes back right when a value holds `&`, and pin a write after the shell is rebuilt (BACKLOG 13.1.7, 13.1.8, 14.8.3)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-500 (`ui/shell/StardewShell.kt`: ASV-500 adds `exploreDestinations(tab, deps)` to every tab's graph in this file; one owner per file) |

**Backlog:** `docs/sprints/BACKLOG.md` 13.1.7, 13.1.8, 14.8.3 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Co-op players (fixes on a ticked row); 13.1.8 is — (backlog: test read-back).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214` (`reloadForPlayerSwitch`) → `AppShellCoordinator.swift:2039` (`popOtherTabsToRoot`) (already ported by ASV-407; the pop rule is unchanged here, only what the watch keys on). No iOS test is ported (13.1.8 is an Android test seam; 14.8.3 is the write half of DECISIONS A20).

## Scope

- **13.1.7** `…/ui/shell/StardewShell.kt`: `progressKeys(store, viewedPlayer)` (`:286-289`) combines `store.currentFarmId()` with the shell's `ShellEnvironment.viewedPlayer` `StateFlow` (`…/ui/shell/ShellEnvironment.kt:42`), which starts as its seed (or `ProgressScope.HOST` with none) and lives in the activity's scope. Two faults follow: a shell whose seed was missed reads the host first and then the stored farmhand, and pops the other tabs on that first read although nobody switched; and a farm switch changes both inputs, so `combine` can emit up to three pairs (old farm / new player, new farm / old player, new farm / new player). Key the watch on the farm's own flow (DECISIONS A20): `store.currentFarmId().flatMapLatest { id -> if (id == null || coop == null) flowOf(ShellProgressKey(id, ProgressScope.HOST)) else coop.viewedPlayer(id).map { ShellProgressKey(id, it) } }.distinctUntilChanged()`, with `coop` from `LocalShellEnvironment` (`ShellEnvironment.coop`), so each switch emits one pair and the first pair is the stored player, never a seed. `ProgressKeyWatch.Source` (`:264`) and `Attach` (`:270-278`) carry `coop` instead of the `StateFlow`; the KDoc at `:138-144` and `:281-285` says what the watch keys on now.
- **13.1.7** `ShellProgressKeys` (`:294-299`) is a public `object` with a public `var onRead` (a test hook in the module's surface): make the object `internal` (its users, `app/src/testDebug/…/ui/shell/ShellPlayerSwitchTest.kt:75, 83`, are in the same module).
- **13.1.8** `ShellNavigator.currentRoute()` (`StardewShell.kt:596-611`) fills the argument values into the pattern (`:601-607`) and only then turns the first `&` into `?` (`:610`), so a filled value holding `&` (with no `?` left, or before the first query segment) reads back with a `?` inside the value. Normalise the pattern first (drop the null optional segments and fix the leading `&` on the pattern), then fill in the values.
- **14.8.3** `test/…/ui/shell/CoopSprintFiveTest.kt:234` (`aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer`) checks only a read after the shell is rebuilt. Add `aWriteAfterTheShellIsRebuilt_landsOnTheViewedPlayer`: the same rebuild (first `CoopPlayers` scope cancelled, a new environment with a second `CoopPlayers` over the same `ViewModelStore`), showing `SkillPageScreen(deps, ShellTab.Checklists, FARMING)`; switch to Sam through the second `CoopPlayers`, wait until the page shows Sam's level, step it with the level's `StardewStepperCard.INCREASE` custom action (as `aStepAfterASwitchToSam_landsOnSam`, `:334-353`, does), and assert Sam's row moved by one and the host's did not.

## Out of scope

- Any route ASV-500 adds or `SprintSevenRoutesTest` (ASV-500 owns it).
- The pop rule itself (which tabs pop) and the switcher's chrome.

**Files:** `…/ui/shell/StardewShell.kt`; tests `test/…/ui/shell/FarmSwitchPopTest.kt`, `test/…/ui/shell/CoopSprintFiveTest.kt`, new `test/…/ui/shell/ShellRouteReadBackTest.kt`; `app/src/testDebug/…/ui/shell/ShellPlayerSwitchTest.kt` only if `internal` needs an import change. No golden changes. About 200 lines.

## Acceptance criteria

- [ ] `FarmSwitchPopTest.aFarmSwitch_readsOnePairPerSwitch`: with a farmhand viewed on farm A and the host on farm B, a switch from A to B makes `ShellProgressKeys.onRead` see exactly one new pair, `(B, "")`; fails on the old `combine` (record the pairs it read).
- [ ] `FarmSwitchPopTest.aStoredFarmhandWithNoSeed_popsNothing`: a shell whose environment's `viewedPlayer` is an unseeded `MutableStateFlow(ProgressScope.HOST)` while the farm's stored viewed player is Sam; Today shown, another tab holding a pushed page: after the first frame settles, that tab's stack is unchanged. Fails on the old watch (recorded).
- [ ] `aSwitchOnTheFarmTab_sendsTheOtherTabsToTheirRoots`, `aDayChangeOrARename_popsNothing` (`FarmSwitchPopTest`) and `ShellPlayerSwitchTest` (testDebug) green, unchanged except an import.
- [ ] `ShellRouteReadBackTest.aValueHoldingAnAmpersand_readsBackAsIs`: a test `NavHost` with `t/{id}?a={a}&b={b}` navigated with `id = "A&B"`, `a` null, `b = "1"` reads back `t/A&B?b=1`; and `t/{id}` with `id = "A&B"` reads back `t/A&B`. Each fails on the old order (recorded).
- [ ] `CoopSprintFiveTest.aWriteAfterTheShellIsRebuilt_landsOnTheViewedPlayer` passes; it fails when the Skills group holder keeps the first shell's player (record how it was broken, e.g. the source keyed on the first environment's `viewedPlayer`).
- [ ] `grep -n "^object ShellProgressKeys" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/StardewShell.kt` finds nothing (`internal object`).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports 0 iOS lines (iOS's pop rule is ASV-407's port; this changes the Android key only). | Budget. |
| Depends on ASV-500 and lands in sprint 7a after it. | ASV-500 edits `StardewShell.kt` (every tab's graph calls `exploreDestinations`); after ASV-500 no feature ticket edits the file, and this backlog ticket is the one exception the orchestrator orders (BRIEF routing contract). The lines it changes (`progressKeys`, `ProgressKeyWatch`, `ShellProgressKeys`, `currentRoute`) are not ones ASV-500 touches. |
| The watch reads `coop.viewedPlayer(farmId)`, not a seed or the shell's `StateFlow`. | DECISIONS A20 (a model reads the farm's own flow); BACKLOG 13.1.7. |
| 13.1.8's test uses its own `NavHost`, not a shell route. | No shell route holds a value with `&` today; `SprintSevenRoutesTest` is ASV-500's. |
| `CoopSprintFiveTest` is edited here only. | One owner per file per stage (no other sprint-7a backlog ticket lists it). |

## Close-out

(Implementer fills.)
