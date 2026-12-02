# ASV-213: Show the Joja checklist on the Community Center screen for a Joja-route farm

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-203, ASV-212 (file order in the CC screens lane; needs ASV-211) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterListViewController.swift:30-40` (SVG-207 decisions: the Joja checklist is this screen in another state; no shopping row), `:69-82, 131-150` (Joja menu, header with "Search projects", no season pills), `:317-356` (`jojaCell`: box, name, cost and what it unlocks; row and box both check; `toggleJoja`); `CommunityCenterJoja.swift:95-104` (plank, details).

## Scope

- `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`: when ASV-203's `isActive(farm)`, the same screen draws the Joja state: header "Search projects" with its own Sort & filter (`communityCenter.joja`), no pills, no shopping row, no Remixed line; a `StardewPlankForm.Columns("Gold still needed", trailing = the sum)` plank (iOS `.columns(goldTitle, trailing:)`, `CommunityCenterJoja.swift:96-98`; `StardewPlank.kt:58`); one row per project (checkbox, name, `details`); row and box both toggle. Switching the route (Farm Settings) redraws the other state; neither side's check-offs change.
- `…/ui/checklists/communitycenter/JojaChecklist.kt` (new): the Joja section composable.

Files: `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`, `…/ui/checklists/communitycenter/JojaChecklist.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `test/…/ui/checklists/communitycenter/JojaChecklistTest.kt`, `CommunityCenterScreenshotTest.kt`, goldens `cc_joja_*`.

## Out of scope

- The route switch itself (Farm Settings, S6; the test sets it through `FarmStore.updateContext`).

## Acceptance criteria

- [x] `JojaChecklistTest`: a Joja farm's Community Center row opens the Joja state with 6 rows, membership first, and "140,000g"; ticking Bridge Repair stores `joja` / `joja-bridge` and shows "115,000g"; switching the farm back to the Community Center route shows the bundles with their earlier checks intact.
- [x] Goldens `cc_joja_{light,dark}`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `JojaChecklist` draws the whole screen (bar, header, plank, rows) and `CommunityCenterScreen` picks it or `CommunityCenterList` by `CommunityCenterJoja.isActive`; the bundle list is unchanged. | iOS SVG-207 makes Joja "this screen in another state"; keeping `CommunityCenterList` untouched keeps ASV-211/214's code and goldens stable. |
| The rooms load is skipped (and its `produceState` keyed on the route) while the farm is on Joja; the Joja snapshot loads only while it is. | Neither state reads the other's data; a route switch restarts the right load, so the other state redraws. |
| The search text and sheet state live in each state's own `rememberSaveable`, so a route switch drops the search. | iOS `repaint` clears the search when the screen switches lists ("a search typed for one is not the other's"). |
| Under a search that leaves no row the screen draws "No matches" itself (clears the search); otherwise `JojaSnapshot.emptyState` (All done shows completed again). | iOS `repaint` (`.noMatches` while searching) and `selectJoja`; ASV-203 review note. |
| The plank is drawn as a sticky header whenever the snapshot is loaded, also over an empty-state row. | iOS `numberOfSections` is 1 with the plank as its header in every Joja state. |
| No route file change: the Joja state is on the existing hub route. | `CommunityCenterRoutes.kt` is shared with ASV-214; nothing new to register. |
| Test window `w411dp-h40000dp`, as `CommunityCenterScreenTest`, so every bundle row is composed after switching back. | The lazy list only composes visible rows. |

## Close-out

- `CommunityCenterScreen.kt`: reads the farm's route; on Joja draws `JojaChecklist` with `CommunityCenterJoja.snapshot` and writes through `launchEdit { joja.toggle }`.
- `JojaChecklist.kt` (new): bar + farm line, `StardewListHeader` ("Search projects", Sort & filter saved as `communityCenter.joja`, no pills), sticky `StardewPlankForm.Columns("Gold still needed", sum)` plank, one `StardewRow` per project (box, name, `details` subtitle, `InPlace`; row and box both toggle), empty-state row.
- `CommunityCenterStrings.kt`: `JOJA_SEARCH_PLACEHOLDER`.
- Tests: `JojaChecklistTest` (7 tests: the criterion from the hub, order and details, box on/off, search narrows, no matches clears, all done shows completed, farm line); `CommunityCenterScreenshotTest` `joja_light` / `joja_dark` → goldens `cc_joja_light.png`, `cc_joja_dark.png` (Bridge Repair checked, 115,000g).
- No files outside the Files line.
