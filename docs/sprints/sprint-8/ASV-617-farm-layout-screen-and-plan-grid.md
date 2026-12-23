# ASV-617: Build the Farm Layout screen and its tile grid

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-612, ASV-615 |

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

- [ ] `StardewPlanGridTest` ports all 6 iOS cases (the contrast case in `StardewContrastTests` for the two new colours is ported as `planColoursContrast`, 3:1).
- [ ] `FarmLayoutScreenTest.tappingATilePlacesAndTappingAgainRemoves` through real pointer input, including a corner tile (fails if touch mapping is wrong); `aScrollPlacesNothing`; `oneGridNodePlusOneRowPerItem` (under 40 semantics nodes); `talkBackCanPlaceAndRemove`; `freePlayerSeesTheLockAndUnlockOpensThePaywall`; `editsNeverCheckOff`.
- [ ] Goldens committed: empty 15×15; mixed layout with all five tools and an overlapped tile; 30×30; locked; 200% font.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Place on a tile" TalkBack action and dialog. | iOS lets VoiceOver touch the grid directly; Android has no equivalent (D5). |
| Lettered squares replace SF Symbol marks. | No SF Symbols; shapes and letters stay distinct without colour. |

## Close-out

(Implementer fills: commit, test counts, deviations, follow-ups added to BACKLOG.)
