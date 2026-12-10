# ASV-546: Drop the golden thresholds that predate exact sprite scaling, pin the pre-scaled draw's colour filter, and fix the design kit's empty-list and sprite notes (BACKLOG 13.8.5, 13.7.2, 13.7.1, 13.7.3)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.8.5, 13.7.2, 13.7.1, 13.7.3 (deleted from the backlog by the sprint-7 plan; 13.7.2's device frame-time trace is deferred, see Out of scope).
**Parity row:** `docs/parity/MATRIX.md` → Compose + design system (fixes on a ticked row).
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/TrackerListState.swift:113-127` (`emptyState`: "`nil` when there are no rows at all"); `Packages/CoreUI/Sources/CoreUI/Components/ListEmptyState.swift:24-31` (`resolve`); `Packages/CoreUI/Tests/CoreUITests/TrackerListStateTests.swift:138` (`testTheEmptyStateIsAllDoneNoMatchesOrNothing`, already ported as `TrackerListRulesTest.theEmptyState_isAllDone_noMatches_orNothing`, `test/…/ui/design/TrackerListRulesTest.kt:246`).

## Scope

- **13.8.5 the thresholds.** Sixteen `changeThreshold`s in twelve screenshot classes predate ASV-452's deterministic nearest-neighbour scaling, each justified as a tie pixel of a non-integer sprite scale: `test/…/ui/today/TodayScreenshotTest.kt:173`, `test/…/ui/today/TodaySectionsScreenshotTest.kt:172`, `test/…/ui/checklists/cooking/CookingScreenshotTest.kt:145`, `test/…/ui/checklists/museum/MuseumScreenshotTest.kt:148`, `test/…/ui/search/SearchResultsScreenshotTest.kt:53`, `test/…/ui/itemdetail/ItemDetailScreenshotTest.kt:160, 167`, `test/…/ui/villagers/HeartEventScreenshotTest.kt:120`, `test/…/ui/villagers/VillagerDetailScreenshotTest.kt:307`, `test/…/ui/villagers/BirthdaysScreenshotTest.kt:171`, `test/…/ui/villagers/HeartEventsScreenshotTest.kt:181`, and in `app/src/testDebug/…`: `ui/shell/ShellScreenshotTest.kt:168`, `ui/design/catalog/ComponentScreenshotTest.kt:250, 257, 260, 267` (the map sprite and the stats shots). Remove each (the shot takes the class's default exact `RoborazziOptions()`), together with the class comment that justifies it (`TodaySectionsScreenshotTest.kt:55`, the season-icon comments at `HeartEventScreenshotTest.kt:77` and `VillagerDetailScreenshotTest.kt:200`, `ItemDetailScreenshotTest.kt:155-158`). Linux CI decides: a shot that fails on CI without its threshold gets it back, with the CI run, the differing pixel count and the cause in a comment (plank art, `ui/design/StardewPlank.kt:195-215`, is not pre-scaled and is the expected survivor). No golden is re-recorded to make a shot pass (LANES rule 4).
- **13.7.2 the pre-scaled draw's colour filter.** `…/ui/design/StardewArt.kt` draws every pre-scaled sprite with `colorFilter = colorFilter ?: if (drawn !== image) IDENTITY_FILTER else null` (`:399`); `IDENTITY_FILTER`'s KDoc (`:403-409`) says that with it "only the tie pixels change", while 20 of ASV-452's 45 re-recorded goldens moved by ±1 at non-tie, half-transparent edges (#241). Correct the KDoc: what the filter does (the scaled draw's blend pipeline for the 1:1 draw), what it costs (the draw leaves Skia's sprite blitter / the GPU's draw-texture fast path on devices, unmeasured), and that the goldens moved at non-tie edges too. Move the choice into one `internal fun prescaledDrawFilter(caller: ColorFilter?, prescaled: Boolean): ColorFilter?` used at `:399`, so a test pins it.
- **13.7.1 the empty list's note.** `TrackerListRules.emptyState` (`…/ui/design/TrackerList.kt:113-127`) returns null for a list with no rows at all, as iOS does (`TrackerListState.swift:113-127`; ported and pinned by `TrackerListRulesTest.theEmptyState_isAllDone_noMatches_orNothing`), so `StardewTrackerList` (`…/ui/design/StardewTrackerList.kt:66` reads it; `:85-91` draws the empty row only when it is non-null) draws its plank and header alone when it loads empty, against LANES rule 6. No screen hits it today. Keep iOS's rule (D1) and say it in both KDocs (`TrackerList.kt`'s `emptyState`, `StardewTrackerList.kt:17-39`): a caller whose list can load with no rows draws its own empty row (in `header`, or its own `StardewListEmptyState`), and the rule's test stays as it is.
- **13.7.3** `…/ui/design/ItemSprite.kt:5-7` KDoc: "Cooking, Community Center and Gifts delegate to it"; `ItemSprite.` is used by 15 main files across 8 features on `c3204d5b` (animals, buildings, checklists, crops, machines, quests, today, villagers; `grep -rl "ItemSprite\." app/src/main`). Say it is the one item-sprite lookup every item list and page uses, naming no caller list that can go stale.

## Out of scope

- 13.7.2's device frame-time trace of the identity filter: deferred to S9's performance pass (DECISIONS A4: the emulator is for exit demos only; a frame trace on a device needs its own exception).
- A design change to the empty-list rule (iOS parity, D1). Any golden re-recording.

**Files:** `…/ui/design/StardewArt.kt`, `…/ui/design/TrackerList.kt` (KDoc), `…/ui/design/StardewTrackerList.kt` (KDoc), `…/ui/design/ItemSprite.kt` (KDoc); tests `test/…/ui/design/StardewArtTest.kt` (new; beside `StardewArtScalerTest` and `StardewArtCacheTest`), and the twelve screenshot classes named in Scope (threshold lines and their comments only). About 120 lines (Kotlin main about 25, tests about 95).

## Acceptance criteria

- [x] `StardewArtTest.aPrescaledDraw_usesTheIdentityFilter`, `StardewArtTest.anUnscaledDraw_usesNoFilter`, `StardewArtTest.aCallersFilter_winsOverTheIdentity`: `prescaledDrawFilter` returns the identity matrix filter, null, and the caller's filter respectively; the first fails when the identity is dropped (recorded).
- [x] `grep -rn "changeThreshold" app/src/test app/src/testDebug` lists only the thresholds Linux CI proved necessary, each with a comment naming the CI run, the differing pixel count and the cause; the close-out lists the 16 and which survived.
- [x] `verifyRoborazziDebug` green on Linux CI with no golden re-recorded (`git diff $(git merge-base HEAD origin/master)..HEAD --stat -- app/src/test/screenshots` empty).
- [x] The KDocs of `IDENTITY_FILTER`, `TrackerListRules.emptyState`, `StardewTrackerList` and `ItemSprite` are fixed; `TrackerListRulesTest.theEmptyState_isAllDone_noMatches_orNothing` green and unchanged.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) 13.7.1 keeps the null empty state and documents it, rather than drawing an empty row for an empty list. | iOS returns nil for no rows (`TrackerListState.swift:113-127`, its test at `TrackerListStateTests.swift:138`, already ported): D1. LANES rule 6 binds the screen, which can draw its own row. |
| (Plan) 13.7.2 and 13.8.5 in one ticket. | Both are ASV-452 (#241) follow-ups on the same pre-scaled draw; the KDoc's claim and the thresholds stand or fall on the same Linux CI run. |
| (Plan) The frame-time trace is deferred to S9. | DECISIONS A4. |
| (Gate review) Layer `ui`. | It edits twelve screenshot classes and its proof is `verifyRoborazziDebug`, the `ui` gate; no golden is re-recorded. |
| (Plan) No dependency. The twelve screenshot classes are edited by no other sprint-7a ticket; a feature lane that later edits one of them follows this ticket. | One owner per file per stage. |
| (Plan) Ports about 30 iOS lines (the `emptyState` rule and `resolve`, for the KDoc; no test newly ported). | Budget rule. |
| (Implementer) `ItemSprite`'s KDoc calls it the shared lookup for item lists and pages and points at `grep -rl "ItemSprite\." app/src/main` for its callers, rather than "the one lookup every item list and page uses". | Scope's wording would be false today: about ten main files still read `graph.item(id)?.spriteKey` directly (`grep -rn "\.spriteKey" app/src/main`, e.g. `ui/crafting/CraftingListScreen.kt`, `ui/checklists/fishing/FishingScreen.kt`); moving them is out of Scope. |
| (Implementer) Six screenshot classes lose their now-unused `RoborazziOptions` import; Cooking keeps its `options = null` path; Museum, Birthdays, Heart events, Item detail and the component catalog keep their `options` parameter at the exact default. | "Threshold lines and their comments only": the smallest edit that leaves no dead reference; the parameters are the classes' own seams. |
| (Implementer) `TodaySectionsScreenshotTest` keeps its blank villager faces ([NO_FACES]); only the comment changes. | Drawing the faces would change the goldens (no re-recording, LANES rule 4). |

## Close-out

- Evidence per box:
  1. `StardewArtTest` (3 cases) green locally and on Linux CI run 48610867828 (head `9b009e29`); mutations below.
  2. `grep -rn "changeThreshold" app/src/test app/src/testDebug` finds nothing: Linux CI run 48610867828 (head `9b009e29`) passed every shot at the exact default, so no threshold survived and none needed a CI comment.
  3. `verifyRoborazziDebug` green on Linux CI run 48610867828 (head `9b009e29`); `git diff $(git merge-base HEAD origin/master)..HEAD --stat -- app/src/test/screenshots` empty (no golden re-recorded or added).
  4. KDocs fixed in `StardewArt.kt` (`prescaledDrawFilter`, `IDENTITY_FILTER`), `TrackerList.kt`, `StardewTrackerList.kt`, `ItemSprite.kt`; `TrackerListRulesTest.kt` not in the diff and green.
  5. Locally (macOS): `assembleDebug lintDebug performanceTest` exit 0; `testDebugUnitTest verifyRoborazziDebug` exit 0; the four Python checks exit 0. Linux CI run 48610867828 (head `9b009e29`): success (the same command).
  Also green on Linux CI run 48614714925 (head `ed383d95`, the close-out commit): 282 of 282 goldens unchanged.
- The 16 thresholds, all removed, none survived on Linux CI run 48610867828 (head `9b009e29`):
  1. `TodayScreenshotTest.SPRITES` (0.05%)
  2. `TodaySectionsScreenshotTest.SPRITES` (0.05%)
  3. `CookingScreenshotTest.STATS_ICONS` (0.01%)
  4. `MuseumScreenshotTest.SPRITES` (0.05%)
  5. `SearchResultsScreenshotTest.SPRITES` (0.05%)
  6. `ItemDetailScreenshotTest.SPRITES` (0.05%)
  7. `ItemDetailScreenshotTest.PORTRAITS` (0.25%)
  8. `HeartEventScreenshotTest.SEASON_ROW` (0.005%)
  9. `VillagerDetailScreenshotTest.SEASON_ROW` (0.005%)
  10. `BirthdaysScreenshotTest.HARVEY_COLUMNS` (0.006%)
  11. `HeartEventsScreenshotTest.ABIGAIL_COLUMN` (0.003%)
  12. `ShellScreenshotTest.SPRITES` (0.05%)
  13. `ComponentScreenshotTest.MAP_SPRITE` (0.02%)
  14. `ComponentScreenshotTest.STATS_DISH` (0.04%)
  15. `ComponentScreenshotTest.STATS_LARGE_TEXT` (0.03%)
  16. `ComponentScreenshotTest.STATS_FISH` (0.08%)
  The plank art (`StardewPlank.kt`), named in Scope as the expected survivor, matched exactly too.
- Mutations (each applied alone to `StardewArt.kt`, `StardewArtTest` run, the file restored byte for byte):
  - M1 `caller ?: null` (identity dropped): `aPrescaledDraw_usesTheIdentityFilter` FAILED (expected the identity `ColorMatrixColorFilter`, was null).
  - M2 `IDENTITY_FILTER` a saturation-0 matrix: `aPrescaledDraw_usesTheIdentityFilter` FAILED.
  - M3 `if (prescaled) IDENTITY_FILTER else null` (caller ignored): `aCallersFilter_winsOverTheIdentity` FAILED.
  - M4 `caller ?: IDENTITY_FILTER` (prescaled ignored): `anUnscaledDraw_usesNoFilter` FAILED.
- Files: all on the Files line; nothing outside it. No golden changed.
- For ASV-534 (checked against the code at `9b009e29`):
  - `test/…/ui/villagers/VillagerDetailScreenshotTest.kt` no longer has `SEASON_ROW` or the `RoborazziOptions` import; `show()` captures with `captureRoboImage(path)` (exact). A shot ASV-534 adds there is exact by default.
  - Its `FriendshipProgress(store, farmId)` constructions (`setSpouse` / `setHearts` in the setup, about lines 146-147) are untouched by this ticket; the one-argument edit ASV-534 plans there does not overlap this diff.
  - The class comment now says the season icon's tie draws the same on every machine (ASV-452); `everySmallSprite_isDrawnAtATieFreeSize` still asserts the one tie.
- Review fixes (#314, comments only): the empty-list KDocs (`TrackerList.kt`, `StardewTrackerList.kt`) now say null holds only while no search is typed (with one typed, `ListEmptyState.resolve` gives "Nothing matches", as iOS `TrackerListState.swift:116-127`), that the plank shows only with a non-null `progressTitle`, and that a caller draws its own row when `rows` is empty and `emptyState` is null; the four villager class comments' new lines are wrapped at 120 columns.
- For the orchestrator (not done here; candidate backlog rows):
  - The call site `StardewArt.kt` `drawFitted` (`prescaled = drawn !== image`) is not pinned by a test: `StardewArtTest` pins `prescaledDrawFilter` only. A `drawFitted` pixel test at a non-integer scale (a pre-scaled sprite drawn with the identity filter, an integer-scale one without) would pin it.
  - Dead `options` seams left at the exact default: `CookingScreenshotTest.shoot(options = null)`, `MuseumScreenshotTest.captureDetail(options)`, `ItemDetailScreenshotTest.capture(options)`, `BirthdaysScreenshotTest.capture(options)`, `HeartEventsScreenshotTest.capture(options)`; no caller passes anything else now.
  - The premise "Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently" in the class comments of `BirthdaysScreenshotTest`, `HeartEventsScreenshotTest` and `VillagerDetailScreenshotTest` predates ASV-452: `StardewArtScaler` now resolves every tie in integer arithmetic, so the tie-free sizing those comments describe is no longer needed for exact goldens.
