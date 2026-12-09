# ASV-467: Build the Animals root (today's chores) and My animals

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-466, S6a-ASV-400 (`ui/animals/AnimalsRoutes.kt` placeholders) |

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

- [x] `AnimalsScreenTest` (`RoomTestDb`): `theAnimalsHubRowOpensTodaysChores` (`ShellNavigator.currentRoute()` = `tab/Farm/animals`); `theRenderedRootComposesItsPartsAndTheyAct` (with a seeded Hen: "Pet Hen", "Collect Egg from Hen"; ticking both reads "All chores done today"; Mark all petted ticks every pet; Kept inside adds "Feed Hen" in Summer); `theRenderedRosterComposesItsPartsAndItsRowsAct` (Add animal pushes the editor route; a row pushes `animals/entry/<id>`; Remove animal removes the row); `aChoreIsACompletionAndKeptInsideIsNot`.
- [x] Same test: Back from My animals keeps the chores list's search and scroll (A13, ASV-332).
- [x] Goldens above, exact on Linux (sprites at tie-free sizes).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `animals` (the chores, the start) and `animals/roster` sit in a nested graph `tab/<key>/animalsGroup`; its entry holds one `AnimalsSourceHolder`, which builds the `AnimalsBook`, the `AnimalChoresModel` and the `AnimalRosterModel` once, all on its `viewModelScope`. `animal/{typeId}`, `animals/entry/{uuid}` and `animals/edit/{uuid}` stay Coming soon placeholders beside the group. | A14, LANES rule 3, the ASV-465/466 review notes (one holder owning both models and the scope; the models re-key per farm id themselves). Beside the group, as Machines' `machine/{id}` and Buildings' `upgrade/{rowId}`: a page inside it would open an Animals group under every search result. ASV-468 decides where its three routes go. |
| The lists are `StardewListScreen` with the models' own sections and empty state, not `StardewTrackerList` (the ticket's Scope names it). | `StardewTrackerList` computes its own sections, plank and empty state from `TrackerRow`s; ASV-465/466's models already return iOS's sections, counts and `emptyState`, and the chores draw a card and a switch between the rows. `MachineListScreen` set the pattern. The saved list ids and placeholders are the models'. |
| An empty state (all chores done and hidden; a search with no match) replaces every row, "My animals" and "Add animal" included. "Add animal" is first during a search that has matches. | iOS `StardewListScreen.swift:52-56` draws the empty state in place of `rows`; `AnimalsViews.swift:113-134` is the order inside `rows`. Android's `StardewListScreen` does the same. |
| The openers (`openRoster`; `openEntry`, `openEditor`) are remembered lambdas set in `DisposableEffect(model, …)` and cleared in its `onDispose` only if the model still holds this screen's lambda (`===`). | The Buildings fix (review of #270), plus one case Buildings cannot meet: My animals can be opened again while the popped one still fades out, both over the one model; an unconditional clear by the old one would leave the new one's "Add animal" dead. `aRosterLeavingNeverDropsTheOpenersOfTheOneDrawnAfterIt` fails without the check. |
| Each list holds its search field in `rememberSaveable`, hands it to the model only when it changes, and draws its header alone until the model's state carries that search once (`rememberCaughtUp`), then latches. | A13 (Back keeps the search and scroll); the group's model outlives a roster entry, so a roster opened again must not draw the last visit's results (Machines' `caughtUp`, `MachineListScreen.kt`). The rows then arrive in one step, which `StardewListScrollState` needs to restore the scroll. |
| "Remove animal" on a row: the long press opens `StardewTileMenu` with the one item; the row's tap and long press are one `combinedClickable` on the row's modifier and `StardewRow` gets no `onOpen`; the TalkBack action goes through `StardewRow`'s `actions`. | iOS `.contextMenu` and `accessibilityAction(named:)`. `StardewRow`'s own `clickable` would consume the press before a long press is seen; `StardewTileMenu` is the app's existing long-press menu (no Material menu, D3). No confirmation, as iOS. |
| The planks are inset `space.s` like the rows. | iOS pads the whole `VStack` by `AnimalsMetric.rowInset` (`AnimalsViews.swift:82, 134`), planks included. |
| No bottom spacer for iOS's `assistantBubbleClearance`. | Android has no assistant bubble (as ASV-463, ASV-471). |
| The kept-inside switch passes its new checked value to `setKeptInside`; a `toggle` answering null is ignored; every edit runs through `launchEdit`. | ASV-465 review notes; A13. |
| Nothing reads a player: no `ChecklistPlayer`, no `environment.viewedPlayer`. | The three domains are shared and the models take no player (A20; ASV-465/466 KDoc). The bar has no co-op item until ASV-481. |
| `testTheRootIsTitledAnimalsAndPushesTheRosterTheDetailAndTheForm` is ported as `theRootIsTitledAnimalsAndPushesTheRosterTheEntryAndTheForm` up to the routes pushed (`animals/edit/new`, `animals/entry/<id>`); the form's save, the page's title, Edit and Remove are ASV-468's. `aChoreIsACompletionAndKeptInsideIsNot` leaves Artisan to ASV-468. | Ticket ("root and roster half", "chores and kept-inside half"). "A check-off" is asserted as the completion flag written, an edit as a text (Android has no ad hook, as ASV-471). |
| Tests beyond the AC: `addAnimalComesFirstThenTheMessageThenTheSections`, `theChoresDrawInOrderAndTheirEmptyRowShowsTheCompleted`, `whileItLoadsOnlyTheHeaderDraws`, `aRosterOpenedAgainStartsWithAnEmptySearch`, `aRosterOpenedAgainNeverDrawsTheLastSearchsRows`, and the holder tests `theGroupsSourceLivesInTheGroupsEntryAndPopAndReturnKeepsItsModels`, `theOpenersAreDroppedOnceTheListLeaves`, `theEntryIsLookedUpOncePerScreenAndTheScreensShareTheGroupsHolder`, `aRosterLeavingNeverDropsTheOpenersOfTheOneDrawnAfterIt`. | Orchestrator notes (draw order, header-only, holder regression tests); each is the test a mutation below fails. |
| A test's own write that takes the animals lock first waits (polled) for the lock to be free (`edit { }`). | Under Robolectric the test thread is the main thread, where a screen's edit resumes: blocking it while that edit holds `AnimalRosterStore.lockFor` never ends (seen once while writing the tests). |

