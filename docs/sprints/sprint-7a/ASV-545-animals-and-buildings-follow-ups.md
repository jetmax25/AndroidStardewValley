# ASV-545: Animals and buildings follow-ups: stale KDocs, the A12 caller list, the upgrade planner's screen rules and the animals screen checks (BACKLOG 14.3.2, 14.3.3, 14.3.5, 14.3.6, 14.3.8, 14.9.1)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 14.3.2, 14.3.3 (all but `test/…/ui/crops/HarvestCalculatorScreenTest.kt:363`, which ASV-539 fixes with that file), 14.3.5 (its `ui/buildings/BuildingsRoutes.kt:42` part only; the Perfection parts are ASV-536's), 14.3.6, 14.3.8, 14.9.1 (each deleted from the backlog by the sprint-7 plan once both owning tickets are planned).
**Parity row:** `docs/parity/MATRIX.md` → Animals + chores; Buildings, tools, renovations (fixes on ticked rows).
**iOS reference (at `034ccf35`):** none ported. The KDoc fixes name iOS's root-only `coopScoped` (`Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:798`, `coopScoped(.buildings, …)`, already cited at `ui/buildings/BuildingsRoutes.kt:45`); the tests pin Android's own screen rules (LANES rules 3, 5, 6; DECISIONS A12, A14).

## Scope

- **14.3.2** `…/buildings/BuildingsListModel.kt:62`: the `scope` parameter's KDoc says "The screen's own scope (A14)"; the list's model is built on the group holder's `viewModelScope` (`ui/buildings/BuildingsRoutes.kt:126`, `BuildingsListModel(reads, displayOptions, viewModelScope)`). Say so: the holder's scope, so the list's state outlives a push over it (A14).
- **14.3.5 (this part)** `…/ui/buildings/BuildingsRoutes.kt:36-46` (file KDoc): line `:42` lists Perfection among the pushes of the upgrade **page**; Perfection pushes the Buildings **list** (`ui/perfection/PerfectionScreen.kt:100`, `OBELISKS, GOLDEN_CLOCK -> BuildingsRoutes.buildings(ShellTab.Checklists)`). Move "Perfection" to the list's sentence (the list pushed on the Checklists tab by Perfection's Obelisks and Golden Clock rows, ASV-473).
- **14.3.3** stale KDocs after ASV-481 and ASV-468:
  - `…/ui/animals/AnimalPageScreen.kt:75` and `:129` ("No co-op item until ASV-481"): none, by design: iOS mounts the switcher on roots only (`coopScoped` on the Animals root, as `AnimalChoresScreen.kt:84` says); the pages carry none.
  - `…/ui/animals/AnimalRosterScreen.kt:73` ("no co-op item (ASV-481): the roster is shared (A20)"): the reason is iOS's root-only `coopScoped` (My animals is a pushed page), not only A20.
  - `…/animals/AnimalEditorModel.kt:13` ("leaves the form ([onDone])") and `…/animals/AnimalDetailModel.kt:111` ("leaves the page ([onRemoved])"): the models no longer leave; the screens go back through `rememberToggleThenGoBack` (`ui/animals/AnimalEditorScreen.kt:108`, `ui/animals/AnimalPageScreen.kt:158`), and `onDone` / `onRemoved` (`AnimalEditorModel.kt:58`, `AnimalDetailModel.kt:142`) are kept for tests only: say so in both KDocs.
  - `test/…/ui/animals/AnimalsScreenTest.kt:328-331` (KDoc of `theRootIsTitledAnimalsAndPushesTheRosterTheEntryAndTheForm`: "both Coming soon until ASV-468"): the form and the entry are built; say the test asserts their routes.
