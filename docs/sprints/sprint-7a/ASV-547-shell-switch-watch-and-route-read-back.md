# ASV-547: Key the shell's switch pop on the farm's own viewed player, read routes back right when a value holds `&`, and pin a write after the shell is rebuilt (BACKLOG 13.1.7, 13.1.8, 14.8.3)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-500 (`ui/shell/StardewShell.kt`: ASV-500 adds `exploreDestinations(tab, deps)` to every tab's graph in this file; one owner per file) |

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

- [x] `FarmSwitchPopTest.aFarmSwitch_readsOnePairPerSwitch`: with a farmhand viewed on farm A and the host on farm B, a switch from A to B makes `ShellProgressKeys.onRead` see exactly one new pair, `(B, "")`; fails on the old `combine` (record the pairs it read). **Evidence:** passes (targeted run and validate); on the old watch (master's `StardewShell.kt` restored, M1) it fails: `expected:<[ShellProgressKey(farmId=2, playerId=)]> but was:<[ShellProgressKey(farmId=1, playerId=), ShellProgressKey(farmId=2, playerId=)]>`: the old farm with the shell flow's host read first, then Beach's host.
- [x] `FarmSwitchPopTest.aStoredFarmhandWithNoSeed_popsNothing`: a shell whose environment's `viewedPlayer` is an unseeded `MutableStateFlow(ProgressScope.HOST)` while the farm's stored viewed player is Sam; Today shown, another tab holding a pushed page: after the first frame settles, that tab's stack is unchanged. Fails on the old watch (recorded). **Evidence:** passes; the shell flow is a `MutableStateFlow(HOST)` that the test sets to Sam once Villagers holds Abigail's page and Today is shown (the unseeded `CoopPlayers.viewedPlayer()`'s late first read). On the old watch (M1) it fails: `Villagers keeps its pushed page expected:<tab/Villagers/[villager/Abigail]> but was:<tab/Villagers/[root]>`.
- [x] `aSwitchOnTheFarmTab_sendsTheOtherTabsToTheirRoots`, `aDayChangeOrARename_popsNothing` (`FarmSwitchPopTest`) and `ShellPlayerSwitchTest` (testDebug) green, unchanged except an import. **Evidence:** 4/4 `FarmSwitchPopTest` and 3/3 `ShellPlayerSwitchTest` pass (targeted run and validate). The two existing test bodies and `ShellPlayerSwitchTest` are not edited (no import needed: `internal` is visible to the module's test source sets); `FarmSwitchPopTest`'s shared `showShell()` helper gained an optional environment parameter defaulting to the old one (Decisions).
- [x] `ShellRouteReadBackTest.aValueHoldingAnAmpersand_readsBackAsIs`: a test `NavHost` with `t/{id}?a={a}&b={b}` navigated with `id = "A&B"`, `a` null, `b = "1"` reads back `t/A&B?b=1`; and `t/{id}` with `id = "A&B"` reads back `t/A&B`. Each fails on the old order (recorded). **Evidence:** passes; on master's `currentRoute()` (M1) the first case fails `expected:<t/A[&B?]b=1> but was:<t/A[?B&]b=1>`, and with the first case switched off the second fails `expected:<t/A[&]B> but was:<t/A[?]B>`.
- [x] `CoopSprintFiveTest.aWriteAfterTheShellIsRebuilt_landsOnTheViewedPlayer` passes; it fails when the Skills group holder keeps the first shell's player (record how it was broken, e.g. the source keyed on the first environment's `viewedPlayer`). **Evidence:** 8/8 `CoopSprintFiveTest` pass. M2 (`rememberCoopViewer`'s write lookup made `{ firstEnvironment.viewedPlayer.value }`, the holder keeping the first shell's player for writes): fails `the step missed Sam expected:<6> but was:<5>` (only this test fails; `aStepAfterASwitchToSam_landsOnSam` stays green). M3 (the viewer's reads keyed on the environment's `viewedPlayer` flow): fails (the page never shows Sam's 5; `ComposeTimeoutException`), with `aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer`.
- [x] `grep -n "^object ShellProgressKeys" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/StardewShell.kt` finds nothing (`internal object`). **Evidence:** no output, exit 1; the object is `internal object ShellProgressKeys` at `StardewShell.kt:323`.
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** exit 0 (Close-out).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports 0 iOS lines (iOS's pop rule is ASV-407's port; this changes the Android key only). | Budget. |
| Depends on ASV-500 and lands in sprint 7a after it. | ASV-500 edits `StardewShell.kt` (every tab's graph calls `exploreDestinations`); after ASV-500 no feature ticket edits the file, and this backlog ticket is the one exception the orchestrator orders (BRIEF routing contract). The lines it changes (`progressKeys`, `ProgressKeyWatch`, `ShellProgressKeys`, `currentRoute`) are not ones ASV-500 touches. |
| The watch reads `coop.viewedPlayer(farmId)`, not a seed or the shell's `StateFlow`. | DECISIONS A20 (a model reads the farm's own flow); BACKLOG 13.1.7. |
| 13.1.8's test uses its own `NavHost`, not a shell route. | No shell route holds a value with `&` today; `SprintSevenRoutesTest` is ASV-500's. |
| `CoopSprintFiveTest` is edited here only. | One owner per file per stage (no other sprint-7a backlog ticket lists it). |
| (Implementer) `FarmSwitchPopTest.showShell()` takes an optional `ShellEnvironment` (default the test's own); the two existing tests call it as before. | The two new cases need a co-op service in the environment; their bodies are unchanged. |
| (Implementer) `aFarmSwitch_readsOnePairPerSwitch` waits after `store.selectFarm` with a local `idleUntil` (`waitForIdle` then the check, polled, bounded by the test's timeout). | A switch made off the UI reaches the watch through the store's preference listener on the main looper; `waitUntil` alone did not drain it here (30 s timeout with Beach already current), `waitForIdle` does. The predicate is the asserted pair. |
| (Implementer) `aStoredFarmhandWithNoSeed_popsNothing` sets the shell's `MutableStateFlow` to Sam after the pages are pushed. | A flow that stays `HOST` never moves, so the old watch would not pop either; the late value is what the unseeded `CoopPlayers.viewedPlayer()` does after its first read, and it lands after the stacks exist so the pop is observable. |
| (Implementer) `ShellRouteReadBackTest` builds one host per pattern (`key(pattern)`, a new `NavController` each). | `t/{id}` and `t/{id}?a={a}&b={b}` in one graph would both match `t/A%26B`. |
| (Implementer) `currentRoute()` fills every placeholder in one regex pass after normalising. | A filled value is never searched again (a value holding `{b}` or `&` stays as is). |

## Close-out

**Commands** (worktree on `origin/master` `cbc40cdc`, branch `parity/asv-547-shell-switch-watch`):

- Targeted: `./gradlew testDebugUnitTest --tests '*.ui.shell.FarmSwitchPopTest' --tests '*.ui.shell.ShellRouteReadBackTest' --tests '*.ui.shell.CoopSprintFiveTest' --tests '*.ui.shell.ShellPlayerSwitchTest'` → `BUILD SUCCESSFUL`; 4/4, 1/1, 8/8, 3/3.
- Validate command (with this machine's `ANDROID_HOME`, in two Gradle parts and the four scripts): `assembleDebug lintDebug performanceTest` → `BUILD SUCCESSFUL in 2m 28s`; `testDebugUnitTest verifyRoborazziDebug` → `BUILD SUCCESSFUL in 7m 24s` (3520 unit tests, 0 failures, 0 errors); `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`; exit 0.

**Tests added:** `FarmSwitchPopTest.aFarmSwitch_readsOnePairPerSwitch`, `FarmSwitchPopTest.aStoredFarmhandWithNoSeed_popsNothing`, `ShellRouteReadBackTest.aValueHoldingAnAmpersand_readsBackAsIs` (new file), `CoopSprintFiveTest.aWriteAfterTheShellIsRebuilt_landsOnTheViewedPlayer`. No iOS test ported (ticket header). No golden changes.

**Mutations** (each applied alone, then reverted with `git checkout`): M1 master's `StardewShell.kt` restored (the `combine` watch on the shell flow and the fill-then-fix `currentRoute()`): both new `FarmSwitchPopTest` cases and `ShellRouteReadBackTest` fail (each half of the route test recorded separately); M2 `rememberCoopViewer`'s `playerAt` frozen on the first environment's `viewedPlayer.value`: only `aWriteAfterTheShellIsRebuilt_landsOnTheViewedPlayer` fails; M3 the viewer's reads keyed on `environment.viewedPlayer`: the new test and `aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer` fail. Messages in the boxes above.

**Notes for ASV-524** (checked against this branch's `StardewShell.kt`):

- The item page is registered in `sharedTabDestinations(tab, navigator)` (`StardewShell.kt:504`), its `ItemDetailScreen(` call at `:510` with `onOpenItem`, `onOpenDomain`, `onOpenVillager`; ASV-524's `onShowOnMap` argument goes there (e.g. `{ focus -> navigator.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw)) }`).
- This ticket changed only the switch watch (`progressKeys` `:306`, `ProgressKeyWatch.Source` `:280`, the collect at `:195`), `ShellProgressKeys` (`:323`, now `internal`) and `ShellNavigator.currentRoute()` (`:624`); the per-tab graph block (`exploreDestinations` at `:240`) and `sharedTabDestinations` are as ASV-500 left them.
- `currentRoute()` now reads back a value holding `&` or `?` as is, so a `map?pin=<id>&layer=<raw>` route reads `tab/<key>/map?pin=<decoded id>&layer=<raw>`, and with both null `tab/<key>/map`.
- The watch needs `ShellEnvironment.coop` to follow a player switch; with `coop` null (hosts without the service) it follows the farm only, with the host.

**Left:** nothing in Scope. Size: 5 files against `origin/master` (diff stat in the PR).
