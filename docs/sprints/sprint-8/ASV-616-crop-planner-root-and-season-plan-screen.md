# ASV-616: Build the Crop Planner and Season Plan screens

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-612, ASV-614 |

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

**Files:** edit `…/ui/planner/SeasonPlanDestinations.kt` (placeholder from ASV-612); new `…/ui/planner/{CropPlannerScreen,SeasonPlanScreen,PlantingEditorSheet}.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/planner/{SeasonPlanScreenTest,SeasonPlanScreenshotTest}.kt` and goldens.

## Acceptance criteria

- [ ] `SeasonPlanScreenTest` ports from `CropPlannerScreenTests`: root rows push their screens; two opening rows; free player gets the locked Season Plan and Unlock Pro calls `onShowPaywall`; every part drawn and each line one stop; editor draws every control and adds the line.
- [ ] `SeasonPlanScreenTest.commitFromTheScreenWritesPlantingsAndNeverChecksOff` over a real farm (fails if the screen is unwired); `hubRowOpensCropPlanner`.
- [ ] Goldens committed: root, locked, empty plan, two-line plan with commit, editor, plan at 200% font.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| iOS sheet → bottom sheet; iOS confirmation dialog → the app's confirm dialog. | D5 platform equivalents. |
| Lock case for the layout screen is tested in ASV-617. | That screen lands there. |

## Close-out

(Implementer fills: commit, test counts, deviations, follow-ups added to BACKLOG.)