## Close-out

- Tests: `AnimalsScreenTest` 15, `AnimalsScreenshotTest` 4, all pass; goldens recorded with `./gradlew recordRoborazziDebug --tests '*ui.animals.AnimalsScreenshotTest'` (only the four named files appeared; each looked at).
- Validate command run locally on `origin/master` `732c3441`, each with `--no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug --stacktrace` BUILD SUCCESSFUL (7 m 51 s; 3149 tests, 0 failed); `./gradlew performanceTest --stacktrace` BUILD SUCCESSFUL (20 s); `python3 tools/check_reference_data.py` ("Reference data ok"), `python3 scripts/check_item_images.py` ("missing 0"), `python3 tools/sync_ios_content.py --check` (79 files match), `python3 tools/build_v4_id_map.py --check` (up to date) all exit 0.
- `@After` polls `AnimalRosterStore.lockFor(farmId).isLocked` through `compose.waitUntil` (no blocking `withLock` on the main thread); every `runBlocking` is under `withTimeout`; no test closes the database (A15, `RoomTestDb`); every wait holds the condition asserted after it.
- Mutations (each applied, `AnimalsScreenTest` run, failed, reverted):
  - header-only gate removed (`state?.takeIf { it.isLoaded }` → `state`, both lists): `whileItLoadsOnlyTheHeaderDraws` FAILED ("My animals drew while loading").
  - "Add animal" hidden during a search (`if (shown.search.isEmpty()) item(…)`): `addAnimalComesFirstThenTheMessageThenTheSections` and `theEntryIsLookedUpOncePerScreenAndTheScreensShareTheGroupsHolder` FAILED.
  - the roster model built in the screen, not the holder (`remember(s) { AnimalRosterModel(…, rememberCoroutineScope()) }`): `theGroupsSourceLivesInTheGroupsEntryAndPopAndReturnKeepsItsModels`, `theEntryIsLookedUpOncePerScreenAndTheScreensShareTheGroupsHolder`, `theOpenersAreDroppedOnceTheListLeaves`, `aRosterOpenedAgainStartsWithAnEmptySearch`, `aRosterLeavingNeverDropsTheOpenersOfTheOneDrawnAfterIt` and `theRootIsTitledAnimalsAndPushesTheRosterTheEntryAndTheForm` FAILED.
  - `onDispose` clear removed (both screens): `theOpenersAreDroppedOnceTheListLeaves` and `aRosterLeavingNeverDropsTheOpenersOfTheOneDrawnAfterIt` FAILED.
  - openers cleared whoever set them (the `===` check removed): `aRosterLeavingNeverDropsTheOpenersOfTheOneDrawnAfterIt` FAILED.
  - the caught-up gate removed (`val shown = state`): `aRosterOpenedAgainNeverDrawsTheLastSearchsRows` FAILED (it survived the first run; the test was added for it).
  - the switch always writes on (`setKeptInside(true)`): `theRenderedRootComposesItsPartsAndTheyAct` FAILED.
  - the screens never read the group's entry (`owner = local`): ten tests FAILED, `theGroupsSourceLivesInTheGroupsEntryAndPopAndReturnKeepsItsModels` among them.
