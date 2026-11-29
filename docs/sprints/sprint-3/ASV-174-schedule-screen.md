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

- [ ] `ScheduleScreenTest` ports `ScheduleScreenTests` cases (names cited): opens on the farm's season and weekday; switching to Rain changes the shown cards for a villager with a rain variant (villager and variant ids from `Schedules.json` cited); leaving the screen and returning resets the filters; with Abigail as spouse, "Married to Abigail" starts on.
- [ ] `villager/Abigail/schedule` opened from the Today tab shows this Schedule screen (not Coming soon).
- [ ] Goldens: `schedule_{light,dark}`, `schedule_sheet_light`, `schedule_alternatives_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

