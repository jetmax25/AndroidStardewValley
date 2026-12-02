# ASV-174: Build the villager Schedule screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-162, ASV-163, ASV-169, ASV-177 |

**Parity row:** `docs/parity/MATRIX.md` → Schedules
**iOS reference (at `034ccf35`):** `Packages/ScheduleFeature/Sources/ScheduleFeature/ScheduleViews.swift`, `ScheduleFeature.swift`, `ScheduleViewModel.swift` (sections); `AppShellCoordinator.swift` `scheduleDeps` / `scheduleProgress` (~2632–2660); tests `ScheduleScreenTests.swift`

## Scope

- `…/ui/villagers/ScheduleScreen.kt` at `villager/{name}/schedule`, titled "<Name> — Schedule": List header ("Search places", Sort & filter in session mode: nothing saved), Season and Weekday as inline pill rows, Weather (Dry/Rain), Variants (The one that applies / Show all variants) and one No / Yes pill section per world fact present, in the sheet; one card per variant (label, then "9:00 AM — Pierre's General Store" lines), "or (game picks)" between alternatives; "No schedule" when none; no-matches empty state clears the search.
- Hearts come from `FriendshipProgress.storedHearts`, event-seen from `HeartEventProgress`, `married` from the spouse slot (iOS `scheduleProgress`).
- `VillagersNavGraph.kt`: `villagerDestinations`' `villager/{name}/schedule` renders this screen on every tab (replacing Sprint 2 ASV-131's Coming soon "Schedule", which ASV-167 already took over).

## Out of scope

- Show on map, where-is-everyone (Sprint 7 / Sprint 2).

## Acceptance criteria

- [x] `ScheduleScreenTest` ports `ScheduleScreenTests` cases (names cited): opens on the farm's season and weekday; switching to Rain changes the shown cards for a villager with a rain variant (villager and variant ids from `Schedules.json` cited); leaving the screen and returning resets the filters; with Abigail as spouse, "Married to Abigail" starts on.
- [x] `villager/Abigail/schedule` opened from the Today tab shows this Schedule screen (not Coming soon).
- [x] Goldens: `schedule_{light,dark}`, `schedule_sheet_light`, `schedule_alternatives_light`.
- [ ] Validate command green. (Blocked: `ShellActivityTest`, not a claimed file, still asserts the Coming soon "Schedule"; see Close-out.)

## Decisions taken by agents

| Decision | Why |
|---|---|
| The farm facts (hearts, heart events seen, spouse) are read once when the screen opens, not followed live. | iOS `scheduleDeps` reads them once as it pushes the screen; nothing on the Schedule screen changes them. |
| Hearts are read only for the villagers that this schedule's hearts conditions name (for Abigail: Sebastian and Abigail). | The resolver asks for no one else; reading every villager would cost about 30 extra Room reads. |
| The filters are copied into the session-only menu's options as extra `scheduleFilters`. The menu still writes nothing. | `StardewFilterSheet` redraws only when `menu.options` changes, but the model's choices change the model's state. Without the copy, a tap in the open sheet would not move its selection. The copy is confined to `ScheduleScreen.kt`. |
| The villager id is the `Villagers.json` row's `id` for the route's name; the name itself is used when no row matches. | The route carries the name (A11); `Schedules.json` is keyed by id. Today every id equals its name. |
| Cards are drawn in one column. | iOS `StardewAdaptiveColumns` adds columns only at iPad widths; tablet layout is S9 (D5). |
| The "leaving and returning" test disposes the screen and composes it again; the shell route is tested in `VillagersNavGraphTest`. | This waits on the exact condition being asserted, without depending on back-stack timing. |

## Close-out


