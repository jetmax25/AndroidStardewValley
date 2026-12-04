# ASV-411: Put the player switcher on Today and the Villagers screens, give them the shell's farm line, and read friendship in one query (BACKLOG 10.1.8, 10.2.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-407, ASV-410 (villager files), ASV-429 (`FarmTodayDataSource.kt`, `TodayRoute.kt`), ASV-441 (`villagers/CalendarSort.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**Backlog:** `docs/sprints/BACKLOG.md` 10.1.8 (the villager and Today screens' part), 10.2.8 (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:36-38` (`.today`: `friendshipTalked`, `friendshipGifts`, `spouse`, `todo`; `.friendship`: hearts, talked, gifts, dating, spouse), `:43` (`.heartEvents`: `villagerEventIds`, hearts, spouse), `:83-87` (Today always the switcher), `:133-152` (chrome on root screens only, with more than one player), `:214-240` (Today's root is re-read on a switch); every feature reads and writes the **viewed** player's store (`coop.tracker(for:)`, `CoopPlayers.swift:317-323`), pushed pages included; tests `AppShellTests/CoopChromeTests.swift:76` `testEachScreenShowsItsChromeOnlyOnACoopFarm`, `StardewValleyGuideTests/CoopSwitcherStorageTests.swift` `testSelectingBInTheSwitcherMakesTheFriendshipTrackerReadBsHearts`.

## Scope

- **Viewed player.** Every Today and villager model that reads or writes a per-player domain takes `LocalShellEnvironment.current.viewedPlayer` instead of the `ProgressScope.HOST` default: Today (`today/TodayViewModel.kt`, `today/FarmTodayDataSource.kt` talked / gifts / spouse), Friendship (`villagers/FriendshipListModel.kt`, `FriendshipProgress.kt`, `FriendshipEditorModel.kt`), heart events (`HeartEventsModel.kt`, `HeartEventProgress.kt`), the villager page's relationship cards (`VillagerRelationshipModel.kt`) and Gifts' "Gave as gift today". Each source keys on `(farmId, playerId)` with `distinctUntilChanged` (LANES rule 3); as iOS (D1), **a write looks the viewed player up at write time**: the write path reads `viewedPlayer.value` when it runs (then, inside its lock, the stored value fresh, LANES rule 2), never a player id captured when the screen or source was built. iOS screens get the coordinator's store, built with `player = .active(...)` (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62`), and each write resolves the row's player then: `update` (`:233-250`) → `rowPlayer` → `farmhandID()` (`:174-193`); only Perfection's co-op counts, the any-player gate and save import use `.pinned` stores. On a switch the visible screen is rebuilt at once (`reloadForPlayerSwitch`, `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214-240`), so no stale control survives: on Android the sources re-key on the viewed player through `distinctUntilChanged` and redraw on the flow's next emission (Room flows emit asynchronously; harmless, because a write reads the viewed player fresh), and ASV-407 pops the other tabs (review of #204, round 2, finding 2).
- **Chrome.** Today's bar, Friendship and Heart events (root screens) pass `rememberCoopChrome(CoopScreen.TODAY / FRIENDSHIP / HEART_EVENTS)` to `StardewBarTitle` (ASV-407); pushed villager pages draw none, as iOS.
- **10.1.8.** `ScheduleScreen.kt`, `VillagersGridScreen.kt`, `ChildrenScreen.kt`, `BirthdaysScreen.kt`, `GiftsListScreen.kt` (and any other villager or Today screen still starting its farm line with `produceState(null) { currentFarm()… }`) read `rememberShellFarmName()` (`ui/shell/ShellFarmName.kt`, ASV-346), so the farm line draws in the first frame.
- **10.2.8.** Friendship's per-villager flows (`FriendshipListModel.kt`, `FriendshipProgress.kt`) become one `FarmStore.progressByDomain` read per screen (ASV-347's pattern), so the observer count no longer grows with the villagers.

## Out of scope

- Today's to-dos and crops (ASV-429, 418). Checklists screens (ASV-412, 413). The Villagers grid and Birthdays get no chrome (not in iOS's table).

**Files:** `…/ui/villagers/**`, `…/villagers/**`, `…/ui/today/TodayScreen.kt`, `…/ui/today/TodayRoute.kt`, `…/today/{TodayViewModel,FarmTodayDataSource}.kt`, their tests and the villager / Today goldens that change. About 550 lines.

## Acceptance criteria

