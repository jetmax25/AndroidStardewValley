# ASV-135: Today screen: the day's sections and the "Where is everyone" slider

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-134 |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/TodayFeature/Sources/TodayFeature/TodayView.swift:177-248` (`TodayText`: plank titles, "Closed today", "In town today", "<n> bundle items may be in stock" / singular, "New recipe on TV", "Rerun" / "A recipe from an earlier episode", "The Bookseller may visit", "Sunny-day schedule at <time>", "Ready to harvest · <n> planted", "<n> days left" / "1 day left", "Overdue" / "Due today", goal rows capped at 5 plus "<n> more in the Goal Planner"); `:250-344` (`TodaySectionsView`: each section under its plank in snapshot order; static rows with no accessory for closures, cart, rerun, bookseller, special orders); `:346-380` (`TodayTimeSlider`: card with the time line and a 121-step slider, label "Time", value "9:00 AM").

## Scope

- `ui/today/TodaySections.kt`: every `TodaySection` kind after Birthdays with the iOS rows and accessories; festival → `openFestival`, recipe → `openItem`, villager location → `openSchedule`, bundle item and harvest → `openItem`, to-do box → `toggleTodo` and body → `openTodoRow`, goal box → `toggleGoalItem`.
- `ui/today/TodayTimeSlider.kt`: ASV-127 `StardewSlider` in a card.
- `TodayScreen.kt`: fill the sections slot.

Files: `ui/today/{TodaySections,TodayTimeSlider,TodayScreen}.kt`, tests and goldens `today_sections_*` in `app/src/test/.../ui/today/`.

## Out of scope

- Data for crops ready, special orders, to-dos and goals (empty in S2, ASV-125); their rows are built and tested here with fake snapshots.

## Acceptance criteria

- [x] Goldens: `today_sections_spring13_light` (Egg Festival, ten closures), `today_sections_spring7_light` (cart, Stir Fry, where is everyone), `today_sections_all_kinds_light` (fake snapshot with every kind, 7 goal items → 5 rows + "2 more in the Goal Planner"), `today_sections_dark`.
- [x] Tests: slider move to step for 1830 reads "Sunny-day schedule at 6:30 PM" and TalkBack value "6:30 PM"; a closure row has no click; cart count 1 reads "1 bundle item may be in stock"; `daysLeft` 1 reads "1 day left".
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Spring 13 / Spring 7 goldens draw the real `TodayViewModel` settled over a new farm in an in-memory database, read by the real `FarmTodayDataSource` (ASV-125, merged meanwhile), then render `TodayContent` from that settled state. So Spring 7 also lists every open spring bundle item and the cart's "111 bundle items may be in stock". | Real data is the strongest evidence; rendering a settled state avoids the live-view-model Robolectric stall (PR #82 review). |
| The section goldens are mdpi and as tall as their content (6400 dp real days, 2900 dp fixed state). The real-day goldens draw villagers' faces as blank frames (items keep their sprites); the fixed-state goldens keep their three faces. | A real spring day lists ~60 bundle items and ~35 faces. A face (61×64) is scaled by a fraction into its 48 dp frame, and nearest-neighbour sampling at a fraction differs on Linux CI: 35 faces gave a 0.12 % diff at mdpi, and xhdpi still differed (and ran the compare out of memory). Blanking faces keeps exact goldens (the same 0.0005 threshold as every Today golden) without loosening anything; faces stay covered by the fixed-state and ASV-134 goldens. |
| Unique failure tags: `TodayTags.LOAD_FAILED` split into `BIRTHDAYS_LOAD_FAILED` (`today.birthdays.loadFailed`) and `IN_SEASON_LOAD_FAILED` (`today.inSeason.loadFailed`). No new section has a failure row: sections come only from a loaded snapshot. | PR #82 review. |
| Counts before loading: `TodayUiState.inSeasonLoaded` (true only after a successful in-season read; false before, after a failed read, and when the farm flow fails). Crops, Fish and Forage draw no figure while it is false. `today_loading_light` re-recorded (its "0"s are gone); the failure state now shows the rows with no figure under "Today could not be loaded.". | PR #82 review; the only change to `TodayViewModel.kt`, with `inSeasonLoadedOnlyAfterTheTablesAreRead`. |
| `TodayScreen` lost its `sections` slot parameter and always draws `TodaySections` over the view model (`TodaySectionActions.of`); `TodayContent` keeps the slot. | Nothing else used the slot; tests and goldens fill `TodayContent`'s slot from settled states. |
| A goal item with no item keeps the default arrow but has no tap, as iOS (`onOpen: nil`, accessory defaults to `.opens`). | 1:1 with `TodayView.swift:321-325`. |
| Every section row gets a test tag (`today.section.<KIND>`, `today.closure.<shop>`, `today.cart`, `today.where.<id>`, `today.goal.<kind>.<id>`, `today.goal.more`, `today.timeSlider`, …); iOS has identifiers only on some. | Tests address rows without matching their words. |
| The slider's step is the index into `TodayAggregator.sliderTimes` (0…120); a time not in the list rests on step 0, as iOS's `firstIndex(of:) ?? 0`. | 1:1 with `TodayTimeSlider`. |

## Close-out

- `ui/today/TodaySections.kt` (sections after Birthdays in snapshot order, iOS rows/accessories/actions), `ui/today/TodayTimeSlider.kt` (card + ASV-127 `StardewSlider`, 121 steps, label "Time", value "9:00 AM"), `TodayScreen.kt` fills the slot.
- Goldens: `today_sections_spring13_light`, `today_sections_spring7_light`, `today_sections_all_kinds_light`, `today_sections_dark` (`TodaySectionsScreenshotTest`); `today_loading_light` re-recorded (counts hidden before loading).
- Tests: `TodaySectionsTest` (slider SetProgress to step 75 → "Sunny-day schedule at 6:30 PM", TalkBack value "6:30 PM"; closure and every static row have no click; cart 1 → "1 bundle item may be in stock"; `daysLeft` 1 → "1 day left"; 7 goals → 5 rows + "2 more in the Goal Planner"; order; actions; boxes); `TodayScreenTest` (unique failure tags, counts hidden until loaded); `TodayViewModelTest.inSeasonLoadedOnlyAfterTheTablesAreRead`.
- Validate command green locally (`BUILD SUCCESSFUL`, all four checkers ok).