- `ui/villagers/ScheduleScreen.kt` (new) holds two composables and a loader:
  - `ScheduleScreen(name, deps)` shows the bar "Abigail — Schedule" with the farm line under it.
  - `ScheduleList(model, title, farmName)` is one `LazyColumn` (`StardewListScreen`) over ASV-163's `ScheduleScreenModel`. Its header has "Search places", Sort & filter, and the Season and Weekday pill rows. The `StardewFilterSheet` holds Weather, Variants and one No / Yes section per world fact. Below the header comes one `StardewCard` per variant (one TalkBack stop), "or (game picks)" between alternatives, "No schedule" when there are none, and the no-matches row, which clears the search.
  - `loadScheduleModel` reads `FriendshipProgress.storedHearts`, `HeartEventProgress.seenIds` (as String ids) and `spouseId`.
- `VillagersNavGraph.kt`: `villager/{name}/schedule` on every tab now shows `ScheduleScreen` instead of Coming soon.
- Tests:
  - `ScheduleScreenTest` (11 tests) ports iOS `testTheRenderedScreenComposesEveryPartAndItsControlsAct` and `testTheHostedScreenKeepsItsTitleAndReportsAsTheSchedule`. It adds:
    - `opensOnTheFarmsSeasonAndWeekday`;
    - `switchingToRainChangesTheShownCards` (Abigail; `abigail-rainy-days-option-1` / `-option-2`, priority 12, group `rain`);
    - `leavingTheScreenAndReturningResetsTheFilters`;
    - `withAbigailAsSpouse_marriedToAbigailStartsOn` (iOS `testTheSpouseStartsWithMarriedOn`; `abigail-married-mondays`);
    - stored hearts (`…-under-6-hearts-with-sebastian-abigail`), no hearts, and a seen event (155, `alex-sundays-after-alex-s-14-heart-event`);
    - the no-matches search, and "No schedule".
  - Teardown follows `VillagerDetailScreenTest`: Room runs on a thread the test owns; the art-idle wait catches only `ComposeTimeoutException`; then the screen is disposed, Room is drained, and the database is closed in a `finally`.
  - `VillagersNavGraphTest`:
    - New test `villagerSchedule_fromToday_showsTheScheduleScreen_notComingSoon` opens `ShellRoutes.villagerSchedule(ShellTab.Today, "Abigail")`.
    - The old Coming soon assert is replaced.
    - Mutation check: with the route put back to Coming soon, 2 of 9 tests fail.
  - `ScheduleScreenshotTest` (4 tests): the screen draws no sprite (its pills have no art), so every golden compares exactly, with no tolerance.
- Goldens (820 × 2000, xhdpi): `schedule_light.png`, `schedule_dark.png`, `schedule_sheet_light.png` (`captureScreenRoboImage`) and `schedule_alternatives_light.png`.
- Repeats: `--tests '*ScheduleScreenTest' '*ScheduleScreenshotTest' '*VillagersNavGraphTest' --rerun` ran 10 times in a row; all 10 exited 0.
- Validate command: `1591 tests completed, 2 failed`, `BUILD FAILED in 2m 13s`. Both failures are in `app/src/testDebug/.../ui/shell/ShellActivityTest.kt` (not claimed):
  - `villagerRoutes_roundTripANameWithASpaceAndADot_onEveryTab` (line 232) asserts "Schedule, Mr. Qi" and the Coming soon text.
  - `today_villagerScheduleSectionAndInSeasonRowsOpenTheirRoutesOnTheTodayTab` (line 317) waits for "Schedule, Pierre".
  - The fix is to wait for the heading "<Name> — Schedule, " (substring) and, for Mr. Qi, "No schedule". It awaits the orchestrator's claim of that file.

## Follow-ups

- `ShellActivityTest` (testDebug) still expects the ASV-131 Schedule placeholder. It needs the two-line update above, in this PR once the file is claimed, or in a follow-up.
- `StardewFilterSheet` / `StardewSortAndFilterButton` could redraw on a feature's own state, not only on `menu.options`. That would remove Schedule's `scheduleFilters` mirror.
- `docs/design-system/ANDROID.md`'s screenshot list does not name the `schedule_*` goldens. That file is not claimed.
- iPad-width adaptive card columns (iOS `StardewAdaptiveColumns`) belong with the S9 tablet layout.