- Outside the ticket's Files: none.
- Notes for ASV-468:
  - `rememberAnimalsSource(deps, tab)` gives the group's holder; `source.value` is null while `AnimalsBook.load` runs, then `AnimalsSource(book, chores, roster)`. A page or the editor pushed over My animals finds the group's entry (`deps.backStackEntry(AnimalsRoutes.group(tab))`) and shares it; pushed with no group on the stack (search's `animal/{typeId}`) it gets a holder in its own entry (A18), which then builds both list models it does not need: give the page its own small holder for the book (as `MachinePageHolder`) or make the models lazy in `AnimalsSource` (as `BuildingsSource.list`).
  - The three placeholders are registered beside the group in `animalsDestinations`; swap each `farmPlaceholder` for its screen. `animal/{typeId}` for an unknown id draws the Animals root in place (iOS `openSearchResult`): `AnimalChoresScreen` there must keep its holder in its own entry when a group is already open beneath (Buildings' `shareGroup = false`), since the group's chores model carries the root's `openRoster`; `rememberAnimalsSource` has no such switch yet.
  - The roster's `openEntry` pushes `AnimalsRoutes.entry(tab, id)` without checking the id; iOS `makeRoster` pushes nothing when `store.entry(id)` or `makeDetail` is nil (`AnimalsFeature.swift:111-115`). The entry page should fall back (or the opener check `book.resolve`) once the page exists.
  - The editor's save calls `AnimalRosterModel.add` / `update` (suspend: `launchEdit`, or `rememberToggleThenGoBack` for the pop, A12) on the group's roster model; the roster and the chores follow the store, so nothing is refreshed by hand.
  - Tests: the main thread is the test thread; before a blocking write that takes `AnimalRosterStore.lockFor`, wait for the lock (`AnimalsScreenTest.edit`). A `ModalBottomSheet` is not closed by `onBackPressedDispatcher` under Robolectric (Back pops the screen beneath).
  - `rememberCaughtUp` and `rememberAnimalsLayout` (`AnimalChoresScreen.kt`) are internal to `ui/animals` for reuse.
