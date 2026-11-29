# ASV-134: Today screen: date, Next day, Birthdays and In season now

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-126, ASV-127, ASV-128 |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/TodayFeature/Sources/TodayFeature/TodayView.swift:32-175` (body on the backdrop; header: centred date row over the "Next day" button; "Birthdays today" plank with loading row, "No birthdays today.", each villager row with face then their loved-gift rows "<Name> loves it · in season" / "<Name> loves it"; "In season now": Crops and Fish rows with counts, `ForageSection` with the toggle row "Forage" (count, arrow down when open, value Expanded/Collapsed), the always-visible caption card "Foraging bundle items only", forage rows with sprite, box and open); `TodayFeature.swift:99-131` (bar title "Today" with the farm name under it).

## Scope

- `ui/today/TodayScreen.kt`: `StardewBarTitle("Today", farm = name)`, then a scrolling column on the backdrop: header, birthdays, in season, then a slot for ASV-135's sections.
- `ui/today/TodayBirthdays.kt`, `ui/today/TodayInSeason.kt`.
- Callbacks only (no navigation here): open villager, item, crops, fishing; toggle forage; next day.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/today/{TodayScreen,TodayBirthdays,TodayInSeason}.kt`, tests `app/src/test/.../ui/today/{TodayScreenTest,TodayScreenshotTest}.kt`, goldens `today_*`.

## Out of scope

- Sections after In season (ASV-135). Two-column layout on wide screens (`StardewAdaptiveColumns`, S9). The assistant bubble clearance (S9). Shell wiring (ASV-136).

## Acceptance criteria

- [ ] Goldens (fixed fake state): `today_summer13_{light,dark}` (Alex with gifts), `today_spring1_no_birthdays_light`, `today_loading_light`, `today_forage_open_light` (spring: 12 forage rows).
- [ ] `TodayScreenTest`: "Next day" calls the action once; the Forage row toggles open/closed and its TalkBack value reads "Expanded"/"Collapsed"; a forage box toggles without opening; a forage row body opens its item; a villager row opens the villager.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
