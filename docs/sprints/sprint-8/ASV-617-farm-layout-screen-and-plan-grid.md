# ASV-617: Build the Farm Layout screen and its tile grid

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#405) | ui | ASV-612, ASV-615 |

**Parity row:** `docs/parity/MATRIX.md` → Crop / layout planner

**iOS reference (at `034ccf35`):**
- `Packages/CoreUI/Sources/CoreUI/Components/StardewPlanGrid.swift` (173 lines): cell 12-42, `glyphs` 67, lines 108-120, drawing 122-155, legend sample 157-173.
- `Packages/CoreUI/Sources/CoreUI/Theme/StardewColorRoles.swift:119-127` (`planWatered` 0.20/0.50/0.95, `planProtected` 1.00/0.95/0.60).
- `.../FarmPlannerFeature/FarmLayoutView.swift` (155 lines).
- Tests: `Packages/CoreUI/Tests/CoreUITests/StardewPlanGridTests.swift`, `CropPlannerScreenTests.testTheLayoutIsOneGridElementPlusOneRowPerItemAndTheCount`, `CropPlannerScreenWiringTests.testLayoutEditsAndACommitFromTheScreenNeverCheckOff`.

## Scope

- **`…/ui/design/StardewPlanGrid.kt`**: one `Canvas`, full width, `aspectRatio(width/height)`, square tiles on opaque `surfaceOnArt`, 1 px `separator` lines, 1 px inner inset. `glyphs(cell)` is a pure function: watered = `planWatered` fill plus a drop (no drop when a tool is on the tile); protected = dashed `planProtected` outline (width max(1, 0.08 tile), dash [2w, w]) plus a corner tick (0.35 inner width, top right); tool = white mark (filled squares with S, Q, I for sprinklers; outlined squares with C, D for scarecrows). Drop inset 30%, mark inset 12%. No state differs by colour alone. Add `planWatered`, `planProtected` to `StardewColors`. Legend sample composable.
- **Editing:** `detectTapGestures` only; tile = floor(position / side), outside ignored. No drag, no undo, no pinch (iOS has none). The grid scrolls with the page; a scroll gesture never places. Draw from one snapshot; up to 900 tiles with no per-tile composables or nodes.
- **Accessibility:** the grid is one node (`contentDescription` "Layout grid", `stateDescription` "15 by 15", click label = the hint), never one per tile. Each placed item is a row with its own "Remove" action. For TalkBack placing, the node also offers the custom action "Place on a tile", which opens a dialog with Column and Row steppers and "Place"/"Cancel".
- **Screen** (title "Farm Layout"), inside `StardewProGate(isPro, "Farm layout", onShowPaywall)`: controls card ("Place" tool menu, Width and Height steppers, 5…30), shrink note, summary; hint; grid; legend "Watered (blue, drop)", "Protected (dashed outline, corner)", each tool mark and name; placed item rows; "Nothing placed yet."; "Clear layout" only when items exist, asking "Clear layout?" with destructive "Clear layout" and "Cancel". Ids `layout.tool`, `.width`, `.height`, `.summary`, `.grid`, `.empty`, `.item.<x>.<y>`, `.clear`.

## Out of scope

- Model and storage (ASV-615). Tillable-tile maps (iOS UI never sets them). Zoom.

**Files:** edit `…/ui/planner/FarmLayoutDestinations.kt` (placeholder from ASV-612), `…/ui/design/StardewColors.kt`; new `…/ui/design/StardewPlanGrid.kt`, `…/ui/planner/FarmLayoutScreen.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/design/StardewPlanGridTest.kt`, `…/ui/planner/{FarmLayoutScreenTest,FarmLayoutScreenshotTest}.kt` and goldens.

## Acceptance criteria

