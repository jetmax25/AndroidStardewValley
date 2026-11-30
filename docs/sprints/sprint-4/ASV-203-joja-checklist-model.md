# ASV-203: Port the Joja route checklist model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterJoja.swift:1-131` (`joja` domain, `CommunityCenterJojaKeys.project`, `CommunityCenterJojaViewModel`: `listID`, `isActive`, `allRows`, `rank`, `rows`, `goldStillNeeded`, `plank`, `details`, `toggle`, `emptyState`, `apply`, `gold`); tests `CommunityCenterJojaTests.swift`.

## Scope

- `…/checklists/communitycenter/CommunityCenterJoja.kt` (new):
  - `JojaProjectRow` (`id`, `name`, `kind`, `goldCost`, `unlockText`, `replacesRoom`) read with `GuideData.typedTable("JojaProjects", …)` (no edit to `GuideData.kt` / `Rows.kt`).
  - `isActive(farm)`: the farm's route is Joja (`FarmContext.route`).
  - `rows(farm, search, options)`: every project with its check from `joja` (entity = the project's `JojaProjects.json` id, ASV-008); in-game order = the membership first, then by gold cost; A–Z by name; search by name; Hide completed drops checked rows.
  - `goldStillNeeded`: Σ `goldCost` of every unchecked project, whatever the search or Hide completed show; `plank` = "Gold still needed" with the sum written "140,000g" in any locale; `details(project)` = cost then unlock text.
  - `toggle(farm, project)`: `FarmStore.toggleCompleted(TrackerDomains.JOJA, project.id)`.
  - Menu: `ListDisplayOptionsMenu.saved("communityCenter.joja", …)`, standard Sort and Completed sections, no extras; placeholder "Search projects".

Files: `…/checklists/communitycenter/CommunityCenterJoja.kt`, `test/…/checklists/communitycenter/CommunityCenterJojaTest.kt`.

## Out of scope

- The screen state (ASV-213). Setting the route (Farm Settings, S6).

## Acceptance criteria

- [ ] `CommunityCenterJojaTest` (Robolectric, in-memory Room, real tables): 6 rows; in-game order `joja-membership, joja-minecarts, joja-panning, joja-bridge, joja-greenhouse, joja-bus` (computed from `goldCost` in the test, checked against this list); a new farm needs "140,000g"; checking `joja-bridge` stores `joja` / `joja-bridge` and the sum drops by its `goldCost`; Hide completed and search do not change the sum; `isActive` is false on a Community Center route.
- [ ] Ports `CommunityCenterJojaTests` cases that test the view model (named in Close-out).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
