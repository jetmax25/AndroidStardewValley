# ASV-203: Port the Joja route checklist model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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

- [x] `CommunityCenterJojaTest` (Robolectric, in-memory Room, real tables): 6 rows; in-game order `joja-membership, joja-minecarts, joja-panning, joja-bridge, joja-greenhouse, joja-bus` (computed from `goldCost` in the test, checked against this list); a new farm needs "140,000g"; checking `joja-bridge` stores `joja` / `joja-bridge` and the sum drops by its `goldCost`; Hide completed and search do not change the sum; `isActive` is false on a Community Center route.
- [x] Ports `CommunityCenterJojaTests` cases that test the view model (named in Close-out).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pure `JojaSnapshot` (rows, `goldStillNeeded`, `plank`, `emptyState`) plus a thin `CommunityCenterJoja` over `FarmStore` (`snapshot`/`rows`/`goldStillNeeded` Flows, suspend `toggle`), as `MuseumSnapshot`/`MuseumModel`. | Same shape as the merged Museum model; the snapshot is what iOS's view model reads its store into, so fixture cases run without Room. |
| `isActive(farm)` reads the route from the `StoredFarm` passed in; no "no store" case. | Android always has the store; callers re-subscribe over `FarmStore.currentFarm` (same settings-snapshot rule as `CommunityCenterRooms`). |
| `toggle` is `FarmStore.toggleCompleted` alone, no lock. | `TrackerProgressDao.writeSlots` already reads and writes in one Room transaction; nothing else is written. |
| `emptyState` is null while a search is up, as iOS (`guard !search.isActive`); the screen draws its own no-results row (ASV-213). | Literal port of iOS `emptyState`. |
| `gold()` uses `NumberFormat.getIntegerInstance(Locale.US)`, as `QuestsStrings.gold`. | "140,000g" in any locale (asserted under German and French defaults). |
| `JojaProjectRow.kind` stays the raw string with `isMembership`. | Only "membership" changes behaviour; an unknown kind sorts as a development instead of dropping the row. |

## Close-out

- Files: `…/checklists/communitycenter/CommunityCenterJoja.kt` (new: `JojaProjectRow`, `GuideData.jojaProjects()`, `JojaRow`, `JojaSnapshot`, `CommunityCenterJoja` with `isActive`, `snapshot`, `rows`, `goldStillNeeded`, `toggle`, and `LIST_ID` `communityCenter.joja`, `SEARCH_PLACEHOLDER`, `GOLD_TITLE`, `key`, `details`, `gold`, `menu`); `test/…/checklists/communitycenter/CommunityCenterJojaTest.kt` (15 tests, all pass). No edit to `GuideData.kt`, `Rows.kt`, `TrackerDomains` or any persisted key.
- Keys: domain `joja` (ASV-008), entity = `JojaProjects.json` id, player `""` (shared). `theV4MigrationWritesTheKeysThisModelReads` checks the Sprint 1 `v4_id_map.json` writes exactly `joja-minecarts/panning/bridge/greenhouse/bus` under `joja` (v4 had no membership), all ids this model reads.
- Ported iOS cases (`CommunityCenterJojaTests`): `testTheChecklistIsActiveOnlyOnTheJojaRoute` (less the no-store half), `testTheRowsAndGoldStillNeeded`, `testHideCompletedAndSort`, `testTheMembershipLeadsTheInGameOrderWhateverItCosts`, `testChecksPersistPerFarm`, `testTheSavedKeysAreTheFrozenLiterals`, `testJojaDisplayOptionsAreItsOwnEntry` (menu half).
- Not ported (screen, ASV-213): `testOnTheJojaRouteTheScreenIsTheChecklistAndItsBoxesAct`, `testSVG537OnARegularWidthTheJojaRowsStandInColumnsAndTheirBoxesAct`, `testSwitchingTheRouteBothWaysClearsNeitherSide`, `testASearchIsNotCarriedAcrossTheSwitchAndNoMatchIsNoMatches`.
- Validate command green: `BUILD SUCCESSFUL`, `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`. (First run failed only `SearchKeystrokePerformanceTest`, a known local flake not touched here; the re-run passed.)
- Follow-ups: "Gold still needed" / "Search projects" to string resources with S9 languages (D9).
