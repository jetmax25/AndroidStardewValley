# ASV-213: Show the Joja checklist on the Community Center screen for a Joja-route farm

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-203, ASV-212 (file order in the CC screens lane; needs ASV-211) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterListViewController.swift:30-40` (SVG-207 decisions: the Joja checklist is this screen in another state; no shopping row), `:69-82, 131-150` (Joja menu, header with "Search projects", no season pills), `:317-356` (`jojaCell`: box, name, cost and what it unlocks; row and box both check; `toggleJoja`); `CommunityCenterJoja.swift:95-104` (plank, details).

## Scope

- `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`: when ASV-203's `isActive(farm)`, the same screen draws the Joja state: header "Search projects" with its own Sort & filter (`communityCenter.joja`), no pills, no shopping row, no Remixed line; a `StardewPlankForm.Columns("Gold still needed", trailing = the sum)` plank (iOS `.columns(goldTitle, trailing:)`, `CommunityCenterJoja.swift:96-98`; `StardewPlank.kt:58`); one row per project (checkbox, name, `details`); row and box both toggle. Switching the route (Farm Settings) redraws the other state; neither side's check-offs change.
- `…/ui/checklists/communitycenter/JojaChecklist.kt` (new): the Joja section composable.

Files: `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`, `…/ui/checklists/communitycenter/JojaChecklist.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `test/…/ui/checklists/communitycenter/JojaChecklistTest.kt`, `CommunityCenterScreenshotTest.kt`, goldens `cc_joja_*`.

## Out of scope

- The route switch itself (Farm Settings, S6; the test sets it through `FarmStore.updateContext`).

## Acceptance criteria

- [ ] `JojaChecklistTest`: a Joja farm's Community Center row opens the Joja state with 6 rows, membership first, and "140,000g"; ticking Bridge Repair stores `joja` / `joja-bridge` and shows "115,000g"; switching the farm back to the Community Center route shows the bundles with their earlier checks intact.
- [ ] Goldens `cc_joja_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
