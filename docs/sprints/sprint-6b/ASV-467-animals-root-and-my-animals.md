# ASV-467: Build the Animals root (today's chores) and My animals

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-466, S6a-ASV-400 (`ui/animals/AnimalsRoutes.kt` placeholders) |

**Parity row:** `docs/parity/MATRIX.md` → Animals + chores
**iOS reference (at `034ccf35`):** `Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalsFeature.swift:95-121` (root = today's chores, bar "Animals"; `makeRoster`), `:146-154` (the editor pops on save); `AnimalsViews.swift:43-83` (chores: "My animals" row, a card with the count and "Mark all petted", the "Animals kept inside" toggle, then planks of tick rows), `:86-135` (My animals: "Add animal" row, rows, a context / accessibility action "Remove animal"); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:260` (hub row "Animals", icon `Egg`), `:767-788` (`makeAnimalsScreen`, `animalsDeps`); tests `AnimalsScreenTests.swift:29` `testTheRootIsTitledAnimalsAndPushesTheRosterTheDetailAndTheForm` (root and roster half), `:57` `testTheRenderedRootComposesItsPartsAndTheyAct`, `:100` `testTheRenderedRosterComposesItsPartsAndItsRowsAct`; `AnimalsWiringTests.swift:57` `testTheAnimalsHubRowOpensTodaysChores`, `:73` `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot` (chores and kept-inside half).

## Scope

- `ui/animals/AnimalChoresScreen.kt` (new): bar "Animals" + the shell's farm line; the iOS layout over ASV-465's `AnimalChoresModel` (`StardewTrackerList`, list id `animals.chores`, search "Search chores"); ticks, Mark all petted and Kept inside through `launchEdit`; header-only while loading (LANES rule 6).
- `ui/animals/AnimalRosterScreen.kt` (new): "My animals" over ASV-466's `AnimalRosterModel` (no Show-completed in the sheet), "Add animal" pushes `animals/edit/new`, a row pushes `animals/entry/{entryId}`, "Remove animal" as a long-press menu item and a TalkBack custom action (no confirmation, as iOS).
- `ui/animals/AnimalsRoutes.kt` (S6a-ASV-400's file): `animals` and `animals/roster` render these; the chores and roster share one source through a remembered group holder keyed on the farm id (A14, LANES rule 3). `animals/edit/new`, `animals/entry/{id}` and `animal/{typeId}` stay S6a's placeholders until ASV-468.

## Out of scope

- The page and the editor screens (ASV-468, same route file, after this). The switcher (ASV-481).

**Files:** new `ui/animals/{AnimalChoresScreen,AnimalRosterScreen}.kt`, `ui/animals/AnimalsRoutes.kt`; tests `test/…/ui/animals/{AnimalsScreenTest,AnimalsScreenshotTest}.kt`; goldens `animals_chores_{light,dark}.png`, `animals_chores_empty_light.png`, `animals_roster_light.png`. About 500 lines.

## Acceptance criteria

- [ ] `AnimalsScreenTest` (`RoomTestDb`): `theAnimalsHubRowOpensTodaysChores` (`ShellNavigator.currentRoute()` = `tab/Farm/animals`); `theRenderedRootComposesItsPartsAndTheyAct` (with a seeded Hen: "Pet Hen", "Collect Egg from Hen"; ticking both reads "All chores done today"; Mark all petted ticks every pet; Kept inside adds "Feed Hen" in Summer); `theRenderedRosterComposesItsPartsAndItsRowsAct` (Add animal pushes the editor route; a row pushes `animals/entry/<id>`; Remove animal removes the row); `aChoreIsACompletionAndKeptInsideIsNot`.
- [ ] Same test: Back from My animals keeps the chores list's search and scroll (A13, ASV-332).
- [ ] Goldens above, exact on Linux (sprites at tie-free sizes).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
