# ASV-468: Build the animal page and the animal editor

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-467 (`AnimalsRoutes.kt`), ASV-471 (the building page "Lives in" opens) |

**Parity row:** `docs/parity/MATRIX.md` → Animals + chores
**iOS reference (at `034ccf35`):** `Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalsFeature.swift:124-154` (`makeDetail(animalID:)` from search, `makeDetail(entry:)`, `makeEditor(entryID:)`; the detail pops on remove, the editor pops on save); `AnimalsViews.swift:153-198` (page: title = the entry's name or the type's, "Lives in", facts, "Products" plank with four quality lines per product, the "Artisan" toggle, the Rancher note, "Edit" / "Remove animal" for an entry), `:216-253` (editor: Type menu, "Name (optional)" field, stepper "How many: N" while the name is blank, "Add" / "Save"); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:782-786` (`showBuilding` pushes the Buildings page of the building, falling back to the Buildings list), `:2174-2179` (an `animal` search result opens the type's page; an unknown id falls back to Animals); tests `AnimalsScreenTests.swift:29` (page and form half), `:128` `testTheRenderedDetailShowsTheBuildingTheProductsAndTheArtisanToggle`, `:155` `testWithoutShowBuildingTheBuildingIsPlainText`, `:166` `testTheRenderedFormSavesAndItsControlsAreAtLeast44pt`; `Packages/AppShell/Tests/AppShellTests/BuildingsWiringTests.swift:93` `testAnimalsBuildingLinkPushesTheBuildingsDetail`.

## Scope

- `ui/animals/AnimalPageScreen.kt` (new): over ASV-466's `AnimalDetailModel`; "Lives in" pushes the Buildings page of `building:<buildingId>` on the same tab (`BuildingsRoutes` builder from S6a-ASV-400; the real page is ASV-471); a product row opens its item; Artisan through `launchEdit`; "Edit" pushes the editor; "Remove animal" removes the entry and goes back once (`rememberToggleThenGoBack`-style single action: a second tap during the exit fade does nothing, A12's lesson). No Report button (not a `ReportableScreen` on iOS).
- `ui/animals/AnimalEditorScreen.kt` (new): the form; field text, type and count are `rememberSaveable`; Save writes through the model and goes back once; controls at least 44 dp tall.
- `ui/animals/AnimalsRoutes.kt`: `animal/{typeId}` (every tab, own per-entry source, A18), `animals/entry/{entryId}` and `animals/edit/{uuid}` (`new` = add) render these; an unknown `animal/{typeId}` (a search result) falls back to the Animals root (today's chores), drawn in place on that route (iOS `AppShellCoordinator.swift:2174-2179`); an unknown `animals/entry/{entryId}` (an entry removed on another tab) shows the same root, as the root is every-tab (S6a README decision 3).

## Out of scope

- The Buildings page (ASV-471). The switcher (ASV-481).

**Files:** new `ui/animals/{AnimalPageScreen,AnimalEditorScreen}.kt`, `ui/animals/AnimalsRoutes.kt`; tests `test/…/ui/animals/{AnimalPageScreenTest,AnimalsScreenshotTest}.kt`; goldens `animal_page_chicken_light.png`, `animal_page_entry_light.png`, `animal_editor_light.png`. About 450 lines.

## Acceptance criteria

- [ ] `AnimalPageScreenTest` (`RoomTestDb`): `theRenderedPageShowsTheBuildingTheProductsAndTheArtisanToggle` (White Chicken, `white-chicken`: "Lives in: Coop", Egg rows for four qualities, Mayonnaise as best use; Artisan on raises it); `theBuildingLinkPushesTheBuildingsPage` (route `tab/Farm/upgrade/building:coop`, the builder S6a-ASV-400 defined; ports `testAnimalsBuildingLinkPushesTheBuildingsDetail`); `aPetHasNoProductsOrBuilding`; `anAnimalSearchResultOpensItsPageOnTheSearchedTab` (Explore, `animal:white-chicken`); `anUnknownAnimalIdShowsTheAnimalsRoot` (`animal/no-such-animal` on Explore draws the chores root).
- [ ] Same test: `theRenderedFormSavesAndItsControlsAreAtLeast44dp` (add a named Hen → back on My animals with the row; edit renames in place); `removeGoesBackOnceAndASecondTapDoesNothing`.
- [ ] Goldens above, exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Lives in" is always a link on Android (iOS draws plain text only when `showBuilding` is nil, which the app never passes). | `AppShellCoordinator.swift:782-786` always supplies it; ASV-471 is a dependency. |

## Close-out

(Implementer fills.)
