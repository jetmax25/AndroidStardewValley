# ASV-135: Today screen: the day's sections and the "Where is everyone" slider

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-134 |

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

- [ ] Goldens: `today_sections_spring13_light` (Egg Festival, ten closures), `today_sections_spring7_light` (cart, Stir Fry, where is everyone), `today_sections_all_kinds_light` (fake snapshot with every kind, 7 goal items → 5 rows + "2 more in the Goal Planner"), `today_sections_dark`.
- [ ] Tests: slider move to step for 1830 reads "Sunny-day schedule at 6:30 PM" and TalkBack value "6:30 PM"; a closure row has no click; cart count 1 reads "1 bundle item may be in stock"; `daysLeft` 1 reads "1 day left".
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
