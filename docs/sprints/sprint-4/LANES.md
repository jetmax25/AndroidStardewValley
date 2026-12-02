# Sprint 4 lanes

Part A (ASV-200–220) and part B (ASV-240–261). Part B depends on ASV-200 for the Checklists nav graph and on ASV-208–210 for shared components.

**As built (sprint close, 2026-12-02).** The plan below is kept as written; where the merged code differs, the row says "As built". In short:

- Tickets added during the sprint: ASV-262 (test-JVM JIT exclude, `app/build.gradle`), ASV-263 and ASV-266 (`RoomTestDb`, every non-villager test that opens a database), ASV-264 (Community Center quality rows by base item, CC logic and screens lanes), ASV-265 (`StardewRow` control slot and the bundle screen's Details, edits `ui/design/StardewRow.kt`, the catalog and `ChecklistsNavGraph.kt`).
- Shared edit helpers live in `ui/design/StardewEdits.kt` (`launchEdit`, `rememberToggleThenGoBack`; moved from `ui/villagers` by ASV-216), imported by every S4 screen that writes (DECISIONS A12, A13).
- Part-B screen groups keep one source in a nested-graph holder `ViewModel` (`QuestsSourceHolder`, `SecretNotesSourceHolder`, `BooksSourceHolder`, `RaccoonSourceHolder`, `FishPondSourceHolder`), found through `ShellNavigator.backStackEntry`, which ASV-252 added to `ui/shell/StardewShell.kt` (DECISIONS A14).
- `ui/extras/ExtrasItemGroup.kt` (ASV-259) holds the composable `ExtrasItemGroupView`, named apart from the model's `extras.ExtrasItemGroup`; the raccoon request page (ASV-260) and the pond page (ASV-261) draw their item groups with it, so no `FishPondLineGroup` view was built.

## Part A — Sprint 4, part A: lanes (Community Center, Museum, Fishing, Cooking)

Replaces four "Coming soon" rows of the Checklists hub (`ui/shell/ShellHubs.kt` `ShellHubs.checklists`: Community Center, Museum, Fishing, Cooking) with iOS `CommunityCenterFeature`, `MuseumFeature`, `FishingFeature`, `CookingFeature` at `034ccf35`. Tickets ASV-200…220; part B (another planner) uses ASV-240+. A ticket starts only when every `Depends on` is merged; two tickets that edit one file never run at once (PROCESS "Parallelism").

Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/`.

## Tickets

| Ticket | Title | Layer | Depends on |
|---|---|---|---|
| ASV-200 | Checklists nav graph; route hub rows, item domains, search results | ui | — |
| ASV-201 | Community Center rooms, bundles, slot choices | logic | — |
| ASV-202 | Community Center list model (season, Missing, sort, search) | logic | 201 |
| ASV-203 | Joja checklist model | logic | — |
| ASV-204 | Shopping list model ("What can I fill this season") | logic | 201 |
| ASV-205 | Museum model | logic | — |
| ASV-206 | Fishing filters and model | logic | — |
| ASV-207 | Cooking store (`eventIds`), model, "Cooked" status | logic | 208 |
| ASV-208 | Custom sorts + High / Low in the Sort & filter menu | ui | — |
| ASV-209 | `StardewMenuButton` (slot "Change") | ui | 208 (file order) |
| ASV-210 | `StardewStatsBlock` | ui | 209 (file order) |
| ASV-211 | Community Center screen + remixed slot picker | ui | 200, 201, 202, 209 |
| ASV-212 | Bundle screen | ui | 211 |
| ASV-213 | Joja state of the Community Center screen | ui | 203, 212 (file order) |
| ASV-214 | Shopping list screen | ui | 204, 213 (file order) |
| ASV-215 | Museum list | ui | 200, 205 |
| ASV-216 | Museum detail (+ item detail, search) | ui | 215 |
| ASV-217 | Fishing list | ui | 200, 206 |
| ASV-218 | Fish detail (+ item detail) | ui | 210, 217 |
| ASV-219 | Cooking list | ui | 200, 207 |
| ASV-220 | Dish detail (+ item detail) | ui | 210, 219 |

## Dependency graph

```
208 ─► 209 ─► 210 ──────────────┬──────────────┐
 └─► 207 ─────────────► 219 ─► 220 ◄───────────┤
200 ──┬─► 211 ─► 212 ─► 213 ─► 214            │
      ├─► 215 ─► 216                           │
      ├─► 217 ─► 218 ◄─────────────────────────┘
      └─► 219
201 ─┬─► 202 ─► 211 (also 209)
     └─► 204 ─► 214
203 ─► 213      205 ─► 215      206 ─► 217
```

Critical path: 200 → 211 → 212 → 213 → 214 (Community Center, serial on its own files), with 201 → 202 feeding 211 and 208 → 209 feeding it.

## Lanes (no two lanes share a file)

| Lane | Order | Files it owns |
|---|---|---|
| S shell (single writer) | 200 | `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt`, `ui/checklists/ChecklistsNavGraph.kt`, the four route stubs' **creation**, `ChecklistsNavGraphTest`; updates `ShellActivityTest.kt`, `ItemDetailScreenTest.kt`; `ui/search/SearchRouting.kt` + `SearchRoutingTest.kt` claim-ordered with S3-173 and ASV-240 ("Files both sprints edit") |
| C components | 208 → 209 → 210 | `ui/design/{ListDisplayOptions,ListDisplayOptionsMenu,StardewMenuButton,StardewStats}.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, `component_*` goldens. Serial: all three touch `ANDROID.md`, 209/210 the catalog. |
| CC logic | 201 → (202 ∥ 203 ∥ 204) | `checklists/communitycenter/{CommunityCenterRooms,CommunityCenterListModel,CommunityCenterJoja,BundleShoppingList}.kt` (one each), `farm/CommunityCenterSlots.kt` (201 only); 203 needs nothing and may start first. |
| CC screens | 211 → 212 → 213 → 214 | `ui/checklists/communitycenter/**` (`CommunityCenterRoutes.kt`, `CommunityCenterStrings.kt`, `CommunityCenterScreen.kt`, `CommunityCenterScreenshotTest.kt` are shared inside the lane), `cc_*` goldens |
| M museum | 205 → 215 → 216 | `checklists/museum/**`, `ui/checklists/museum/**`, `museum_*` goldens |
| F fishing | 206 → 217 → 218 | `checklists/fishing/**`, `ui/checklists/fishing/**`, `ui/today/TodayRoute.kt` (217 only: Today's Fishing link), `fishing_*` and `fish_detail_*` goldens (not `fish_pond*`, which are ASV-261's) |
| K cooking | 207 → 219 → 220 | `farm/ProgressScope.kt`, `itemdetail/{ItemStatus,ItemDetailStrings}.kt`, `ItemStatusTest.kt` and the golden `item_fried_egg_light.png` (207 only; a logic ticket re-recording one existing golden for its "Cooked" row), `checklists/cooking/**`, `ui/checklists/cooking/**`, `cooking_*` goldens |

Start set: 200, 201, 208 (then 203, 205, 206 as slots free; 202 and 204 after 201; 207 after 208). M, F and K screens can run in parallel with each other and with CC screens once 200 is merged: each edits only its own feature's route file.

**Routing tests are not edited by screen tickets.** `ChecklistsNavGraphTest.kt` (ASV-200) and `PartBChecklistsRoutesTest.kt` (ASV-240) assert each row and detail route by the back-stack route and its arguments (`ShellNavigator.currentRoute()`), never by "Coming soon" text, so replacing a stub with a screen leaves them green. The same holds for the two existing tests ASV-200 updates: its cases in `ShellActivityTest.kt` (bundle search result) and `ItemDetailScreenTest.kt` ("Fishing details") assert the route only. No screen ticket (ASV-211…220, ASV-246…261) edits any of these four files; each adds its own test files. **As built:** ASV-263 (teardown) and ASV-265 (bundle search opens the standard record) also edited `ChecklistsNavGraphTest.kt`, ASV-263 `PartBChecklistsRoutesTest.kt` and `ItemDetailScreenTest.kt`, ASV-265 and ASV-266 `ShellActivityTest.kt` (construction, teardown or one added route case).

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/shell/StardewShell.kt` | **ASV-200 only** | Checklists graph calls `checklistsTabDestinations`; every graph calls `checklistDestinations`; `onOpenDomain` asks `ChecklistsRoutes.domainRoute` first; `ShellNavigator.push(route)` **As built:** ASV-252 also edited it (`ShellNavigator.backStackEntry`, for the quests group holder, DECISIONS A14). |
| `ui/shell/ShellHubs.kt` | **ASV-200 only** | `hubRowRoute` sends Checklists rows to `checklistsHubRowRoute` and the Farm hub's "Fish Ponds" row to `tab/Farm/fishPonds` (ASV-200 registers a Coming soon placeholder there) |
| `ui/search/SearchRouting.kt` | ASV-200 in S4 (shared with S3-173: "Files both sprints edit") | `SearchDestination.Route`; ask `ChecklistsRoutes.searchRoute` before Coming soon |
| `app/build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `StardewDatabase.kt` (Room) | **none** | No new dependency, permission, table or schema change: every tracker is a `tracker_progress` row through `FarmStore` |
| `farm/ProgressScope.kt` | ASV-207 only (in part A) | `TrackerDomains.COOKED_DISHES = "eventIds"`, `"eventIds" to PER_PLAYER` |

`shell_*` goldens stay unchanged (the hub looks the same).

## Files both sprints edit (S3 and S4)

Mirrored in `docs/sprints/sprint-3/LANES.md`. Claimed in `file-claims.md` at dispatch; never two at once.

| File | Order |
|---|---|
| `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` | S3-174 (its `:233` checks Coming soon "Schedule") and S4 ASV-200 (the bundle search case) in **claim order**; the second rebases and keeps the first's cases. |
| `ui/search/SearchRouting.kt`, `app/src/test/…/ui/search/SearchRoutingTest.kt` | S3-173 and S4 ASV-200 in **claim order** (whoever claims first goes first); ASV-240 (test file only) after ASV-200. The ticket that lands second rebases and keeps the first's routes: S3-173's `heartEvent` → `event/{id}` and ASV-200's `SearchDestination.Route` / `ChecklistsRoutes.searchRoute` both survive, and its test table covers both. |

## Shared with part B (ASV-240+)

Coordinate through `file-claims.md`; order is fixed here.

| File | Order |
|---|---|
| `ui/shell/**` | ASV-200 only; part B needs no shell edit: it binds its five rows (Quests, Secret Notes, Raccoon Requests, Crafting, Books) and its search kinds (Crafting, Quest, Secret note) and the Books domain route in `ui/checklists/ChecklistsNavGraph.kt` (`checklistsTabDestinations`, `ChecklistsRoutes.searchRoute`, `domainRoute`) through ASV-240. Monster, Skill, Achievement and Equipment stay Coming soon until S5. If part B planned its own Checklists nav-graph ticket, it is dropped in favour of ASV-200 and its tickets depend on ASV-200. **As built:** ASV-252 added `backStackEntry` to `StardewShell.kt`; no other part-B shell edit. |
| `ui/checklists/ChecklistsNavGraph.kt` | ASV-200 first; then ASV-240. No other S4 ticket edits it. **As built:** ASV-218 (a doc line on the Fishing list), ASV-252 (the quests group) and ASV-265 (a bundle search result opens the standard record) also edited it, one at a time through the claims list (the ASV-265 claim missed it; the #147 review noted the overlap with #146). |
| `ui/search/SearchRoutingTest.kt` | ASV-200 then ASV-240 (240 depends on 200); S3-173 anywhere in claim order ("Files both sprints edit"). |
| `farm/ProgressScope.kt` | ASV-207 and any part B ticket adding a `TrackerDomains` constant, one at a time in claim order. |
| `itemdetail/ItemStatus.kt`, `ItemDetailStrings.kt` | ASV-207, then any part B ticket adding an item status row. |
| `ui/design/ListDisplayOptionsMenu.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` | Lane C (208 → 209 → 210), then part B component tickets, or interleaved in claim order, never at once. Part B lists needing custom sorts reuse ASV-208. |

## Persisted names (identical to iOS or to ASV-008; never change)

| Domain (`tracker_progress.domain`) | Entity id | Slot | Scope | Source |
|---|---|---|---|---|
| `ccStandard` | `<Bundles.json id>.<itemId ?: name>`, `#n` for a repeat | completed | shared | ASV-008 (iOS keeps a CC service) |
| `ccRemixed` | same form, remixed-only bundles | completed | shared | iOS `CommunityCenterRemix.swift:13-30` |
| `ccRemix` | `slot.<BundleSlots.json id>` | text = chosen `Bundles.json` id | shared | iOS `CommunityCenterRemix.swift:10-24` |
| `joja` | `JojaProjects.json` id (`joja-bridge`) | completed | shared | iOS `CommunityCenterJoja.swift:10-21` |
| `museum` | `Museum.json` id (`artifact:amphibian-fossil`, `lostbook:1`) | completed | shared | ASV-008 (deviation: iOS by name) |
| `fish` | `Fish.json` id (`(O)128`) | completed | per-player | ASV-008 (deviation: iOS `fishNames`) |
| `eventIds` (new, ASV-207) | `Recipes.json` `legacyKey` as decimal (`28`) | completed | per-player | iOS `FarmProgressColumn.eventIds` (`ProgressScope.swift:101-115`), `SDFarmProgressService.swift:97-111` |

Saved list ids (display choices, `ListDisplayOptionsStore`): `communityCenter.items` (extra `season`), `communityCenter.joja`, `communityCenter.shopping`, `museum`, `fishing` (extras `timeOfDay`, `location`, `weather`; season never saved), `cooking` (custom sort in `listDisplayOptions.customSort`, extra `order` = `high`).


---

## Part B — Sprint 4, part B (Checklists hub): lanes

Crafting, Quests + special orders, Secret notes + lost books, Raccoon requests / Books / Fish ponds (MATRIX S4 rows 5–8). Tickets **ASV-240…261**. Part A (Community Center, Museum, Fishing, Cooking) is ASV-200…239, planned separately. A ticket starts only when every `Depends on` is merged; two tickets that edit the same file never run at once.

**Aligned with part A** (`../A/LANES.md`, orchestrator 2026-11-30): part A's **ASV-200** (written A-200 below) is the only S4 ticket that edits `ui/shell/StardewShell.kt`, `ShellHubs.kt` and `ui/search/SearchRouting.kt` (the last shared with S3-173 in claim order), and creates `ui/checklists/ChecklistsNavGraph.kt`. Part B has no shell or nav-graph-creation ticket: ASV-240 binds part B's rows, routes, search kinds and Books details inside that graph, and every part-B screen depends on it (so on A-200). Part-B component tickets come after part A's ASV-208 → 209 → 210.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; tests under `app/src/test/java/com/pickledgames/stardewvalleyguide/`; goldens under `app/src/test/screenshots/`. iOS citations are `StardewValleyGuide` at `034ccf35`.

## Tickets

| Ticket | Title | Layer | Depends on | MATRIX row |
|---|---|---|---|---|
| ASV-240 | Bind part-B rows, routes, search kinds, Books details in the Checklists nav graph | ui | A-200 | all four (routing) |
| ASV-241 | Tracker list rules | logic | — | shared |
| ASV-242 | Tracker list screen | ui | 241, A-210 (catalog files) | shared |
| ASV-243 | Fact card + stepper card | ui | 242 (catalog files) | shared |
| ASV-244 | Crafting progress + recipe list model | logic | — | Crafting |
| ASV-245 | Materials picker + recipe detail models | logic | 244 | Crafting |
| ASV-246 | Crafting recipe list | ui | 240, 243, 244 | Crafting |
| ASV-247 | Materials picker + recipe page | ui | 243, 245, 246 | Crafting |
| ASV-248 | Quest / special-order rows, progress, countdown | data | — | Quests |
| ASV-249 | Quests catalog | logic | 248 | Quests |
| ASV-250 | Quests list, board, page models | logic | 241, 249 | Quests |
| ASV-251 | Today: special orders under way | logic | 248 | Quests |
| ASV-252 | Quests list + board lists | ui | 240, 242, 243, 250 | Quests |
| ASV-253 | Quest / order page | ui | 252 | Quests |
| ASV-254 | Secret notes data, Lost Books count, models | logic | 241 | Secret notes |
| ASV-255 | Secret notes checklist + note page | ui | 240, 242, 243, 254 | Secret notes |
| ASV-256 | Books / raccoon / pond rows + progress | data | — | Extras |
| ASV-257 | Books + raccoon models | logic | 241, 248, 256 | Extras |
| ASV-258 | Fish pond models | logic | 241, 256 | Extras |
| ASV-259 | Books checklist + book page | ui | 240, 242, 243, 257 | Extras |
| ASV-260 | Raccoon checklist + request page | ui | 257, 259 | Extras |
| ASV-261 | Fish ponds root, lists, pond page | ui | 240, 242, 243, 258, 259 | Extras |

## Dependency graph

```
A-200 ─► 240 ─────────────────────────┐   (240 gates every screen: 246, 252, 255, 259, 261)
A-208 ─► A-209 ─► A-210 ─┐            │
241 ─────────────────────┴► 242 ─► 243┤   (243 gates every screen)
244 ─► 245                            ├─► 246 (+244) ─► 247 (+245)
248 ─► 249 ─► 250 (+241) ─────────────├─► 252 ─► 253
248 ─► 251 (Today)                    │
241 ─► 254 ───────────────────────────├─► 255
256 ─► 257 (+241, 248) ───────────────├─► 259 ─► 260
256 ─► 258 (+241) ────────────────────└─► 261 (+259: ExtrasItemGroup.kt)
```

Critical path: A-208 → A-209 → A-210 → 242 → 243 → screens (and A-200 → 240 → screens). Start set (no dependency): **241, 244, 248, 256** (then 245, 249, 251, 254, 258; 240 once A-200 merges).

## Lanes (no two lanes edit the same file)

| Lane | Order | Files it owns |
|---|---|---|
| R routing | 240 (after A-200) | `ui/checklists/ChecklistsNavGraph.kt` (part B's only edit; claim-ordered with any other S4 edit after A-200); creates `ui/crafting/CraftingRoutes.kt`, `ui/quests/QuestsRoutes.kt`, `ui/secretnotes/SecretNotesRoutes.kt`, `ui/extras/ExtrasRoutes.kt`, `ui/extras/FishPondsRoutes.kt` (takes over A-200's `fishPonds` placeholder); `PartBChecklistsRoutesTest.kt` (no screen ticket edits it); updates `SearchRoutingTest.kt` |
| C components | 241 ∥ (242 → 243) | `ui/design/TrackerList.kt` (241); `ui/design/StardewTrackerList.kt` (242); `ui/design/StardewFactCard.kt` (243); `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` (A-208 → A-209 → A-210 → 242 → 243) |
| K crafting | 244 → 245; 246 → 247 | `crafting/*`; `ui/crafting/*` (`CraftingRoutes.kt`: 246 then 247) |
| Q quests | 248 → 249 → 250; 251 after 248; 252 → 253 | `quests/*`; `today/FarmTodayDataSource.kt` (251 only); `ui/quests/*` (`QuestsRoutes.kt`: 252 then 253) |
| N secret notes | 254 → 255 | `secretnotes/*`; `ui/secretnotes/*` |
| X extras | 256 → 257 ∥ 258; 259 → 260; 261 after 259 | `extras/*` (257 and 258 different files); `ui/extras/ExtrasRoutes.kt` + books/raccoon screens (259 then 260); `ui/extras/ExtrasItemGroup.kt` (259); `ui/extras/FishPondsRoutes.kt` + pond screens (261) |

Every ticket adds only its own test and golden files; no screen ticket edits `ChecklistsNavGraphTest.kt` or `PartBChecklistsRoutesTest.kt`, which check routes, not screen text (feature prefixes `crafting_`, `quests_`/`quest_`, `secret_note(s)_`, `books_`/`book_`, `raccoon_`, `fish_pond(s)_`, `tracker_list_`, `component_`).

Suggested order with 3 slots: (241, 244, 248) → (256, 245, 249) → (254, 250, 257) → (258, 251, 240 once A-200 is in) → (242, 243 once A-210 is in) → screens as dependencies free: 246, 252, 255, 259 → 247, 253, 260, 261.

## Single-writer hotspots and claim-ordered files: part-B edits

| File | Part-B edits |
|---|---|
| `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt`, `ui/search/SearchRouting.kt` | **none** (A-200; `SearchRouting.kt` is shared with S3-173, see part A "Files both sprints edit") |
| `ui/search/SearchRoutingTest.kt` | **ASV-240** (CRAFTING, QUEST, SECRET_NOTE rows), after A-200; claim-ordered with S3-173 |
| `ui/checklists/ChecklistsNavGraph.kt` | **ASV-240 only**, after A-200; one at a time with any other S4 ticket that claims it **As built:** also ASV-252 (part B) and part-A ASV-218, ASV-265, see part A. |
| `app/build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `StardewDatabase.kt` | **none** (no dependency, no schema change: every domain is a row in `tracker_progress`) |
| `farm/ProgressScope.kt` | **none**: all ten part-B domains are already in its table (`crafting`, `craftingLearned`, `quest`, `specialOrder`, `activeSpecialOrder`, `secretNote`, `secretNoteSolved`, `bookRead`, `raccoonRequest`, `fishPond`); their constants live in the feature files (`crafting/CraftingProgress.kt`, `quests/QuestsProgress.kt`, `secretnotes/SecretNotesProgress.kt`, `extras/ExtrasProgress.kt`), each test asserting the name and `ProgressScope.of`. No order with A-207 needed. |
| `itemdetail/ItemStatus.kt`, `ItemDetailStrings.kt` | **none** (part B adds no item status row) |
| `ui/design/ListDisplayOptionsMenu.kt` | **none** (reused as A-208 leaves it; part B needs no custom sort) |
| `ANDROID.md`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt` | ASV-242 then ASV-243, after A-210 |
| `farm/FarmStore.kt`, `database/TrackerProgressDao.kt`, `guidedata/*`, `search/providers/*` | **none** (read only: `craftingRecipeRows()`, `CraftingRecipeRow`, `BooksellerVisitRow`, `SPECIAL_ORDER_BOARDS`, the search id parsers) |
| `today/FarmTodayDataSource.kt` | ASV-251 only (no part-A edit) |

## Shared with part A (claim in `file-claims.md` at dispatch)

| Item | Rule |
|---|---|
| `ChecklistsDependencies` (A-200) | Reused by every part-B screen (`push(route)`, `openItem`, store, tables). Item sprites by id come from S2's `rememberTodaySprite` (A-200's `sprite` takes an iOS asset name). |
| Museum route (A-200 stub, A-215 screen) | Secret Notes' "Museum" row pushes it (ASV-255). |
| `museum` domain (data) | Part B **reads** it only (ASV-254: Lost Books = `Museum.json` rows of kind `lostBook`, ids `lostbook:<n>`, 21 rows). One source of truth; no new domain. If A-205's museum model exposes a Lost Books count, ASV-254 may call it (same domain). |
| Farm hub "Fish Ponds" row (`ShellHubs.kt`) | **A-200** binds Farm row 7 → `tab/Farm/fishPonds` and registers a Coming soon placeholder on that route (every tab, `checklistDestinations`); ASV-240 moves the route into `FishPondsRoutes.kt`; ASV-261 puts the screen on it. |

## Persisted names (identical to iOS; never change)

| `tracker_progress.domain` | Entity id | Slot | Scope (`ProgressScope`) | iOS source |
|---|---|---|---|---|
| `crafting` | recipe id = output item id (`(BC)10`) | completed | per-player | `CraftingProgress.swift:19` |
| `crafting` | `materials` | text = sorted JSON array of chip ids (`(O)388`, `category:Fish`) | per-player | `CraftingProgress.swift:35, 74-82` |
| `craftingLearned` | recipe id | completed | per-player | `CraftingProgress.swift:25` |
| `quest` | `Quests.json` id (`a-dark-reagent`) | completed | per-player | `QuestsProgress.swift:11` |
| `specialOrder` | `SpecialOrders.json` id | completed | shared | `QuestsProgress.swift:17` |
| `activeSpecialOrder` | `SpecialOrders.json` id | int = due day, `FarmDate.absoluteDay` (0 = Spring 1, year 1) | shared | `QuestsProgress.swift:24` |
| `secretNote` | `note-<n>` | completed | per-player | `SecretNotesProgress.swift:7` |
| `secretNoteSolved` | `note-<n>` | completed | per-player | `SecretNotesProgress.swift:10` |
| `bookRead` | `Books.json` id (`price-catalogue`) | completed | per-player | `ExtrasProgress.swift:9` |
| `raccoonRequest` | `"1"`…`"5"` | completed | shared | `ExtrasProgress.swift:14` |
| `fishPond` | `FishPonds.json` id (`goby`) | int = capacity | shared | `ExtrasProgress.swift:20` |
| `museum` (read only) | `Museum.json` id, `kind == lostBook` | completed | shared | ASV-008; iOS `AppShellCoordinator.swift:863-866` |

Saved list ids (`ListDisplayOptionsStore`, device-wide): `crafting` (sort, showCompleted; fallback showCompleted false; filters session-only), `quests`, `quests.townOrders`, `quests.qiOrders`, `secretNotes` (extra `spoilers.showAll` = `on`), `extras.books`, `extras.raccoon`, `extras.fishPonds`, `extras.myPonds`; every tracker list also saves `relevantNow` = `off` when off.

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| "Add to to-do" on a quest/order page (iOS `QuestsViewModels.swift:234-326`) | S6 Notes & To-dos | The to-do store does not exist yet. |
| Co-op player scoping (`coopScoped`) and "any player did The Giant Stump" (iOS 972-975) | S6 co-op | Part B uses the host / viewing player, as S3 does. |
| Two-column rows on wide screens (`StardewAdaptiveColumns`) | S9 tablet | D5. |
| Save import writes (crafting, secret notes) | S6 Save import | — |

## Exit demo (for the sprint README; orchestrator runs it, PROCESS "Sprint exit")

1. Checklists → **Crafting**: "Crafted 0 / 149"; Ingredients I have → choose Wood `(O)388`, Coal `(O)382`, Iron Bar `(O)335`, Maple Syrup `(O)724` (Bee House `(BC)10`'s ingredients, `CraftingRecipes.json`); "I have the materials" pill → Bee House listed; tick it (screenshot).
2. Checklists → **Quests**: "Story quests, 0 of 54"; Town special orders → A Curious Substance on a Fall 2, year 1 farm → **Start** → card "Town board · 6 days left"; Today tab lists it (two screenshots).
3. Checklists → **Secret Notes**: "Lost Books, 0 of 21"; Secret Note #1 → **Reveal solution** (screenshot).
4. Checklists → **Raccoon Requests**: stump note shown; tick The Giant Stump in Quests; Request 1 now has a box (screenshot).
5. Checklists → **Books**: Price Catalogue → **Books details** → tick Read (screenshot).
6. Farm → **Fish Ponds** → Fish → Goby → Add (stores capacity 3, ASV-258) → one step up → capacity 5 (screenshot).
7. Copy the database (`-wal`, `-shm` too); `sqlite3` lists the rows of steps 1–6 with the domains and ids above (query and output committed).
8. Old app screens unchanged (D11): the old Museum screen opens (screenshot).
