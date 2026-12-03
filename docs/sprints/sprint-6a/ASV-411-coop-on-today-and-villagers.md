# ASV-411: Put the player switcher on Today and the Villagers screens, give them the shell's farm line, and read friendship in one query (BACKLOG 10.1.8, 10.2.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-407, ASV-410 (villager files), ASV-429 (`FarmTodayDataSource.kt`, `TodayRoute.kt`), ASV-441 (`villagers/CalendarSort.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**Backlog:** `docs/sprints/BACKLOG.md` 10.1.8 (the villager and Today screens' part), 10.2.8 (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:36-38` (`.today`: `friendshipTalked`, `friendshipGifts`, `spouse`, `todo`; `.friendship`: hearts, talked, gifts, dating, spouse), `:43` (`.heartEvents`: `villagerEventIds`, hearts, spouse), `:83-87` (Today always the switcher), `:133-152` (chrome on root screens only, with more than one player), `:214-240` (Today's root is re-read on a switch); every feature reads and writes the **viewed** player's store (`coop.tracker(for:)`, `CoopPlayers.swift:317-323`), pushed pages included; tests `AppShellTests/CoopChromeTests.swift:76` `testEachScreenShowsItsChromeOnlyOnACoopFarm`, `StardewValleyGuideTests/CoopSwitcherStorageTests.swift` `testSelectingBInTheSwitcherMakesTheFriendshipTrackerReadBsHearts`.

## Scope

- **Viewed player.** Every Today and villager model that reads or writes a per-player domain takes `LocalShellEnvironment.current.viewedPlayer` instead of the `ProgressScope.HOST` default: Today (`today/TodayViewModel.kt`, `today/FarmTodayDataSource.kt` talked / gifts / spouse), Friendship (`villagers/FriendshipListModel.kt`, `FriendshipProgress.kt`, `FriendshipEditorModel.kt`), heart events (`HeartEventsModel.kt`, `HeartEventProgress.kt`), the villager page's relationship cards (`VillagerRelationshipModel.kt`) and Gifts' "Gave as gift today". Each source keys on `(farmId, playerId)` with `distinctUntilChanged` (LANES rule 3); a write goes to **the player whose source rendered the control**: each source captures its `playerId` when it is built for that player (iOS: a screen writes through the tracker it holds, pinned to one player; `AppShellCoop.swift:196-240` rebuilds the screen rather than retargeting it), so a tap delivered after a switch still lands on the player it was shown for. Inside the lock the write re-reads only the **value** (LANES rule 2), never the viewed player (review of #204, finding 6).
- **Chrome.** Today's bar, Friendship and Heart events (root screens) pass `rememberCoopChrome(CoopScreen.TODAY / FRIENDSHIP / HEART_EVENTS)` to `StardewBarTitle` (ASV-407); pushed villager pages draw none, as iOS.
- **10.1.8.** `ScheduleScreen.kt`, `VillagersGridScreen.kt`, `ChildrenScreen.kt`, `BirthdaysScreen.kt`, `GiftsListScreen.kt` (and any other villager or Today screen still starting its farm line with `produceState(null) { currentFarm()… }`) read `rememberShellFarmName()` (`ui/shell/ShellFarmName.kt`, ASV-346), so the farm line draws in the first frame.
- **10.2.8.** Friendship's per-villager flows (`FriendshipListModel.kt`, `FriendshipProgress.kt`) become one `FarmStore.progressByDomain` read per screen (ASV-347's pattern), so the observer count no longer grows with the villagers.

## Out of scope

- Today's to-dos and crops (ASV-429, 418). Checklists screens (ASV-412, 413). The Villagers grid and Birthdays get no chrome (not in iOS's table).

**Files:** `…/ui/villagers/**`, `…/villagers/**`, `…/ui/today/TodayScreen.kt`, `…/ui/today/TodayRoute.kt`, `…/today/{TodayViewModel,FarmTodayDataSource}.kt`, their tests and the villager / Today goldens that change. About 550 lines.

## Acceptance criteria

- [ ] `CoopVillagersTest` (`RoomTestDb`, a farm with host and Sam): `testSelectingBInTheSwitcherMakesTheFriendshipTrackerReadBsHearts`; Sam's 4 hearts on Abigail do not show for the host; "Gave as gift today" with Sam viewed writes Sam's row only; Today's talked-to count follows the switch; `testEachScreenShowsItsChromeOnlyOnACoopFarm` for Today, Friendship, Heart events (and none on the villager page).
- [ ] `aWriteAfterASwitchLandsOnThePlayerItWasShownFor` (Friendship hearts stepper): deterministic, no thread timing. Render with Sam viewed and keep the control's click callback from Sam's render; switch to the host and wait until the screen shows the host's values; then invoke the kept callback; assert the write landed on Sam's row and the host's row is unchanged. It fails when the write re-reads the viewed player at write time (record the run).
- [ ] 10.1.8: for each screen listed, a first-frame test asserts the farm line is drawn without advancing the clock (fails with `produceState(null)`).
- [ ] 10.2.8: `FriendshipListModelTest` counts one Room observer for the list (fails on the per-villager flows).
- [ ] Every villager and Today golden unchanged on a single-player farm.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pushed pages read the viewed player but draw no chip. | iOS mounts chrome on roots only (`coopScoped`), yet every page reads the viewed store. |

## Close-out

(Implementer fills.)
