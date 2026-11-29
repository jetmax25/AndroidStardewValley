# ASV-172: Build Birthdays: the season calendar and its list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-164, ASV-165, ASV-168 |

**Parity row:** `docs/parity/MATRIX.md` → Birthdays
**iOS reference (at `034ccf35`):** `Packages/BirthdaysFeature/Sources/BirthdaysFeature/BirthdaysCalendarView.swift`, `BirthdaysListViewController.swift`, `BirthdaysViewModel.swift`; tests `BirthdaysCalendarTests.swift`, `BirthdaysDisplayOptionsTests.swift`

## Scope

- `…/ui/villagers/BirthdaysScreen.kt`: the calendar plank with the season and an arrow each side naming the neighbouring season (wrapping), weekday row, 4 × 7 days on the row fill, a face on each birthday (a day with a birthday is a button; content description "Spring 4, Kent's birthday"); under it the season's day-and-face rows sorted by list `birthdays` (in-game by day, A–Z). Opens on the current farm's season. Tapping a face or a row → `villager/{name}`.
- `VillagersNavGraph.kt`: the `birthdays` route renders this screen.

## Out of scope

- Reminders (Sprint 8).

## Acceptance criteria

- [ ] `BirthdaysScreenTest`: opens on the farm's season (farm set to Fall → Fall); the left arrow from Spring names and shows Winter; a birthday day's content description names the villager; tapping it routes to that villager.
- [ ] Goldens: `birthdays_{light,dark}`, `birthdays_winter_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

