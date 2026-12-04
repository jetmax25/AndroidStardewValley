# ASV-481: Put the player switcher on Crops, Machines, Animals and Buildings

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S6a-ASV-407 (switcher, badge, `CoopScreens.kt`), S6a-ASV-424 (`CropsRoutes.kt`), ASV-464 (`MachinesRoutes.kt`), ASV-468 (`AnimalsRoutes.kt`), ASV-472 (`BuildingsRoutes.kt`), ASV-496 (viewed-player helper) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift` (`CoopScreen` 15-91: `.buildings` 50 = `building`, `toolUpgrade`, `renovation`, `buildingPlan`; `.animals` 60 = `animals`, `animalRoster`, `animalChores`, `professionToggles`; `.machines` 61 = `machines`, `professionToggles`; `.crops` 62 = `plantings`, `professionToggles`; the comment above 60: these get the switcher because Artisan / Tiller are a player's own professions; `chrome` 83-87: the switcher when any source is per-player; `coopScoped` 133-152: chrome only when the farm has more than one player; the rebuild table 258-265); `AppShellCoordinator.swift:711` (`coopScoped(.crops, …)`), `745` (`.machines`), `768` (`.animals`), `798` (`.buildings`): each on the feature's **root** builder only, so pushed pages (crop page, harvest calculator, machine page, chain calculator, animal page, upgrade page, planner) carry no chrome; tests `AppShellTests/CoopChromeTests.swift` (`testEachScreenShowsItsChromeOnlyOnACoopFarm`, `testTheMountTableFollowsProgressScope`, `testEveryPerPlayerDomainAScreenReadsIsInItsSources`).

## Scope

- `ui/shell/CoopScreens.kt` (S6a-407's table): add or check the `crops`, `machines`, `animals`, `buildings` rows with iOS's sources above; each resolves to the switcher through `ProgressScope` (`professionToggles`, `toolUpgrade`, `renovation` are per-player in `farm/ProgressScope.kt`).
- The four root screens' bars (`StardewBarTitle`'s co-op slot from S6a-407): Crops list (`ui/crops/CropsRoutes.kt` / `CropsScreen.kt`), Machines root (`ui/machines/MachinesRoutes.kt` / `MachinesRootScreen.kt`), Animals root, today's chores (`ui/animals/AnimalsRoutes.kt` / `AnimalChoresScreen.kt`), Buildings list (`ui/buildings/BuildingsRoutes.kt` / `BuildingsListScreen.kt`). Shown only on a farm with more than one player; no chrome on the pushed pages, as iOS.
- The group holders in those four route files never read the shell's `StateFlow` (`LocalShellEnvironment.current.viewedPlayer`): their models read the viewed player per decision 9 of the sprint-6a README, through ASV-496's helper: the model reads the per-farm flow `coop.viewedPlayer(farmId)` (`distinctUntilChanged`), and each write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time; never `ShellEnvironment.viewedPlayer.value`, never a player captured when the source was built (the models do this already after ASV-496, 462, 466 and 470), so Artisan / Tiller (crops, machines, animals) and tool levels / renovations (buildings) read and write the viewed player and survive an activity recreation (#244); (rewritten at the sprint-6a close, review of #256) shared domains (`plantings`, `machines`, `animals*`, `building`, `buildingPlan`) still resolve to the host's rows through `ProgressScope.storedPlayerId`.

## Out of scope

- The switcher on sprint 2–5 screens (S6a-411, 412, 413). Any change to the models themselves: a model that does not read through ASV-496's helper (`ChecklistPlayer.viewedOn` / `forWrite`) is a gap in its own ticket, recorded here as an out-of-ticket edit if one line is needed (PROCESS "Edits outside the ticket"). (Rewritten at the sprint-6a close.)

**Files:** `ui/shell/CoopScreens.kt` (only if a row is missing); `ui/crops/CropsRoutes.kt`, `ui/crops/CropsScreen.kt`, `ui/machines/MachinesRoutes.kt`, `ui/machines/MachinesRootScreen.kt`, `ui/animals/AnimalsRoutes.kt`, `ui/animals/AnimalChoresScreen.kt`, `ui/buildings/BuildingsRoutes.kt`, `ui/buildings/BuildingsListScreen.kt`; new `test/…/ui/shell/SprintSixCoopChromeTest.kt`; `crops_coop_light`, `buildings_coop_light` goldens. About 300 lines.

## Acceptance criteria

- [ ] `SprintSixCoopChromeTest` (Robolectric, `RoomTestDb`): on a farm with two players, the four roots show the switcher and no "Shared" badge; on a single-player farm none shows; the crop page, harvest calculator, machine page, chain calculator, animal page, animal editor, upgrade page and planner show neither (iOS `testEachScreenShowsItsChromeOnlyOnACoopFarm` for these four rows).
- [ ] Same test, `theMountTableFollowsProgressScope` for the four rows (iOS `testTheMountTableFollowsProgressScope`): each row's chrome equals "any source is `PER_PLAYER`".
- [ ] Viewing farmhand B: turning Artisan on in the harvest calculator writes `professionToggles/artisan` under B's id and the host still reads off; ticking Pickaxe Copper on Buildings writes `toolUpgrade/pickaxe` under B; ticking a machine Owned writes the host's (shared) row; switching back to the host re-reads without rebuilding the source on a day change (a `Next day` during the test keeps the same source instance).
- [ ] Goldens `crops_coop_light`, `buildings_coop_light` (switcher in the bar) exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Root screens only, as iOS's `coopScoped` calls; pushed pages follow the viewed player through the shared source without chrome. | D1; S6a README decision 9 (flows re-read on a switch). |

## Close-out

(Implementer fills.)
