# ASV-611: Read goal requirements from the trackers and build the Goal Planner screen model

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#393) | logic | ASV-610, ASV-603 (`farm/FarmStore.kt`: `completedMilestone`) |

**Parity row:** `docs/parity/MATRIX.md` → Goal planner

**iOS reference (at `034ccf35`):**
- `Packages/AppShell/Sources/AppShell/AppShellGoalPlanner.swift` (321 lines): stored goals 34-44, add/change/remove 68-89, `checkOffGoalRequirement` 91-150, data source 152-321 (milestones 176-193, `rows(for:)` 249, CC 259, Perfection 269-297, Walnut 298-321).
- `Packages/GoalPlannerFeature/Sources/GoalPlannerFeature/GoalPlannerViewModel.swift` (265 lines): rows and sections 7-72, `reload`/`apply` 126-175, `sections` 178-225, actions 227-265.
- Seasons of an item: `AppShellTodayDataSource.seasons(of:)`.
- Tests: `.../GoalPlannerViewModelTests.swift`, `Packages/AppShell/Tests/AppShellTests/GoalPlannerWiringTests.swift`, `GoalPlannerScreenWiringTests.swift`.

## Scope

In `…/goals/`:

- **`GoalData(store, guideData, farm, player)`**: `requirements(kind)` and `milestones(kind)`; per-player domains read the viewed player (A20, `ChecklistPlayer.viewedOn`). Item seasons = `FarmTodayDataSource.seasons(item: ItemRow)`; no item → no seasons.
  - **Community Center:** every slot of the farm's own bundles (standard or remixed, `checklists/communitycenter/CommunityCenterRooms.rooms(farm)`); empty on the Joja route (`farm.context.route`, checked here, `rooms` does not). id `"<bundleName>|<slot name>"`; title = item graph name, else slot name; group = bundle name; note: a remixed pick bundle's "The game uses N of these" (`CommunityCenterStrings.pickNote`), else "any N of M" when 0 < needed < slot count (items without `alternativeGroup` + distinct groups). Complete = slot done or bundle done. Room "Abandoned JojaMart" is locked "Needs: Community Center complete". No milestones.
  - **Perfection:** in this order, shipping rows by `inGameOrder`, all cooking dishes (`CookingModel.dishRows`), crafting recipes with `countsForPerfection`, fish of `PerfectionCounting.countedFishIds`. id `"<categoryKind iOS raw>|<row>"` (shipping: slug; cooking: the dish's entity id; crafting: recipe id; fish: fish **name**, as iOS). Title = item name else row name; group = the perfection category's name, else "Perfection". Milestones = every other category that has a count, from `PerfectionCalculator.summary(farm)` (id = kind iOS raw, title = category name, completed/total).
  - **Walnut Room:** empty once `IslandCounter.qiUnlocked` (≥ 100 found). Else rows by `inGameOrder`: id = walnut id, title = hint, group "Golden Walnuts", all four seasons; locked "Needs: Ginger Island" if `!farm.context.gingerIslandUnlocked`, else "Needs: <parrot unlock name>" if `requiresUnlockId` is not bought. Milestone `walnutsFound` "Walnuts found", min(found, 100) of 100.
- **`GoalCheckOff(kind, id)`**: the one check-off. Sets done, never toggles back, and an unknown or already done id writes nothing. CC: split at the first `|`, first matching open slot, `setCompleted(key.domain, key.entityId, true)` with `completedMilestone` from the bundle rule ASV-603 puts in `farm/CommunityCenterSlots.kt`, pinned by `aGoalCheckOffThatCompletesABundleIsAMilestone`. Perfection: `shipped`, `COOKED_DISHES`, `CRAFTING`, or `FISH` (map name → `Fish.json` id). Walnut: `walnuts`, only an id in the table. Per-player domains write `ChecklistPlayer.forWrite(farmId)` at write time. Comment at each write: "check-off" (LANES rule 17); the writers report it (ASV-603).
- **`GoalPlannerModel(dependencies)`** (plain class plus a `ViewModel` holder, A14): dependencies are farm flow, player flow, `isPro: Flow<Boolean>`, `onShowPaywall`, `openItem(id)`, data, `GoalStore`, a plan dispatcher. State: selected kind (default `communityCenter`, not persisted), draft deadline, loading flag, header/sections.
  - Nothing loads while `isPro` is false; a purchase loads without rebuilding. First load: if the selected kind has no plan, select the oldest goal's kind; if there is none and draft year < today's year, draft year = today's year. A superseded load is dropped. Stores are read once per load; plans are built off the main thread.
  - `startGoal` (deadline only for `takesDeadline`), `setDeadline(season, year)` with year 1…99, `removeGoal`, `checkOff(row)` only if checkable, `open(row)` only with an item. Goal edits write no completion flag.
  - **Sections, only those with rows, in order:** "At risk", one per season bucket ("Summer, Year 1"), "No known source", "Locked", "Milestones". Row subtitle: current season = groupText; later season "{groupText} · not in season yet"; unknown "{groupText} · no known source in the guide"; locked "{groupText} · {lockedReason}"; at risk = its reason; milestone "{c} of {t}". Only current-season rows are checkable. Section keys are the stable English titles.
- Other texts, exact: "Goal planner", "Loading plan…", "Goal", "Deadline season", "Deadline year", "Plan it", "Remove goal", "Everything on this goal is done.", "Not planned yet: choose a deadline and tap Plan it.", "No deadline: planned over the next four seasons.", "By {deadline}".

## Out of scope

- The Compose screen and routes (ASV-612); Today (ASV-613). The S8 check-off hook. iOS SVG-532 (still todo at `034ccf35`).

**Files:** new `…/goals/{GoalData,GoalCheckOff,GoalPlannerModel,GoalStrings}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/goals/{GoalDataTest,GoalPlannerModelTest}.kt`. No existing file edited.

## Acceptance criteria

- [x] `GoalDataTest` ports the data cases of `GoalPlannerWiringTests` over bundled tables: CC slots; Parsnip in Spring ("Spring Crops Bundle|Parsnip"); ticked slot absent; remixed farm uses remixed bundles with no check-off; Joja route empty; walnut rows 64 totalling 130, 61 open after 3 found, empty at 100; Perfection items vs milestones; unknown stored kind skipped. Plus from `GoalPlannerScreenWiringTests`: "any 5 of 9" on 9 Exotic Foraging rows; "The game uses 4 of these" on 6 rows; The Missing Bundle locked; locked walnuts never in today's bucket (24 west rows; 64 locked without the island).
- [x] `GoalDataTest.eachRowClassChecksOffItsOwnTracker` fails if any check-off writes the wrong domain or player; `goalEditsAndPlanningNeverCheckOff`.
- [x] `GoalPlannerModelTest` ports all 8 cases of `GoalPlannerViewModelTests.swift` (At risk first/absent; only current-season rows checkable; milestones not checkable; box runs the check-off and the row leaves; edits never check off; loading until plans land; locked loads nothing and unlocks live) and `plansAreBuiltOffTheMainThread`.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Check-off uses `setCompleted(true)`, not a toggle. | iOS checks "not done" then sets; one idempotent write cannot untick. |
| Fish ids in requirements stay names; mapped to `Fish.json` ids only at write. | iOS requirement ids; Android stores fish by id. |
| Locked walnut guard not added to the write. | iOS at D1 has none; the UI cannot reach it. |
| `isPro` is a `StateFlow<Boolean>`, not a `Flow<Boolean>`. | An owner never sees the lock flash before the flag is read (`ProEntitlement.isPro`). |
| A quality row ("Parsnip High Quality") has no item in the planner, though `CommunityCenterRooms` gives it the base item. | iOS's goal planner reads the checklist slots' ids, which have none (`AppShellCoordinator.swift:1916-1943`); D1. |
| `GoalData` implements `GoalDataSource`; the model takes `data` and `goals` as per-farm factories and the check-off as a function. | iOS's view model takes host closures; the eight view-model cases need a fake data source. |
| The model also loads on `reload()`, which the screen calls when shown again; it does not watch the trackers. | "Stores are read once per load"; iOS reads again on appear. |
| `GoalDataTest` also holds the ASV-603 carry (the three Community Center toggles report the milestone). | This ticket's test file; no change to `FarmWriteTest`. |

## Carried from reviews

- From ASV-610: `GoalStoreTest` gets `twoThreadsAddingTheSameKind_makeOneGoal` and `anUpdateRacingARemove_doesNotBringTheGoalBack`; the ASV-610 ticket's sentence now says iOS's host, not its view model, skips unknown kinds (`AppShellGoalPlanner.swift:35-36`).
- From ASV-603: `GoalDataTest.theCommunityCenterScreensTogglesReportTheMilestone` pins `CommunityCenterRooms.toggle`, `ItemStatus.toggle` and `CommunityCenterSlots.toggle`.
- Files outside the Files line: `goals/GoalStoreTest.kt`, `docs/sprints/sprint-8/ASV-610-goal-planner-engine-and-goal-store.md` (both for the carries).

## Close-out

- Tests: `GoalDataTest` 18, `GoalPlannerModelTest` 12 (the 8 iOS view-model cases and `plansAreBuiltOffTheMainThread`, plus the Pro first frame, the draft year and farm switch, and an unknown kind), `GoalStoreTest` 13 (two added).
- Local: the `goals`, `farm`, `itemdetail` and `checklists` tests, `assembleDebug`, `lintDebug` and the four Python checks passed. The full validate command was not run locally (loaded machine).
- Validate: CI run 51413603939 passed on `02f6a412`.
- Commit: `02f6a412` (merge of `master` into the ticket commits).
- Proven to fail (broken on purpose, then restored):
  - no lock in `add` → `twoThreadsAddingTheSameKind_makeOneGoal`, `twoThreadsAddingDifferentKinds_keepBothIds`; no lock in `update` → `anUpdateRacingARemove_doesNotBringTheGoalBack`
  - a goal edit writing a flag → `goalEditsAndPlanningNeverCheckOff`
  - fish written for the host → `eachRowClassChecksOffItsOwnTracker`; no milestone → `aGoalCheckOffThatCompletesABundleIsAMilestone`
  - the three toggles writing straight to the store → `theCommunityCenterScreensTogglesReportTheMilestone` (names all three)
  - no Joja check, no quality-row rule, no Missing Bundle lock, no pick note, no 100 cap, no parrot lock → their `GoalDataTest` cases
  - plans built on the caller's thread → `plansAreBuiltOffTheMainThread`; loading while locked → `lockedLoadsNothingAndAPurchaseUnlocksWithoutANewModel`; every row checkable → `onlyTheCurrentSeasonsRowsHaveABoxAndTheOthersSayWhy`; no draft-year rule, no first-load selection, no initial loading → `aDraftYear…`, `milestonesAreRowsWithoutABox`, `anOwnerNeverSeesTheLockBeforeTheFirstLoad`
- For ASV-612: call `reload()` when the screen is shown again; run the edits through `launchEdit`; `GoalStrings.NOT_PLANNED_YET` is for `plan == null`, `EVERYTHING_DONE` for a plan with no sections.
- Follow-ups: none.