- [x] `CoopVillagersTest` (`RoomTestDb`, a farm with host and Sam): `testSelectingBInTheSwitcherMakesTheFriendshipTrackerReadBsHearts`; Sam's 4 hearts on Abigail do not show for the host; "Gave as gift today" with Sam viewed writes Sam's row only; Today's talked-to count follows the switch; `testEachScreenShowsItsChromeOnlyOnACoopFarm` for Today, Friendship, Heart events (and none on the villager page).
- [x] `aWriteAfterASwitchToSam_landsOnSam` (Friendship hearts stepper): deterministic, no thread timing. With the host viewed, switch to Sam, wait until the screen shows Sam's values, then use the hearts stepper; the write lands on Sam's row and the host's row is unchanged (iOS: the rebuilt screen writes through the active-player store).
- [x] `aWriteReadsTheViewedPlayerAtWriteTime` (Friendship hearts stepper, the model's write path, no recomposition): build the source with the host viewed, set `viewedPlayer` to Sam without letting the screen redraw, then invoke the write; it lands on Sam's row (iOS `farmhandID()` at write time, `SDTrackerProgressService.swift:174-193, 233-250`). It fails when the write uses a player id captured when the source or screen was built (record the run).
- [x] 10.1.8: for each screen listed, a first-frame test asserts the farm line is drawn without advancing the clock (fails with `produceState(null)`).
- [x] 10.2.8: `FriendshipListModelTest` counts one Room observer for the list (fails on the per-villager flows).
- [x] Every villager and Today golden unchanged on a single-player farm.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pushed pages read the viewed player but draw no chip. | iOS mounts chrome on roots only (`coopScoped`), yet every page reads the viewed store. |
| **Binding orchestrator decision (overrides README decision 9 and this ticket's "reads `viewedPlayer.value`"):** a co-op write calls `CoopPlayers.viewedPlayerId(farmId)` at the moment of the write, never `viewedPlayer.value` nor the player drawn on screen. | `VillagersDependencies.writePlayer(farmId)`; `FriendshipProgress` / `HeartEventProgress` take a `writePlayer: suspend () -> String` asked inside each write (and every read a write decides from is that player's, read fresh in it). Test hosts build a real `CoopPlayers`. |
| A screen with no co-op service (`coop == null`, a host with no shell) writes the host's rows and draws no chrome. | `ShellEnvironment.coop` is null only without a shell; then there is one player. |
| The farm line reads the shell's (`VillagersDependencies.farmName`, from `ShellEnvironment.farmName`) and falls back to the store's farm when the shell has none. | Screens are hosted without a shell in most tests; the fallback keeps their farm line. With a shell the line is there in the first frame (10.1.8). |
| Today's "talked-to count" criterion is tested through Today's per-player friendship read that exists on Android: a birthday villager's "can gift today" (`friendshipGifts`). | Android's Today draws no talked-to count; adding one is out of scope. |
| Today's view model follows the shell drawn now: `TodayNavigatorHolder` keeps a `MutableStateFlow` of the shell's viewed-player flow, which the route updates; the model reads `flatMapLatest`. Villager screens hold no view model: their source is remembered in the composition from the current shell's dependencies. | PR #244 review: a holder that captured the old activity's flow froze after a re-creation. Tested by `afterARecreatedShell_aSwitchStill…`. |
| `TodayRoute.kt`'s copy of `NotesSource.todayOf` stays. | Removing it needs `notes/TodosListModel.kt` (not this ticket's file) to make `todayOf` public; recorded as a follow-up. |

## Close-out

- **Write-time player.** `FriendshipProgress` and `HeartEventProgress` take `writePlayer: suspend () -> String` (default: the read player); every write asks it when it runs, and the read it decides from (the spouse for the cap and dating, the gift stamps, the talked box, the seen flag) is that player's, fresh. New `FriendshipProgress.togglePartner` / `toggleTalked` (one transaction) and `setDating(…, allow)` replace the screens' read-then-write from the drawn state. Villager screens pass `VillagersDependencies.writePlayer(farmId)` = `CoopPlayers.viewedPlayerId(farmId)`.
- **Viewed player.** `VillagersDependencies` gains `farmName`, `viewedPlayer`, `coop` (from `ShellEnvironment`); `rememberVillagersProgressKey` keys Friendship, the Friendship page, Heart events, the event page and the villager page on `(farm id, viewed player)`, `distinctUntilChanged`. Schedule reads the viewed player's hearts, events seen and spouse. Today: `TodayDependencies.viewedPlayer`, the day re-loaded on each distinct one (cards dropped on a switch); `loadDay(date, playerId)`; `FarmTodayDataSource(…, playerId)`.
- **Chrome.** Today (`TodayScreen(coop = …)` from `TodayRoute`), Friendship and Heart events (whole list) pass `rememberCoopChrome`; pushed pages none.
- **10.1.8.** Schedule, Villagers grid, Children, Birthdays, Gifts, Friendship, Friendship page, Heart events, event page and villager page read the shell's farm line (`rememberVillagersFarmLine`).
- **10.2.8.** `FriendshipSnapshot.observe` is one `progressByDomain` query; the Friendship page and the villager page's cards derive their state from it (`FriendshipProgress.snapshot()`).
- **Failing runs recorded (each change reverted after):** `aWriteReadsTheViewedPlayerAtWriteTime` with `friendshipProgress` built as `FriendshipProgress(farmStore, farmId, playerId)`: `expected:<4> but was:<null>`. `theOpenListHoldsOneProgressObserver` with the five per-domain flows: `tracker_progress observers expected:<1> but was:<5>`. `afterARecreatedShell_aSwitchStillReloadsToday` with `TodayRoute` passing `environment.viewedPlayer` straight to the view model: `ComposeTimeoutException` (Alex stayed giftable). `villagersGrid_…` and `villagerPage_drawsTheFarmLineInItsFirstFrame` failed on the `produceState` code before those screens changed.
- **Villager page:** the relationship cards appear once the (farm, viewed player) key is read, and their state resets on each new source (`produceState`), so no card draws "not set" or the previous player's hearts while the new source loads (caught by `VillagerRelationshipCardTest.minusFromZero_clearsTheStoredHearts` in the full run).
- **Runs:** `today.*`, `ui.today.*`, `villagers.*`, `ui.villagers.*` with golden verification green (530 tests); full `verifyRoborazziDebug` (2747 tests) and `lintDebug` green apart from the card race fixed above, whose suite then passed. Today's view-model tests in `CoopVillagersTest` idle the Robolectric main looper (`awaitMain`): the model runs on `Dispatchers.Main`, which the v2 compose rule's clock does not drive.
- **Goldens:** none changed.
- **Not changed:** `TodayRoute.kt`'s copy of `NotesSource.todayOf` (needs `notes/TodosListModel.kt`); the villager page's per-villager `canGiftToday` / `spouseId` flows (not in 10.2.8's list).
