# ASV-346: Give pushed screens the shell's farm name so the bar's farm line draws in the first frame, starting with Today

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-333 (`ShellActivity.kt`, file order) |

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

- [x] `ShellFarmNameTest`: with the shell's farm loaded, a newly pushed composable reading `rememberShellFarmName()` shows the name in its first composed frame (`mainClock.autoAdvance = false`); a `produceState(null)` control in the same test shows null (so the test can fail).
- [x] `TodayScreenTest` (one added case): Today's bar shows the farm line in its first composed frame on the shell's first open (Today's name comes from its view model, `TodayScreen.kt:111-114`, `TodayRoute.kt:123`, so the case is chosen where the old code shows null); it fails on the old code (record how).
- [x] No golden changes; validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Descoped to the mechanism plus Today; the rest is BACKLOG 10.1.8. | Every list screen belongs to another lane; changing them here would serialise the sprint (plan review of #154, finding 4). |
| The shell reads the farm name before `setContent` (binding, planning review and ASV-333 review). | Today is the shell's first screen: only a name known before the first frame can draw in it. |
| No `runBlocking { job.join() }` on the main thread for the `ensureFirstFarm` job (binding). `ensureFirstFarm()` and the first `currentFarm().first()` run in one step started as `lifecycleScope.async(Dispatchers.IO)`; the main thread waits for its result with `runCatching { runBlocking { withTimeoutOrNull(1 000 ms) { step.await() } } }` (`ShellActivity.firstFarmName`). Review of #182, round 1, blocking 1: the first version wrapped the work itself in `withTimeoutOrNull` inside `runBlocking(Dispatchers.IO)`, which returns only when its block ends, so an uninterruptible slow open or migration held the main thread past the bound (3011 ms measured). | Nothing in the step resumes on the main thread, so waiting there cannot deadlock; `await()` gives up at the bound while the step finishes in the background. |
| `ensureFirstFarm()` failures are caught inside the step (binding: like the prewarm's `runCatching`), and the wait sits in `runCatching`. A miss of the bound needs no retry, because the step is not cancelled and still makes the farm. The ensure runs `withContext(NonCancellable)`, so an insert that has started commits even if the activity is destroyed first. It runs on every create, re-creation included (review of #182, round 2, blocking 1). Round 1 skipped it when `savedInstanceState != null`. Destroying the activity during a slow step then cancelled the insert, and the re-created activity never retried, which left the database with no farm. With a farm present, the ensure is one count inside the bounded wait. | A failure must not crash the shell at launch; a miss must not leave a farmless database without its first farm (ASV-333). |
| `rememberShellFarmName` uses `StateFlow.collectAsState()` instead of the ticket's `collectAsState(initial = flow.value)`. | Same first value (the overload starts from the flow's `value`); lint's `StateFlowValueCalledInComposition` fails the validate command on the literal form. |
| The main thread waits at most 1 000 ms for the step; past it the first frame has no farm line (the pre-ASV-346 behaviour), the step goes on in the background and the line lands with the collection. | Far below Android's 5 s ANR; a warm local Room read takes milliseconds. Decided by the implementer (engineering tunable). `ShellActivityStartTest` checks it with a 6 s step. |
| After the first read the shell follows the farm with a `lifecycleScope` collection into the same `MutableStateFlow` that `ShellEnvironment.farmName` carries; `StardewShell`'s own `farmName` comes from that flow too. | One source for the hubs' and the pushed screens' farm line. |
| Today keeps its view model's name once it has one; the shell's name only fills the line before the view model's first emission (`TodayContent`'s new `shellFarmName`, defaulted, so every existing caller and golden is unchanged). | The view model stays the owner of Today's state; no golden or existing test changes. |
| The first frame is not observable in `ShellActivityTest` (the activity rule draws frames before the test body, and the bar wait at `:507` passes either way), so `ShellActivity`'s part is tested in a new `app/src/testDebug/…/ui/shell/ShellActivityStartTest.kt` through `Robolectric.buildActivity(…).create()`, which runs `onCreate` without drawing (review of #182, non-blocking 1), reading a new `@VisibleForTesting ShellActivity.shellFarmName`. Its slow step is a `FarmStore` dispatcher over `RoomTestDb.io` whose first task sleeps 6 s before running, rather than the review probe's slow `RoomDatabase.Callback.onOpen`, so the test keeps `RoomTestDb` (A15); both are blocking work a timeout cannot interrupt. | A test that passes with or without the fix proves nothing. |

## Close-out

Files: `app/src/main/…/ui/shell/ShellEnvironment.kt` (new `farmName: StateFlow<String?> = MutableStateFlow(null)`), new `app/src/main/…/ui/shell/ShellFarmName.kt` (`rememberShellFarmName()`), `app/src/debug/…/ui/shell/ShellActivity.kt` (first-farm step before `setContent` with a bounded wait, then a collection into the flow it passes in), `app/src/main/…/ui/today/TodayScreen.kt` and `TodayRoute.kt` (Today passes the shell's name as the fallback farm line); tests: new `app/src/test/…/ui/shell/ShellFarmNameTest.kt` (3 cases), new `app/src/testDebug/…/ui/shell/ShellActivityStartTest.kt` (2 cases), one case added to `app/src/test/…/ui/today/TodayScreenTest.kt`. No file outside the ticket's Files line besides the tests.

Evidence:
- `ShellFarmNameTest.aPushedScreen_hasTheShellsFarmName_inItsFirstFrame` (`mainClock.autoAdvance = false`, push, one frame): the helper's first frame holds "Sunny Farm", the `produceState(null)` control's holds null. With `rememberShellFarmName` collecting with `initial = null` it fails: `expected:<Sunny Farm> but was:<null>`.
- `TodayScreenTest.onTheShellsFirstOpen_theBarShowsTheFarmLine_inItsFirstFrame`: `TodayRoute` over a Room farm "Sunny" and the shell's name, `autoAdvance = false`; the bar reads "Today, Sunny Farm" in the first frame. On the old code (`TodayRoute` without `farmName = rememberShellFarmName()`) it fails: `Expected exactly '1' node but could not find any node that satisfies: (ContentDescription = 'Today, Sunny Farm')`.
- `ShellActivityStartTest.onCreate_seedsTheShellsFarmName_beforeTheFirstFrame`: right after `create()` the shell's flow holds "Sunny Farm". With the seed replaced by `MutableStateFlow<String?>(null)` it fails: `expected:<Sunny Farm> but was:<null>`.
- `ShellActivityStartTest.aSlowFirstFarmStep_doesNotHoldOnCreatePastTheBound`: over a 6 s uninterruptible step `create()` took 1689 ms (limit 4 000 ms), then the farmless database got "Unnamed", selected, and the flow read "Unnamed Farm". With the first version's wait (`runBlocking(Dispatchers.IO) { withTimeoutOrNull(1 000) { … } }`) it fails: `onCreate blocked for 6674 ms with a 1000 ms bound (a 6000 ms step)`.
- `ShellActivityStartTest.anActivityDestroyedDuringASlowStep_andRecreated_stillMakesTheFirstFarm`: a farmless database with a 6 s step runs `create()`, then `destroy()`, then `create(Bundle())`, and ends with one "Unnamed" farm, selected. With round 1's logic (the ensure skipped on re-creation and cancellable) it fails: `expected:<[Unnamed]> but was:<[]>`.
- Validate command green (`BUILD SUCCESSFUL in 5m 8s`, then `Reference data ok.`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`); `verifyRoborazziDebug` passed with no golden changed. `ShellActivityTest` (incl. the farmless case) passes with `ensureFirstFarm` in the bounded step.
