# Sprint 6a: Farm, part 1 (farms, co-op, packs, crops, notes)

Sprint 6 (MATRIX "Farm (S6)") is too big for one sprint: about 80 tickets against the 45–50 the pipeline runs well. It is split in two (README decisions, row 1):

- **Sprint 6a (this folder, 44 tickets planned; 47 at the close, with ASV-452–454 added mid-sprint):** one routing ticket for every Farm hub row; farms list and Farm Settings; the co-op roster, the player switcher and Shared badge on every sprint-2 to sprint-5 screen; content packs; FarmCalc and Crops; Notes & to-dos with "Add to to-do"; and every BACKLOG row marked **S6**.
- **Sprint 6b ([../sprint-6b/README.md](../sprint-6b/README.md), 36 tickets):** Machines, Animals, Buildings (with Perfection's Obelisks and Golden Clock), save import, and the switcher on the S6 screens. Its tickets start as soon as their sprint-6a dependencies merge (PROCESS "Sprints overlap").

Ports iOS `FarmCreationFeature`, `FarmStorage/CoopPlayers.swift`, `ProgressScope.swift`, `AppShell/AppShellCoop.swift`, `GuideData/ContentPacks.swift`, `AppShell/AppShellContentPacks.swift`, `FarmCalc`, `CropsFeature`, `FarmStorage/NotesTodos.swift`, `TodoRules.swift` and `NotesFeature` at `034ccf35`.

Status lives in each ticket; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md` (A11–A19 above all), `docs/parity/PROCESS.md` (screen rules, merge-base diff). Lanes, shared files, persisted names and the sprint-5 lessons every ticket follows: [LANES.md](LANES.md).

Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/` and `app/src/test/java/com/pickledgames/stardewvalleyguide/` to `test/…/`. "About N lines" in a ticket is the Kotlin it should take (main + tests). Line numbers in tickets were read on `master` `83825602`; where a ticket cites by content (a function or string), the content wins over the number.

## Goal

On the new shell, the Farm hub's Farm Settings, Farms, Crops and Notes & To-dos rows open their iOS screens (Import from Save, Machines, Animals and Buildings open Coming soon until sprint 6b); a farm can be added, edited, switched and deleted; a co-op farm's players can be added and viewed one at a time from a switcher on every screen iOS mounts it on; a farm's content packs merge into the villagers and gift tastes; plantings show on Today; to-dos show and tick on Today and can be added from an item, bundle or quest page; the sprint-5 follow-ups marked S6 are closed.

## Tickets

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-400 | Bind the Farm hub rows, every-tab farm routes, search kinds and "Crops details" | ui | — | done | #207 |
| ASV-401 | Create, edit, delete and switch farms in `FarmStore`, and make the first-farm insert a real suspend transaction (BACKLOG 11.1.6) | logic | — | done | #209 |
| ASV-402 | Build the Farms list and the farm editor, and pop the other tabs to their roots on a farm switch (BACKLOG 11.1.2) | ui | ASV-400, ASV-401 | done | #223 |
| ASV-403 | Build Farm Settings: Date, Farm and Content Packs | ui | ASV-400, ASV-401, ASV-402 (`FarmRoutes.kt`), ASV-408 | done | #234 |
| ASV-404 | Store the co-op roster as iOS does: player records, the roster read, the write checks and the player-count rule | logic | — | done | #208 |
| ASV-405 | Add, rename, remove and view co-op players, and give the shell the viewed player | logic | ASV-401 (`FarmStore.kt`), ASV-404 | done | #214 |
| ASV-406 | Add the Co-op section to Farm Settings | ui | ASV-403, ASV-405 | done | #238 |
| ASV-407 | Add the player switcher and the Shared badge to the bar, and pop the other tabs on a player switch | ui | ASV-402 (`StardewShell.kt`), ASV-405, ASV-449 (catalog, `ANDROID.md`) | done | #237 |
| ASV-408 | Discover and merge content packs, hide fixture packs, and keep the merged item graph on standard bundles (BACKLOG 5.6, 8.3.8) | logic | — | done | #212 |
| ASV-409 | Apply the current farm's packs, and let the calendar, birthdays, Today and search follow them (BACKLOG 8.2.5) | logic | ASV-405 (`ShellActivity.kt`), ASV-408 | done | #225 |
| ASV-410 | Draw a pack villager's initials avatar where iOS does | ui | ASV-407 (`StardewInitialsAvatar`), ASV-409, ASV-430 (`ItemDetailScreen.kt`) | done | #243 |
| ASV-411 | Put the player switcher on Today and the Villagers screens, give them the shell's farm line, and read friendship in one query (BACKLOG 10.1.8, 10.2.8) | ui | ASV-407, ASV-410 (villager files), ASV-429 (`FarmTodayDataSource.kt`, `TodayRoute.kt`), ASV-441 (`CalendarSort.kt`) | done | #246 |
| ASV-412 | Put the switcher and the Shared badge on the sprint-4 Checklists screens, gate raccoon requests on any player, and give them the shell's farm line (BACKLOG 10.1.8) | ui | ASV-407, ASV-431, ASV-444 (lane order), ASV-441 (`MuseumModel.kt`) | done | #244 |
| ASV-413 | Put the switcher on the sprint-5 Checklists screens, with the shell's farm line and their own title in the first frame (BACKLOG 10.1.8, 11.1.4) | ui | ASV-407, ASV-414, ASV-445, ASV-446, ASV-447 (lane order) | done | #245 |
| ASV-414 | Score Perfection by the highest player on a co-op farm | logic | ASV-405, ASV-441, ASV-448 (perfection files order) | done | #235 |
| ASV-415 | Port FarmCalc's catalog, growth calculator and harvest planner | logic | — | done | #205 |
| ASV-416 | Type the machine recipes and port the profit calculator | logic | ASV-415 | done | #211 |
| ASV-417 | Port the machine chain calculator and best use | logic | ASV-416 | done | #220 |
| ASV-418 | Store plantings as iOS does, and show crops ready on Today | logic | ASV-415 | done | #213 |
| ASV-419 | Port the Crops list model | logic | ASV-415, ASV-418 | done | #216 |
| ASV-420 | Build the Crops list | ui | ASV-400, ASV-419 | done | #229 |
| ASV-421 | Build the crop page and the fruit tree page, and open "Crops details" from the item page | ui | ASV-420 (`CropsRoutes.kt`) | done | #236 |
| ASV-422 | Port the harvest calculator model, and write Artisan and Tiller as iOS does | logic | ASV-416, ASV-417, ASV-418, ASV-419 (`CropsText.kt`), ASV-446 (`SkillsProgress.kt`) | done | #226 |
| ASV-423 | Build the harvest calculator | ui | ASV-421, ASV-422 | done | #249 |
| ASV-424 | Port and build My plantings | ui | ASV-423 (`CropsRoutes.kt`) | done | #251 |
| ASV-425 | Port the to-do rules and the tracker-domain index | logic | — | done | #206 |
| ASV-426 | Store to-dos and notes as iOS does, and add the to-do link | logic | ASV-425 | done | #210 |
| ASV-427 | Port the to-do list, notes list and editor models | logic | ASV-426 | done | #215 |
| ASV-428 | Build Notes & To-dos | ui | ASV-400, ASV-427 | done | #227 |
| ASV-429 | Show to-dos on Today, tick them there and open their editor | ui | ASV-418 (`FarmTodayDataSource.kt`), ASV-426, ASV-428 | done | #242 |
| ASV-430 | Add "Add to to-do" to the item page | ui | ASV-426 | done | #230 |
| ASV-431 | Add "Add to to-do" to the bundle and quest pages | ui | ASV-426, ASV-443, ASV-444 (lane order) | done | #240 |
| ASV-440 | Pin the shell's farmless paths, and fix the list and filter docs (BACKLOG 11.9.5, 11.1.9, 11.9.7, part of 11.10.2) | logic | ASV-400 (`ShellActivityTest.kt`), ASV-401 (`FarmRepositoryRefreshTest.kt`) | done | #221 |
| ASV-441 | One home for the season name and the museum row filter, and the in-game order tests in one file (BACKLOG 11.1.8, 11.6.5, 11.9.11) | logic | ASV-448 (perfection files) | done | #232 |
| ASV-442 | Route the remaining item-sprite lookups through `ItemSprite` (BACKLOG 11.8.1, 11.10.3) | ui | ASV-411 (`TodayRoute.kt`), ASV-412 (quests, museum, shopping-list screens), ASV-441 (`CalendarSort.kt`, the `Season` member) | done | #248 |
| ASV-443 | Fix the sprint-4 page follow-ups: the bundle fallback push, the museum bar title, the Books menu refresh, a citation and nits (BACKLOG 11.1.3, 11.8.9, 11.8.2, 11.10.5, 11.10.6, part of 11.10.2) | ui | — | done | #224 |
| ASV-444 | Make the sprint-4 screen tests able to fail (BACKLOG 11.9.6, 11.9.10, the Books half of 11.9.3) | logic | ASV-443 | done | #231 |
| ASV-445 | Monsters follow-ups: no farm line on the root, the Set kills prompt above the tab strip, a process-wide kills lock, and the monster tests (BACKLOG 11.2.2, 11.2.1 first half, 11.9.1) | ui | — | done | #222 |
| ASV-446 | Serialise the skill stepper on the progress lock, and close the skills test gaps (BACKLOG 11.3.1, 11.9.2) | logic | — | done | #218 |
| ASV-447 | Equipment and achievements follow-ups: the reward route, one achievements decoder, the search rows and the equipment tests (BACKLOG 11.4.1, 11.5.1, 9.3.9, the equipment half of 11.9.3) | logic | — | done | #228 |
| ASV-448 | Perfection follow-ups: a failed load ends in an error, not a blank group; Next best step reads in one query; the Perfection tests (BACKLOG 11.6.1, 11.6.2 second half, 11.9.4, part of 11.10.2) | logic | — | done | #217 |
| ASV-449 | Design-system follow-ups: the tile grid's aspect guard and keys, the icon button in the catalog, the design tests and docs (BACKLOG 11.7.2, 11.8.7, 11.9.12, 11.10.1) | ui | — | done | #219 |
| ASV-450 | Make the search tests able to fail, and fit the `ui` layer check to old-screen tickets (BACKLOG 11.9.8, 11.10.4) | infra | — | done | #233 |
| ASV-451 | Show the sign header on the old screens again (BACKLOG 11.1.5) | ui | ASV-450 (`layers.ui` wording) | done | #239 |
| ASV-452 | Draw pixel art identically on every machine (deterministic nearest-neighbour scaling) (added mid-sprint, design lane; unblocked ASV-421's goldens) | ui | — | done | #241 |
| ASV-453 | Stop `CoopChromeTest` deadlocking on the co-op lock (added mid-sprint; CI hung 45 minutes) | logic | — | done | #247 |
| ASV-454 | Make the Villagers and Notes screen tests wait instead of racing (added mid-sprint; CI flakes) | logic | — | done | #250 |

47 tickets: 32 feature tickets (ASV-400–431), 12 backlog tickets (ASV-440–451) and 3 added mid-sprint by the orchestrator (ASV-452–454). 47 merged (#205 to #251, one PR each, none closed unmerged).

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, PROCESS emulator lock; debug build, "Try the new app"), fresh install (ASV-333 makes the first farm). Restart before any untick, so a persisted tick is shown (BACKLOG 11.9.13's lesson).

1. **Farm → Farms**: "Unnamed Farm · Current" under "Your Farms"; **Add New Farm** → name `Demo`, type Forest → **Submit**; the list shows "Demo Farm" / "Forest Farm"; tap it → **Switch to This Farm**; the hub's Farm Settings subtitle reads "Demo Farm" (screenshot).
2. **Farm Settings**: Day 5, Summer, Year 2; Route Joja; Remixed Bundles on; the Content Packs plank is absent on device (the only bundled pack is a fixture, hidden; the plank and the merge are evidenced by ASV-403's `farm_settings_packs_light` golden and ASV-409's `ContentPackApplierTest`, cited in the demo record). Checklists → Community Center shows the Joja list (screenshot).
3. **Co-op** (Farm Settings): **Add Player** `Sam` → the Players stepper hides, the Co-op plank lists the host and "Sam · Farmhand"; Villagers → **Friendship**: the bar shows the switcher; choose Sam; open Abigail; set 4 hearts; Back; choose the host: Abigail reads 0 hearts (the pushed villager page has no switcher, as iOS `coopScoped` mounts it on roots only); Community Center shows "Shared" and no switcher (screenshots).
4. **Perfection** with Sam viewed and Sam at Farming 10 (Skills): Farmer Level counts Sam's levels (the highest player) whichever player is viewed.
5. **Crops**: season pill "Summer"; Blueberry row → its item page → **Crops details** → its crop page → **Harvest calculator** → Speed-Gro → the harvest dates move; **Add planting** → "Added 1 Blueberry…"; back → **My plantings** "Blueberry ×1 · Ready in N days"; Farm Settings: step the day to the first harvest day → Today lists Blueberry under crops ready (screenshot).
6. **Notes & To-dos**: **Add to-do** `Buy seeds`, due today, Every week → it shows under Today; on the Today tab it shows and ticks; an item page (Parsnip) → **Add to to-do** → "Added"; Checklists → a bundle page and a quest page each add their to-do (screenshot).
7. Item page of Parsnip → **Crops details** opens the Parsnip crop page with the bar's **Report** button ("Crop: Parsnip").
8. Restart the app; every write above persisted. Copy the database (`-wal`, `-shm` too); `sqlite3` lists the rows of steps 1–6 with the domains and ids in LANES "Persisted names" (query and output committed).
9. Old app screens unchanged (D11); the old Crops and Edit Farms screens show their sign headers again (ASV-451) (screenshot).

### Exit demo result: PASS, 9 of 9 steps, on the emulator (step 9's whole-screen D11 judgement needs a human)

**On the emulator** (`Medium_Phone_API_35`, API 35, PROCESS emulator lock taken and released): the debug APK from `origin/master` `4a8b4969` (ASV-424, #251, the last sprint-6a merge), fresh install, seeded only through the app's own UI. All nine steps pass: Demo Farm made and switched to; Farm Settings Day 5 / Summer / Year 2, Joja, remixed, no packs plank, the Joja list; Sam added, the switcher on Friendship, Abigail 4 hearts for Sam and none for the host, Community Center "Shared"; Perfection's Farmer Level 5 / 25 with either player viewed; Blueberry → Crops details → harvest calculator (Speed-Gro moves Harvest 1 from Summer 18 to 16) → Add planting → My plantings → crops ready on Today at Summer 16; a weekly to-do shown and ticked on Today, and to-dos added from Parsnip, Spring Crops Bundle and Robin's Lost Axe; Parsnip's crop page Report subject "Crop: Parsnip"; a cold restart with every write persisted and the `sqlite3` read-back of the `Farm` table and the `coopPlayer`, `friendshipHearts`, `skillLevel`, `plantings`, `professionToggles`, `todo` and `note` rows; the old Crops page (Amaranth: "Information", "Stages") and old Edit Farms ("Your Farms" and "Go Pro to track multiple farms. Never see ads again!") draw their signs again. Evidence: [demo/README.md](demo/README.md) (commands, `uiautomator` read-backs, 29 screenshots, `final-db.txt`). The whole-screen "old app unchanged" (D11) judgement is a human check (BACKLOG 11.9.13).

**Headless pass, same day, same commit** (before the emulator run): each step's Robolectric tests, the new shell's `ShellActivity` routes and Roborazzi goldens verified. Command: `./gradlew -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g -Proborazzi.test.verify=true testDebugUnitTest --tests …` (the 57 classes below, plus a scratch Edit Farms sign check that the emulator run now replaces): `BUILD SUCCESSFUL in 5m 34s`, **571 tests, 0 failures, 0 skipped**.

| Step | Evidence (test classes, tests run) | Result |
|---|---|---|
| 1. Farms: add, list, switch; the hub subtitle | `FarmsScreenTest` 5, `FarmsListModelTest` 10, `FarmStoreFarmsTest` 10, `FarmSwitchPopTest` 2, `FarmsScreenshotTest` 3 | pass |
| 2. Farm Settings: date, route, remixed; packs plank hidden on device; Joja list | `FarmSettingsScreenTest` 7, `FarmSettingsModelTest` 22, `FarmContextWriteTest` 2, `FarmSettingsScreenshotTest` 4 (incl. `farm_settings_packs_light`), `ContentPackApplierTest` 3, `CommunityCenterScreenTest` 16 | pass |
| 3. Co-op: add Sam, switcher on roots only, per-player hearts, Shared badge | `CoopChromeTest` 5, `CoopScreensTest` 3, `ShellPlayerSwitchTest` 3, `CoopPlayersTest` 14, `CoopRosterTest` 20, `CoopProgressStorageTest` 7 | pass |
| 4. Perfection counts the highest player whichever player is viewed | `CoopPerfectionTest` 6, `CoopSprintFiveTest` 7, `PerfectionCalculatorTest` 23 | pass |
| 5. Crops: season pill, crop page, harvest calculator, Add planting, My plantings, crops ready on Today | `CropsScreenTest` 15, `CropPageScreenTest` 17, `HarvestCalculatorScreenTest` 13, `PlantingsScreenTest` 10, `PlantingsModelTest` 9, `PlantingsStoreTest` 13, `FarmTodayDataSourceTest` 27, the crops goldens (`CropsScreenshotTest` 3, `CropPagesScreenshotTest` 6, `HarvestCalculatorScreenshotTest` 2, `PlantingsScreenshotTest` 3) | pass |
| 6. Notes & To-dos; to-dos on Today; "Add to to-do" on the item, bundle and quest pages | `NotesScreenTest` 11, `NotesScreenshotTest` 6, `TodayTodosTest` 3, `TodosListModelTest` 10, `TodoStoreTest` 25, `TodoRulesTest` 12, `TodoLinkTest` 4, `NotesStoreTest` 4, `NotesEditorModelTest` 8, `TrackerDomainIndexTest` 7, `ItemDetailScreenTest` 16, `BundleScreenTest` 18, `QuestDetailScreenTest` 11, Today (`TodayViewModelTest` 41, `TodayScreenTest` 15, `TodayRouteTest` 7, `TodaySectionsTest` 14, `TodayAggregatorTest` 17, two Today screenshot classes 9) | pass |
| 7. Parsnip's item page → **Crops details** opens the crop page with **Report** | `SprintSixRoutesTest` 6, `ChecklistsNavGraphTest` 8, `CropPageScreenTest` (the crop page shows the bar's Report button), `ShellActivityTest` 21, `ShellActivityStartTest` 3 | pass |
| 8. Restart; every write persisted with LANES' domains and ids | the store tests above write and read back through Room in LANES "Persisted names" form (`CoopRosterTest`, `PlantingsStoreTest`, `TodoStoreTest`, `NotesStoreTest`, `FarmStoreFarmsTest`) | pass (the device restart and `sqlite3` read-back: emulator run above) |
| 9. Old screens: sign headers back (ASV-451); the Edit Farms "Go Pro" sign shows again | `SignTextViewTest` 1, `OldScreensBelowActionBarTest` 3; scratch check (inflate `MainActivity`, push `EditFarmsFragment`, not Pro): "Your Farms" sign 1 child, height 119 px; `go_pro_text_view` visible, 1 child, text "Go Pro to track multiple farms. Never see ads again!", height 119 px | pass (old Crops and Edit Farms signs also on the emulator); whole-screen "unchanged" (D11) needs a human check |

**CI:** every sprint-6a PR's head ran the full validate command green on Linux (`build` = success on #205 to #251; #228 and #243 show a cancelled superseded run on their head, and their merge commits `8f1c6ddc`, `a1fd5ed6` ran green on `master`). On `master`, two merge runs failed on test flakes, not on the code merged: `e812430e` (ASV-407: `FarmsListModelTest.testATypeShowsItsNameAndSavesItsStoredString`) and `d17f4085` (ASV-421: `VillagersFarmLineTest.friendship_drawsTheFarmLineInItsFirstFrame`, fixed by ASV-454); every later `master` run is green through `4a8b4969` (run 47358073762).

**Defects:** none blocking. Follow-ups are BACKLOG section 13; the remaining CI flakes are PROCESS "Known CI flakes".

## Closed

Every ticket above is merged: 47 tickets, 47 PRs (#205 to #251; the PR column maps each, from `gh pr list --state merged --json number,title,mergeCommit`), from #205 (ASV-415) to #251 (ASV-424, `4a8b4969`). ASV-452, 453 and 454 were added by the orchestrator mid-sprint (deterministic art scaling to unblock ASV-421's goldens; the `CoopChromeTest` deadlock that hung CI; the villager and notes test races). The Developer decided BACKLOG 11.0.1 on 2026-12-03 (Match iOS), and ASV-448 (#217) shipped it. MATRIX ticks the four S6a-only rows (Farms list and settings, Content packs, Crops, Notes & to-dos); the Co-op row's S6a part is all merged and the row ticks with sprint 6b. Follow-ups: `docs/sprints/BACKLOG.md` section 13.

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| Machines, Animals, Buildings, Import from Save screens (hub rows open Coming soon until then) | Sprint 6b | Split (decision 1). ASV-400 registers their routes as Coming soon so 6b's screen tickets edit only their own route files. |
| The switcher on Crops (and Machines, Animals, Buildings) | Sprint 6b ASV-481 | One ticket mounts it on every S6 screen after they exist. |
| Best use "See all" opening the chain calculator | Sprint 6b ASV-464 | ASV-400 registers `machines/calculator` as Coming soon; ASV-423 pushes it, so the button works and lands on the real screen once 6b ships it. |
| Calendar to-do marks (`AppShellCoordinator.swift:609-618` `todosDue`) | S7 Calendar | The Calendar screen is S7. |
| Goals (`FarmStorage/Goals.swift`) and Today's goal row | S8 Goal Planner | Pro feature. |
| Crop Planner (`cropGrid`, `replantedHarvests`' consumer, `CropPlanCommit`) | S8 | ASV-415 ports `replantedHarvests` (it is FarmCalc and has tests) but nothing calls it. |
| Pack attributions in More → About (`AppShellCoordinator.swift:1210-1211`) | S7 More | The About screen is S7. |
| Check-off sound, review prompt, ad quiet period after a check-off | S8 | As S4/S5. |
| Layout, copy, accessibility polish | S9 | Alpha fence. |

## Decisions taken by agents

| Decision | Why |
|---|---|
| 1. Sprint 6 is split: 6a (44 tickets) holds the foundations every other farm feature needs (routing, farms, co-op, packs, FarmCalc including the chain calculator and best use) plus Crops, Notes and all S6 backlog rows; 6b (36 tickets, after the save-import lane was split at the plan review) holds Machines, Animals, Buildings, save import and the switcher on S6 screens. | The brief's 45–50 cap. Save import needs the co-op roster and farm creation; Machines and Animals need FarmCalc's best use; Buildings' Perfection counts follow ASV-414. Putting the shared logic in 6a lets 6b start in parallel on any lane whose 6a parents merged. |
| 2. One routing ticket (ASV-400) binds all eight Farm hub rows (Fish Ponds already routes), creates a route file per S6 feature with Coming soon placeholders, routes the MACHINE, ANIMAL and UPGRADE search kinds, the item page's "Crops details", and Today's `openCrops` / `openTodo`. Screen tickets then edit only their own route file. | The ASV-240 / ASV-300 pattern: one writer for the shell, hubs and search routing. |
| 3. Every S6 route is registered on **every** tab (a new `ui/farm/FarmNavGraph.kt` `farmDestinations(tab, deps)`, called from each tab's graph as `checklistDestinations` is), with per-entry sources where a page is off its group's graph (DECISIONS A18). The Farm hub rows push `tab/Farm/…`. | The sprint-5 lesson: an every-tab page must never push a route registered on one tab only. iOS pushes Crops from Today (`AppShellCoordinator.swift:639-642`), the crop page from any item page (`:2388-2391`), Buildings from Perfection on Checklists (`:1174-1193`), the to-do editor from Today (`:1381-1386`). Registering everything everywhere removes the whole class of bug (BACKLOG 9.1.1, 11.1.3). |
| 4. ASV-400 writes every S6 saved list id into `ui/design/ListDisplayOptions.kt`'s id record at once (`crops`, `crops.plantings`, `artisan.machines`, `animals.chores`, `animals.roster`, `buildings`, `notes.todos`, `notes.notes`). | Frozen iOS names; one writer (the ASV-339 decision). |
| 5. FarmCalc lives in a new `…/farmcalc/` package. `ProfitCalculator` (recipe lookup, output price, Artisan and Tiller) is one file owned by ASV-416; the chain calculator and best use (ASV-417) are in 6a because Crops' harvest calculator shows best use; Machines and Animals (6b) only read them. | iOS keeps them in one package (`Packages/FarmCalc`); two copies would drift. |
| 6. Artisan and Tiller set from the harvest calculator (and in 6b from the chain calculator and the animal page) are one raw text write each, as iOS does (`HarvestCalculatorModel.swift:171-179`, `TrackerProgress.swift:76-86`), through a new `SkillsProgress.setToggle` under the existing `lockFor(farmId, playerId)`, not through the Skills page's branch rules. | D1: parity. The Skills page keeps its rules; iOS has the same two paths. Not a product question: DECISIONS D1 covers it. |
| 7. A farm that cannot be deleted is the **primary** farm, the one with the lowest id (iOS `SDFarmService.swift:157-161`: `canDelete` is `!isPrimary`, the first farm made by `ensureDefaultFarm`). No confirmation on delete, and no Pro gate on Add New Farm in the new shell. The old Edit Farms screen keeps its own rules (D11). | D1 (iOS has no confirmation and no gate); D7 (Pro benefits are iOS's, which do not include extra farms). |
| 8. The host's progress keeps `playerId = ""` (`ProgressScope.HOST`, ASV-006; corrected from ASV-008 at the sprint close). The host's roster record (its name) is a `coopPlayer` row under entity id `host-<farmId>`; farmhands are `farmhand-<UMID>` (save import) and `player-<UUID>` (added by hand), as iOS (`CoopPlayers.swift:37-46, 250-252`). The viewed player is device-local in `SharedPreferences` under `coop.activePlayerId.<farmId>`; null is the host. | Android farms have a Long key, not iOS's farm UUID (`host-<UUID>`); the farm id is the same role. Everything else is iOS's format. |
| 9. Co-op writes port iOS exactly: a write looks the viewed player up **at write time**, through `CoopPlayers.viewedPlayerId(farmId)` called inside the write for the farm being written (a fresh read of the farm's stored viewed player, resolved against its roster), never the shell's `viewedPlayer.value` (the orchestrator's ruling for ASV-411 to 413 after #237, which overrode this row's first wording; corrected here at the sprint close), as iOS's store does (built with `player = .active(...)`, `SDTrackerProgressService.swift:52-62`; each `update` resolves the player then, `:233-250` → `farmhandID()` `:174-193`). On a player switch the visible screen re-keys on the flow's next emission (its source keyed on the viewed player with `distinctUntilChanged`), as iOS `reloadForPlayerSwitch` replaces it (`AppShellCoop.swift:214-240`), so no stale control survives; like a farm switch, it also pops the other tabs to their roots (ASV-407). | D1 (orchestrator ruling after the round-2 plan review of #204). No new rule: the tests pin the write-time read and the redraw on the next emission. |
| 10. The co-op mounting tickets (ASV-411, 412, 413) also move their screens onto `rememberShellFarmName()` (BACKLOG 10.1.8) and fix the first-frame title (11.1.4). | They edit the same bar on the same files; one owner per file per stage (sprint-5 lesson). |
| 11. Perfection gets both the switcher and the "highest player" counts, as iOS (`AppShellCoop.swift` `CoopScreen.perfection`, `PerfectionProgress.swift:157-173`): the switcher changes whose Stardrops, Shipping and next best step candidates show; the category counts are the highest any player reached. | D1. |
| 12. "Add to to-do" ships only on the three iOS screens: the item page, the bundle page and the quest page (`ItemDetailViewModel.swift:265-280`, `ItemInfoDetailViewController.swift:47-112`, `QuestsViewModels.swift:235-326`). The MATRIX note "Add to to-do deferred on S4 screens" means these. | D1: iOS has none on the other checklist screens. |
| 13. Fixture content packs are hidden; a test passes `includeFixturePacks = true` to the loader. No debug switch shows them in the app. | iOS shows them only under a UI-test launch argument (`AppLaunchCoordinator.swift:210, 299`); Android's UI tests are JVM tests that can pass the flag. |
| 14. Pulled every BACKLOG row whose Sprint column says **S6** (5.6, 8.2.5, 8.3.8, 9.3.9, 10.1.8, 10.2.8, 11.1.2–11.1.6, 11.1.8, 11.1.9, 11.2.1 first half, 11.2.2, 11.3.1, 11.4.1, 11.5.1, 11.6.1, 11.6.2 second half, 11.6.5, 11.7.2, 11.8.1, 11.8.2, 11.8.7, 11.8.9, 11.9.1–11.9.8, 11.9.10–11.9.12, 11.10.1–11.10.6). Rows still marked S2 or S4 (carried since sprint 1–4) are not pulled; they carry to the S7 plan. 11.0.1 was left out at planning because it awaited The Developer; The Developer decided it on 2026-12-03 (Match iOS: the standard bundle set on a remixed farm) and it was folded into ASV-448 (#217), which resolved the row. | The brief: S6-tagged rows only; 11.0.1 excluded by the brief until decided. |
| 15. No question for The Developer. Every fork above is parity (D1), Pro scope (D7), order (D12) or engineering. | PROCESS "Escalation" gate. |
| 16. This orchestrator's share: up to 5 implementers (sprint 5 is closed; PROCESS cap 5), shared with sprint 6b when both run. | PROCESS "Parallelism". |
| 17. Write locks held per instance (`QuestsListModel`, `SecretNotesListModel`, `EquipmentScreenSource`, `BooksModels`, `RaccoonModels`, `FishPondModels`, `PerfectionListModels`, `ui/villagers/FriendshipEdits.kt`; found by `grep "Mutex()"` while planning) break the sprint-5 lesson "a process-wide lock per farm and player". Only `EradicationProgress` is fixed here (ASV-445), because lane CK5 already owns its files for 11.9.1 (a monster page on another tab is a second instance, DECISIONS A18); the rest is BACKLOG 12.1 (S7), with a two-thread test each. | Keeps the CK4 and CK5 lanes to their BACKLOG rows; the others have one writer per screen group today. |
| 18. Every write of the farm row (Farm Settings' date, route, flags and packs; the co-op player count; Next day; sprint 6b's import) goes through ASV-401's `FarmDao.updateContextAtomically`, a fresh read and write in one Room transaction (process-wide through Room's single writer): screens and services call it as `FarmStore.updateContext(farmId) { ctx -> … }`, and sprint 6b's import calls it inside its own transaction (ASV-495), which it joins. Each writer decides from the `ctx` it is handed, never from the context its screen drew, and has a two-thread test that fails without it. | Review of #204 (finding 3): `launchEdit` starts edits undispatched and then hops to `io`, so two taps, a roster add and an import could each overwrite the others' columns. |
| 19. Removing the Pro gate on Add New Farm (decision 7) removes a shipped Android Pro benefit (`EditFarmsFragment.kt:41`, `addFarmMenuItem.isVisible = isPro`) from the new shell; the S8 paywall ticket lists it among the benefits that change at the S9 cut-over. | D7 keeps iOS's benefits; the S8 plan should say so to players. |