- **14.9.1** `docs/parity/DECISIONS.md` A12 (`:48`): its caller list ("since sprint 6a the farm editor's Submit … and the to-do editor's Delete … also use it") lacks the animal editor's Save (`ui/animals/AnimalEditorScreen.kt:108`, ASV-466/468) and the entry page's "Remove animal" (`ui/animals/AnimalPageScreen.kt:158`, ASV-468): add both, with "caller list updated at the sprint-7a plan (ASV-545)".
- **14.3.6** upgrade planner tests, `test/…/ui/buildings/UpgradePlannerScreenTest.kt`:
  - the per-visit model scope: `UpgradePlannerScreen` builds its `UpgradePlannerModel` on the screen's `rememberCoroutineScope()` (`ui/buildings/UpgradePlannerScreen.kt:70-71`; KDoc `:60-61`, "The planner model is this visit's, on the screen's scope"), never on the holder's `viewModelScope`. Pin it: after the planner is opened and popped, the group holder's `viewModelScope` job has the same number of children as before it opened (only the holder's own source).
  - a screen-level LANES rule-6 test: the real screen (not `UpgradePlanner` with a hand-set state, as `whileItLoadsOnlyTheBarDraws`, `:414`, does) opened while `room.io` is blocked (a gate on Room's thread) draws the bar alone, never the empty text; after the gate opens, the content.
  - a material opened off the Farm tab: the planner opened on the Checklists tab (`openThePlanner(tab)`, `:172`) opens a material's item page on that tab (`tab/Checklists/item/<id>`, `ShellNavigator.currentRoute()`), as the Farm-tab case does (`:282-290`).
- **14.3.8** `test/…/ui/animals/AnimalsScreenTest.kt` hardening:
  - a tap test for the chores' "Nothing matches" state: a search that matches no chore shows the shared empty row, and its tap clears the search (`ui/animals/AnimalChoresScreen.kt:161-163`, `NoMatches` → `search = ""`), the rows coming back;
  - 44 dp checks (the `minimum` / `height` pattern of `AnimalPageScreenTest.kt:294`, `:375`) on the chores' "My animals" row, a chore row, a My animals entry row, and the rows of the chores' "Sort & filter" sheet (`AnimalChoresScreen.kt:229`);
  - `waitFor(entryRow(hen))` then `label(entryRow(hen))` (`:488-489`) waits for the node, not its label: wait until the label reads `"Henrietta, White Chicken · Coop"`.

## Out of scope

- `test/…/ui/crops/HarvestCalculatorScreenTest.kt:363` (ASV-539). Perfection's Buildings tests and KDoc (ASV-536). Any change to how the animals or buildings screens behave.

**Files:** `…/buildings/BuildingsListModel.kt` (KDoc), `…/ui/buildings/BuildingsRoutes.kt` (KDoc), `…/ui/animals/AnimalPageScreen.kt` (KDoc), `…/ui/animals/AnimalRosterScreen.kt` (KDoc), `…/animals/AnimalEditorModel.kt` (KDoc), `…/animals/AnimalDetailModel.kt` (KDoc), `docs/parity/DECISIONS.md` (A12 only); tests `test/…/ui/buildings/UpgradePlannerScreenTest.kt`, `test/…/ui/animals/AnimalsScreenTest.kt`. About 220 lines (KDoc about 20, tests about 200). No golden.

## Acceptance criteria

- [ ] `UpgradePlannerScreenTest.thePlannersModelLivesOnTheVisitsScope_notTheHolders`: the holder's `viewModelScope` job children count is the same before the planner opens and after it is popped; it fails when the model is built on `viewModelScope` (a local edit, recorded).
- [ ] `UpgradePlannerScreenTest.theRealScreenWhileRoomIsBlocked_drawsOnlyTheBar`: with Room's thread held by a gate, the bar shows and neither the content nor the empty text; after the gate opens, the planner's content.
- [ ] `UpgradePlannerScreenTest.aMaterialOnTheChecklistsTab_opensItsItemOnThatTab`: route `tab/Checklists/item/<material id>`, asserted with `ShellNavigator.currentRoute()`.
- [ ] `AnimalsScreenTest.theChoresNothingMatchesRow_clearsTheSearchOnTap`, `AnimalsScreenTest.theRowsAndTheChoresSheet_areAtLeast44DpTall`, and `theRenderedRosterComposesItsPartsAndItsRowsAct` waiting for the entry row's label itself; each new case shown to fail on a broken screen (an empty row whose tap does nothing; a row clipped to 40 dp; recorded).
- [ ] The KDoc fixes are in (`BuildingsListModel.kt:62`, `BuildingsRoutes.kt` file KDoc, `AnimalPageScreen.kt` ×2, `AnimalRosterScreen.kt`, `AnimalEditorModel.kt`, `AnimalDetailModel.kt`, the `AnimalsScreenTest` KDoc) and DECISIONS A12 names the two animal callers.
- [ ] No golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) 14.3.3's `HarvestCalculatorScreenTest.kt:363` KDoc goes with ASV-539, which edits that test file for 13.5.5. | One owner per file per stage (LANES rule 1). |
| (Plan) 14.3.5 is split: `BuildingsRoutes.kt`'s KDoc here, the Perfection KDoc and tests with ASV-536. | `ui/buildings/` is this ticket's; the `perfection/` files are ASV-536's (and the Island lane's in sprint 7b). |
| (Plan) The 44 dp rows are the chores' "My animals" row, a chore row, an entry row and the sheet's rows. | The #275 review named "three rows and the chores sheet"; these are the three row kinds the chores and My animals screens draw. |
| (Plan) Ports 0 iOS lines; logic layer (no golden). | Follow-up tests and comments. |

## Close-out

(Implementer fills.)
