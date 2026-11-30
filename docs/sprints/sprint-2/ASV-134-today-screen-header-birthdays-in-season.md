# ASV-134: Today screen: date, Next day, Birthdays and In season now

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-126, ASV-127, ASV-128 |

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

- [x] Goldens (fixed fake state): `today_summer13_{light,dark}` (Alex with gifts), `today_spring1_no_birthdays_light`, `today_loading_light`, `today_forage_open_light` (spring: 12 forage rows).
- [x] `TodayScreenTest`: "Next day" calls the action once; the Forage row toggles open/closed and its TalkBack value reads "Expanded"/"Collapsed"; a forage box toggles without opening; a forage row body opens its item; a villager row opens the villager.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Next day" is disabled while `isAdvancing` is true (binding review note), and also while the date is blank (before the farm's first emission). | The view model ignores a tap then; a disabled button says so instead of a silent no-op. |
| Before the farm's first emission (no snapshot, blank date) Birthdays shows the loading row "Loading today…", never "No birthdays today."; the blank date row is left out (binding review note). | The view model starts with `isLoading = false` and `dateText = ""`; an empty glass row would be an unnamed TalkBack stop. |
| Backdrop: `stardewBackground()` on the full-screen root `Box`, then `windowInsetsPadding(statusBars)`, then the bar title, then the `verticalScroll` column; never after `verticalScroll` (binding review note). | ASV-128 placement rule; the backdrop draws under the system bars and stays put while content scrolls. |
| `StardewBackdropBlur.prewarm` is not called here (binding review note). | ASV-136 owns shell wiring. |
| D3: only Stardew roles and components (`StardewBarTitle`, `StardewCenteredRow`, `StardewButton`, `StardewPlank`, `StardewRow`, `StardewCard`, `textSecondary`, `Body`). | D3. |
| Files: only the ticket's files (3 main, 2 tests, 5 goldens) plus this ticket file. | Ticket Files line. |
| The bar title is fixed above the scroll, not scrolled with the content. | iOS draws it in the navigation bar, which does not scroll. |
| Sprites: the screen takes a `TodaySprite` `(id, name) -> asset name` lambda defaulting to the name; ASV-136 can bind item `spriteKey`s. | iOS `TodayFeatureDependencies.sprite` is host-supplied; `TodayUiState` carries only ids and names, and the name lookup already finds villager faces and the items checked here. |
| Forage toggle's TalkBack value ("Expanded"/"Collapsed") is set with `Modifier.semantics { stateDescription }` passed to `StardewRow`. | `StardewRow` has no value parameter for an `Opens` row and is outside this ticket's files; the test proves the value merges onto the row node. |
| Android-only failure states: `dayFailed` with no snapshot shows "Today could not be loaded." in Birthdays; `inSeasonFailed` shows the same row above Crops/Fish/Forage, which still open their lists. | `TodayStrings.LOAD_FAILED` (ASV-126) exists for exactly this; zero counts or "No birthdays" would otherwise misreport. |
| `TodayScreen(viewModel)` calls `viewModel.reload()` on every resume (`LifecycleResumeEffect`). | iOS reloads on `viewWillAppear`; the view model's doc says the screen calls it on resume. |
| Goldens render `TodayContent` over the real view model's settled state (settled with `UnconfinedTestDispatcher` + `waitForLoad`, as `TodayViewModelTest` does), not the live view model inside Compose. | Running several live view models in one Robolectric class stalled their main-dispatcher loads; settling first gives a fixed, deterministic state. Alex's two loved gifts are fixed fakes (one in season) so both gift lines are covered. |

## Close-out

- Built `ui/today/TodayScreen.kt` (`TodayScreen(viewModel)`, stateless `TodayContent`, header, `TodayTags`, `TodayMetric`), `TodayBirthdays.kt` (plank, loading / failed / "No birthdays today." / villager rows with loved-gift rows), `TodayInSeason.kt` (Crops, Fish, Forage toggle row with count, arrow and TalkBack value, caption card, forage rows with sprite and box). The `sections` slot is ready for ASV-135.
- Tests: `TodayScreenTest` (10 tests: Next day once; disabled while advancing; Forage toggles and reads Expanded/Collapsed; box toggles without opening; row body opens its item; villager, gift, Crops and Fish rows open; gift lines; loading before the first emission; "No birthdays today." on a loaded empty day; failure row). `TodayScreenshotTest`: goldens `today_summer13_light`, `today_summer13_dark`, `today_spring1_no_birthdays_light`, `today_loading_light`, `today_forage_open_light` (12 spring forage rows asserted).
- Validate command: Gradle `assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug` exit 0; `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- Left for **ASV-136** (shell wiring): call `StardewBackdropBlur.prewarm` from the shell activity; build the real `TodayDependencies`; pass a `TodaySprite` that maps item ids to `spriteKey`; put `TodayScreen` in the Today tab's root.
- Out of scope, untouched: two-column layout and the assistant bubble clearance (S9).

