# ASV-616: Build the Crop Planner and Season Plan screens

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#406) | ui | ASV-612, ASV-614 |

**Parity row:** `docs/parity/MATRIX.md` → Crop / layout planner

**iOS reference (at `034ccf35`):**
- `Packages/FarmPlannerFeature/Sources/FarmPlannerFeature/FarmPlannerFeature.swift:100-175` (`CropPlannerRootView`).
- `.../SeasonPlanView.swift` (295 lines): view 18-150, `PlantingEditorView` 152-204.
- Tests: `CropPlannerScreenTests.swift`, `CropPlannerScreenWiringTests.swift`.

## Scope

In `…/ui/planner/`, shell only (D11):

- **Root** (route `<tab>/cropPlanner`, title "Crop Planner", not gated, as iOS): two opening rows, "Season Plan" — "Plantings, harvests and profit for one season"; "Farm Layout" — "Sprinklers and scarecrows on a tile grid". Ids `cropplanner.seasonPlan`, `cropplanner.layout`. Farm Layout pushes the layout route (ASV-617 fills it).
- **Season Plan** (title "Season Plan") inside `StardewProGate(isPro, "Season plan", onShowPaywall)`: a card with the Season menu (value "{Season}, Year N") and Sell quality menu; "Add planting" button, or the "No crops to plant in this season." row; one card per line (one TalkBack stop, "title · subtitle", action "Remove", tap asks "Remove {title}?" with "Remove" and "Cancel"); empty text; total card, later-season note, "Commit to farm" (disabled when nothing is uncommitted), committed text.
- **Editor**: a modal bottom sheet (as `StardewFilterSheet`) with Crop menu, "How many: N" stepper, "Plant day: {Season} N" stepper, Fertilizer menu ("None" + catalog names), Re-plant menu, the replant note, "Add to plan", "Cancel". The open draft survives rotation.
- Ids: `plan.season`, `.quality`, `.noCrops`, `.addPlanting`, `.empty`, `.line.<i>`, `.total`, `.laterSeasons`, `.commit`, `.committed`, `.crop`, `.count`, `.day`, `.fertilizer`, `.replant`, `.replantNote`, `.add`, `.cancel`.
- Bar subtitle and everything else as ASV-612's screen; no player switcher.

## Out of scope

- Farm Layout screen (ASV-617). Model rules (ASV-614).

**Files:** edit `…/ui/planner/SeasonPlanDestinations.kt` (placeholder from ASV-612); new `…/ui/planner/{CropPlannerScreen,SeasonPlanScreen,PlantingEditorSheet}.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/planner/{SeasonPlanScreenTest,SeasonPlanScreenshotTest}.kt` and goldens; also `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityTest.kt` (two cases expected the "Crop Planner" row to open Coming soon), `…/ui/shell/ShellHubs.kt` (KDoc), `app/src/test/…/planner/SeasonPlanModelTest.kt`, and two carries from ASV-612's review: `…/ui/goals/GoalPlannerScreen.kt` and `…/ui/goals/GoalPlannerScreenTest.kt`.

## Acceptance criteria

- [x] `SeasonPlanScreenTest` ports from `CropPlannerScreenTests`: root rows push their screens; two opening rows; free player gets the locked Season Plan and Unlock Pro calls `onShowPaywall`; every part drawn and each line one stop; editor draws every control and adds the line.
- [x] `SeasonPlanScreenTest.commitFromTheScreenWritesPlantingsAndNeverChecksOff` over a real farm (fails if the screen is unwired); `hubRowOpensCropPlanner`.
- [x] Goldens committed: root, locked, empty plan, two-line plan with commit, editor, plan at 200% font.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51488378777 passed on `77a2a4d6`, the head merged as #406 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| iOS sheet → bottom sheet; iOS confirmation dialog → the app's confirm dialog. | D5 platform equivalents. |
| Lock case for the layout screen is tested in ASV-617. | That screen lands there. |
| The lock is gated on the app's Pro flow, not the model's state; the model is built after `CropPlanner.load`. | A Pro player never sees the lock while the tables load. |
| The model is kept in a `ViewModel` on the screen's entry; the paywall opener is set while composed and cleared on dispose (A22). | The plan survives a tab switch and rotation. |
| The line's "Remove" accessibility action removes at once; a tap asks first. | iOS `SeasonPlanView.swift`. |
| The sheet and the question are keyed on the farm id. | They belong to the farm they were opened on. |
| Steppers step from the latest draft, clamped. | Quick taps before a redraw must each count. |
| Editor controls sit on `surfaceOnArt`. | iOS `PlantingEditorView`. |
| Menu buttons read "Title: value", as the Goal Planner's. | One look for both planners. |

## Close-out

- Tests: `SeasonPlanScreenTest` 15, `SeasonPlanScreenshotTest` 6 (6 goldens), `SeasonPlanModelTest` 15, `GoalPlannerScreenTest` +1; `ShellActivityTest` two cases retargeted (the Coming soon route is pushed directly; the tab-place case opens the Crop Planner root).
- Each guard broken once and its test failed: Pro gate removed (free player locked); gate on the model's state (Pro player while loading); opener not cleared (A22 case); `scope.launch` for commit (Back during a held write); `remember` for the sheet (restoration); no farm key (both farm-switch cases); Remove action asking (tap/action case); stale stepper (quick taps); layout row unwired (root push); root unwired (hub row); Season Plan unwired (commit case and 12 more); `floor` rounding (rounding case); same farm not updating today (new-day case); no `!hasLoaded` branch (failed first load).
- Not run locally: the full validate command (CI runs it).
- Follow-up: the Goal Planner's year stepper can lose a step on quick taps, as iOS.

Close-out fixes from the reviews (each new test seen failing with its guard broken):

- A "Remove …?" restored over a plan without its line (process death) is dropped, so the next line added is not asked about. `aQuestionRestoredOverAnEmptyPlanIsNotAskedOfTheNextLine`; broken: the drop removed. The same test first restores with the line still there and sees the question again; broken: `remember` in place of `rememberSaveable`.
- TalkBack reads "Double-tap to ask to remove this planting". `theSeasonPlanDrawsEveryPartAndEachLineIsOneStop`; broken: the old label.
- The plan's menus name their value in the title only, not also as a state. `eachMenuSaysItsValueOnce`; broken: the state back.
- `backDuringAHeldCommitStillWritesEverything` asserts six plantings after the writes settle; broken: every draft written twice.
- `aSeasonWithNoCropsSaysSoInPlaceOfAddPlanting` (drawn from a state: every shipped season has crops) and `aLineHarvestedAfterTheSeasonDrawsTheLaterSeasonNote`; broken: the row's words emptied, the note's tag removed.