- [x] `StardewPlanGridTest` ports all 6 iOS cases (the contrast case in `StardewContrastTests` for the two new colours is ported as `planColoursContrast`, 3:1).
- [x] `FarmLayoutScreenTest.tappingATilePlacesAndTappingAgainRemoves` through real pointer input, including a corner tile (fails if touch mapping is wrong); `aScrollPlacesNothing`; `oneGridNodePlusOneRowPerItem` (under 40 semantics nodes); `talkBackCanPlaceAndRemove`; `freePlayerSeesTheLockAndUnlockOpensThePaywall`; `editsNeverCheckOff`.
- [x] Goldens committed: empty 15×15; mixed layout with all five tools and an overlapped tile; 30×30; locked; 200% font.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51491339737 passed on `8728ff93`, the head merged as #405 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Place on a tile" TalkBack action and dialog. | iOS lets VoiceOver touch the grid directly; Android has no equivalent (D5). |
| Lettered squares replace SF Symbol marks. | No SF Symbols; shapes and letters stay distinct without colour. |
| The letters are 5 × 7 pixel paths, not text. | No allocation or font measuring while drawing; same pixels on every machine. |
| "1 px" lines and inset are 1 dp. | iOS's points, as elsewhere in the design system. |
| TalkBack's click on the grid also opens "Place on a tile". | A click has no tile; doing nothing would be a dead control. |
| "Place" is disabled, with a line saying why, on a tile that holds a tool. | A tap there removes the tool. |
| `FarmLayoutState.isCounting` added to `planner/FarmLayoutModel.kt` (outside the Files line). While true the summary reads "Counting tiles…" and rows name the tool without a count. | A large layout's recount trails its placements; an old total must not read as final. |
| `planner/FarmLayoutModelTest.kt` (outside the Files line) asserts `isCounting` set and cleared. | Review of PR 405. |
| A tap is a finger that stays within the touch slop, alone; anything else does nothing. | `detectTapGestures` has no movement limit, so a sideways swipe or pinch placed where it lifted. |
| All dashed outlines are one path. | Hundreds of dashed draws are slow. |
| Under 16 dp a tile, a scarecrow's outlined square takes the whole tile with a 1 dp line, and its letter keeps 1 dp clear (not the 12% inset). | At 30 wide on a 360 dp phone C and D merged with the outline. |
| The grid's click label is "Place on a tile", not the hint. | The click only places; removing is each row's action. |
| The dialog reopens on the last column and row. | Review of PR 405. |
| `ui/design/StardewColors.kt` not edited. | `planWatered` and `planProtected` were already there. |
| No drag placing or erasing. | Scope: taps only (iOS has none). |
| The grid keeps only tiles that show something and builds its paths once per snapshot and size. | No per-tile nodes or per-frame allocation per tile. |

## Close-out

- Tests: `StardewPlanGridTest` 8 (the 6 iOS cases, `planColoursContrast`, the small-tile letter), `FarmLayoutScreenTest` 19, `FarmLayoutScreenshotTest` 6
  With the goals, shell and layout-model classes: 138 run, 0 failed (`verifyRoborazziDebug`), and `assembleDebug`,
  `lintDebug` and the four Python checks pass. The full validate command was not run locally; CI runs it.
- Each new test was seen failing with its behaviour broken:

| Break | Failed |
|---|---|
| Drop mark's condition inverted | four glyph tests |
| Corner tick removed | protected, watered-and-protected |
| `planWatered` darkened | `planColoursContrast` |
| A semantics node per tile | `theGridIsOneElementWithItsLabel`, `oneGridNodePlusOneRowPerItem` |
| Tap x and y swapped | tapping (square and non-square) |
| Place on finger down | `aScrollPlacesNothing` |
| "Place on a tile" action removed | `talkBackCanPlaceAndRemove` |
| "Place" always enabled | taken-tile test |
| Width and height setters swapped | steppers and menu |
| Clear without asking | `clearLayoutAsksFirst` |
| Dialog state not keyed on the farm | `aFarmSwitchClosesAnOpenDialog` |
| Drawn before loaded | `anUnreadLayoutIsNotDrawnAsEmpty` |
| Summary shown while counting | `whileCounting…` |
| Gate always open | free-player test, locked golden |
| Paywall opener kept after dispose | `aHiddenScreensHolderKeepsNoNavigator` |
| A check-off noted on save | `editsNeverCheckOff` |
| Model writer made cancellable | `leavingAtOnceLosesNothing` |
| Bar title without the farm name | titled test, four goldens |
| Protected outline solid | goldens |
| `detectTapGestures`-style tap | `aSidewaysSwipePlacesNothing`, `aTwoFingerGesturePlacesNothing` |
| Second-finger rule removed | `aTwoFingerGesturePlacesNothing` |
| Slop of zero | `aTapThatWobblesStillPlaces` |
| Either `isCounting` line removed | `aLargeLayoutIsCountedOffThreadAndAStaleCountIsDropped` |
| No compact outlined mark | small-tile letter test, goldens |
| Click label back to the hint | `oneGridNodePlusOneRowPerItem` |
| Column and row reset on open | `talkBackCanPlaceAndRemove` |

Close-out fixes from the reviews:

- `aCancelledGesturePlacesNothing`: a gesture the system cancels places nothing. Seen failing with the grid taking any lifted pointer as a tap, consumed or not.
- The `PlanGridGlyph` comment now says the protected outlines are drawn from `PlanGridCell.protected`, not from the glyph list.
- `farmPlaceholder` (no callers) is removed from `ui/farm/FarmNavGraph.kt`.
- The tool menu names its value in the title only, so TalkBack says it once. `theToolMenuSaysItsValueOnce`, seen failing with the state put back.
