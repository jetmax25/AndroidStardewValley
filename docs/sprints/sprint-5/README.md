# Sprint 5: Checklists hub, part 2

Replaces the last five "Coming soon" rows of the Checklists hub (`ui/shell/ShellHubs.kt` `ShellHubs.checklists` rows 7, 10–13; `ui/checklists/ChecklistsNavGraph.kt` `checklistsTabDestinations` `else` branch) with iOS `MonstersFeature`, `PerfectionFeature`, `SkillsFeature`, `AchievementsFeature` and `EquipmentFeature` at `034ccf35`, and takes every backlog follow-up marked **S5** (sprint-4 section 9, sprint-3 section 10, plus 8.4.5, 8.4.8, 8.7.4), the most player-visible carried row (2.12) and the art cache's check-and-insert race found after the sprint-3 close.

Status lives in each ticket; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md` (A11–A17 above all), `docs/parity/PROCESS.md` (screen rules, known CI flakes). Lanes and shared files: [LANES.md](LANES.md). Persisted tracker domains are the exact iOS names; all nine are already in `farm/ProgressScope.kt`'s scope table.

Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/` and `app/src/test/java/com/pickledgames/stardewvalleyguide/` to `test/…/`. "About N lines" in a ticket is the Kotlin it should take (main + tests), as the S4 close-outs counted it.

## Goal

Every Checklists hub row opens its iOS screen on the new shell; global search opens monster, skill/profession and achievement results on their pages; the item page's "Equipment details" opens the equipment page; the sprint-4 review follow-ups are closed or deliberately deferred.

## Tickets

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-300 | Bind the sprint-5 rows, every-tab pages, search kinds and "Equipment details" in the Checklists nav graph | ui | — | done | #156 |
| ASV-301 | Type the monster and kill-goal tables, and store kills and claimed rewards | logic | — | done | #158 |
| ASV-302 | Port the kill goals, monster list and monster page models | logic | ASV-301 | done | #168 |
| ASV-303 | Build the Monsters root and the Kill goals list | ui | ASV-300, ASV-302 | done | #178 |
| ASV-304 | Build the Monster list and the monster page | ui | ASV-303 (`MonstersRoutes.kt`) | done | #189 |
| ASV-305 | Type the skills tables, and store levels, professions and mastery as iOS does | logic | — | done | #157 |
| ASV-306 | Port the Skills root, skill page and Mastery list models | logic | ASV-305 | done | #167 |
| ASV-307 | Build the Skills root and the skill page with its profession cards | ui | ASV-300, ASV-306 | done | #180 |
| ASV-308 | Build the Mastery list | ui | ASV-307 (`SkillsRoutes.kt`) | done | #190 |
| ASV-309 | Port Perfection's shared counts: fish species, dishes cooked, museum donations, recipes crafted | logic | — | done | #160 |
| ASV-310 | Type the achievements table, count the achievement goals, and port the list and page models | logic | ASV-309 | done | #175 |
| ASV-311 | Build the Achievements list and the achievement page | ui | ASV-300, ASV-310 | done | #184 |
| ASV-312 | Type the five equipment tables, store owned flags, and port the equipment catalog | logic | — | done | #155 |
| ASV-313 | Port the Equipment root, collection list and item page models | logic | ASV-312 | done | #166 |
| ASV-314 | Port the weapon comparison and the Compare weapons model | logic | ASV-312 | done | #165 |
| ASV-315 | Build the Equipment root, the five collection lists and the item page | ui | ASV-300, ASV-313 | done | #177 |
| ASV-316 | Build Compare weapons | ui | ASV-314, ASV-315 (`EquipmentRoutes.kt`), ASV-331 (session pill redraw) | done | #185 |
| ASV-317 | Type the Perfection tables, and store stardrops and shipped items | logic | — | done | #161 |
| ASV-318 | Port the Perfection calculator: category counts, summary, overall and other checklists | logic | ASV-301, ASV-305, ASV-309, ASV-317 | done | #176 |
| ASV-319 | Port the Stardrops and Shipping Collection list models | logic | ASV-309, ASV-317 | done | #174 |
| ASV-353 | Port the Perfection next best step | logic | ASV-318 | done | #183 |
| ASV-320 | Build the Perfection screen and its screen group | ui | ASV-300, ASV-353 | done | #191 |
| ASV-321 | Build the Stardrops and Shipping Collection lists inside the Perfection group | ui | ASV-319, ASV-320 (`PerfectionRoutes.kt`, the group holder) | done | #194 |
| ASV-330 | Register the Checklists-only pages on every tab that can push them (BACKLOG 9.1.1) | ui | ASV-300 (`ChecklistsNavGraph.kt`), ASV-331 (`CraftingListScreen.kt`) | done | #172 |
| ASV-331 | Redraw the filter sheet when a session filter changes, and drop Crafting's pill-key workaround (BACKLOG 9.1.2) | ui | — | done | #162 |
| ASV-332 | Keep a list's scroll position on Back when its rows arrive after the screen (BACKLOG 9.1.9, 10.1.3) | ui | ASV-331 (`StardewTrackerList.kt`) | **todo** (never dispatched, no PR; see Closed) | — |
| ASV-333 | Create the first farm when the new shell opens on a farmless database (BACKLOG 9.1.6, 10.1.7) | logic | ASV-300 (`ShellActivityTest.kt`) | done | #173 |
| ASV-334 | Fix the sprint-4 page parity notes: fish bar, duplicate location key, remixed slots, note sprite, Joja kinds, caught set (BACKLOG 9.1.3, 9.1.4, 9.1.10–9.1.12, 9.3.2) | ui | — | done | #164 |
| ASV-335 | Fix the two known CI flakes, tighten the legendary-fish golden, and correct the Robolectric comments (BACKLOG 9.2.1, 9.2.6, 9.2.8, 8.7.4) | infra | ASV-334 (`fish_detail_legendary_light.png`), ASV-342 (`PROCESS.md`) | done | #170 |
| ASV-336 | Move the villager tests onto `RoomTestDb` and the heart event page onto `rememberToggleThenGoBack` (BACKLOG 9.2.2, 9.2.3, 10.3.2, 10.3.3) | ui | ASV-335 (`PROCESS.md`; file order only) | done | #179 |
| ASV-337 | Make the sprint-4 tests discriminate and pin the missing order and empty paths (BACKLOG 9.2.4, 9.2.5, 9.2.7) | ui | ASV-334 (`ShoppingListScreen` tests and the Community Center goldens; file order only) | done | #181 |
| ASV-338 | One in-game order, one season title and one money pattern (BACKLOG 9.3.1) | logic | ASV-334 (`FishingModel.kt`) | done | #171 |
| ASV-339 | Tidy the sprint-4 comments, dead token, warnings, golden notes, row "Details" style and saved list ids (BACKLOG 9.3.3–9.3.7, 9.3.10) | ui | ASV-330, ASV-337, ASV-338 | done | #193 |
| ASV-340 | Make the search row classes internal and fold `SearchText`'s second distance loop (BACKLOG 8.4.5, 8.4.8) | logic | — | done | #169 |
| ASV-341 | Keep the old screens below the action bar on API 35 (BACKLOG 2.12) | ui | — | done | #163 |
| ASV-342 | Make the art cache's "already decoded?" check and its in-flight insert one atomic step (new; known CI flake) | logic | — | done | #159 |
| ASV-343 | Draw a row tag's template icon black in Light and white in Dark, as iOS does, and tidy the art cache's job (BACKLOG 10.1.1, 10.2.3) | ui | ASV-342 (`StardewArt.kt`), ASV-348 (gifts and villager goldens, lane V order) | done | #201 |
| ASV-344 | Keep Schedule's filters across a tab switch and drop its filter mirror (BACKLOG 10.1.4, 10.2.4) | ui | ASV-331, ASV-336 (lane order) | done | #186 |
| ASV-345 | Add the detail header's badge and show "Can be married" on the villager page (BACKLOG 10.1.5) | ui | ASV-347 (lane order) | done | #195 |
| ASV-346 | Give pushed screens the shell's farm name so the bar's farm line draws in the first frame, starting with Today (BACKLOG 10.1.6) | ui | ASV-333 (`ShellActivity.kt`) | done | #182 |
| ASV-347 | Load the villager gifts off the main thread and read heart events in one query (BACKLOG 10.2.1, 10.2.5) | logic | ASV-344 (lane order) | done | #192 |
| ASV-348 | One item-sprite helper for Cooking, Community Center and Gifts (BACKLOG 10.2.2) | ui | ASV-339, ASV-351 (lane order) | done | #199 |
| ASV-349 | Add the "villager, no gifts" tile form and move the Villagers grid onto the shared tile grid (BACKLOG 10.2.6) | ui | ASV-345 (`ANDROID.md`, catalog) | done | #196 |
| ASV-350 | Remove the villager dead code, close the villager test gaps and list the sprint-3 goldens (BACKLOG 10.2.7, 10.3.1, 10.3.4, 10.4.1) | ui | ASV-349 (`ANDROID.md`) | done | #197 |
| ASV-351 | Add the bar's Report button and show it on the villager, schedule and heart event pages (BACKLOG 10.1.2) | ui | ASV-350 (`ANDROID.md`, catalog, lane order) | done | #198 |
| ASV-352 | Show the bar's Report button on the fish, museum, dish and bundle pages (BACKLOG 10.1.2) | ui | ASV-351, ASV-348 (`CookingDetailScreen.kt`, `BundleScreen.kt`), ASV-335 and ASV-339 (fish and Community Center files, goldens) | done | #200 |

46 tickets: 23 feature tickets (ASV-300–321, ASV-353), 23 backlog tickets (ASV-330–352). 45 merged (#155 to #201, one PR each; #187 and #188 were closed unmerged duplicates of #183 and #184); ASV-332 was never dispatched (see Closed).

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, PROCESS emulator lock; debug build, "Try the new app" → Checklists), on a fresh install (ASV-333 makes the first farm):

1. **Monsters** → Kill goals: "Slimes" row → **+10** twice, then **Set kills** `1000` → the row reads "1000 / 1000 · Reward ready at the Guild"; tick "Reward claimed" (screenshot). Back → **Monster list** → Green Slime → "Where it spawns" lists The Mines floors; a drop chip opens its item (screenshot).
2. **Skills** → Farming → step to level 5 → choose **Tiller** → step to 10 → choose **Artisan**; back on the root the Farming row reads "Level 10 · Tiller, Artisan" and the card "Farmer level 5" (screenshot). Mastery row → turn **Relevant now** off in Sort & filter → five rows, none with a box (not every skill at 10); step Combat, Fishing, Foraging and Mining to 10 → every row has a box (screenshot).
3. **Achievements**: "Achievements, 0 of 39"; tick **Greenhorn** → "1 of 39"; its page shows the Reward plank (screenshot).
4. **Equipment** → Weapons → tick Galaxy Sword → root "Weapons 1 / 62 owned"; **Compare weapons** → pick Galaxy Sword and Lava Katana → the Damage row marks Galaxy Sword's cell "Best" (mean 70 against Lava Katana's 59.5, `Weapons.json` 60–80 and 55–64) and not Lava Katana's, and no cell is marked by colour alone (screenshot).
5. **Perfection**: 11 category rows; Obelisks, Golden Clock, Golden Walnuts read "Unavailable" (deferred, decisions below); Farmer Level reads "25 / 25" after step 2's last stepping (all five at 10); untick Slimes' "Reward claimed" in Monsters → Monster Slayer still reads "1 / 12" (it counts kills reached, not claims); Stardrops → tick one → back → "1 / 7" (screenshot).
6. Global search: `slime` → the Green Slime result opens its page; `tiller` → the Farming page; `greenhorn` → the achievement page, each on the searched tab. An item page of Galaxy Sword → **Equipment details** opens the equipment page.
7. Restart the app; every write above persisted. Copy the database (`-wal`, `-shm` too); `sqlite3` lists the rows of steps 1–5 with the domains and ids in LANES "Persisted names" (query and output committed).
8. Villagers → Abigail → the bar's **Report** button opens the mail composer with the subject naming "Villager: Abigail"; Fishing → a fish page shows the same button (ASV-351, 352). Villagers → a villager → **Schedule**: pick Fall, Tuesday, Rain; switch to Today and back: the same filters show (ASV-344). A marriage candidate's page shows the heart after the name (ASV-345) (screenshot).
9. Old app screens unchanged (D11), and on API 35 the old Edit Farms list's first farm is visible and tappable (ASV-341) (screenshot).

### Exit demo result: PASS, 9 of 9 steps

Run 2 December 2026 on `Medium_Phone_API_35` (API 35), debug APK from `origin/master` `4de440f9` (ASV-343, #201, the last sprint-5 merge), fresh install, under the PROCESS emulator lock (released, emulator stopped). Farm seeded only through the app's own UI; no purchase, no mail sent. Evidence: [demo/README.md](demo/README.md) (commands, `uiautomator` read-backs, 30 screenshots, `final-db.txt`).

| Step | Result |
|---|---|
| Seed: "Try the new app" first on a fresh install makes farm 1 itself (ASV-333) | pass (`1\|Unnamed\|Standard\|1\|spring\|1\|communityCenter` before the old app ever ran) |
| 1. Monsters: Slimes +10 twice, Set kills 1000, "1000 / 1000 · Reward ready at the Guild", Reward claimed; Green Slime "Where it spawns" lists The Mines floors; the Amethyst drop chip opens its item | pass |
| 2. Skills: Farming "Level 10 · Tiller, Artisan", "Farmer level 5"; Mastery (Show all) five rows, no box; all five at 10, every row has a box | pass |
| 3. Achievements "0 of 39" → "1 of 39"; Greenhorn page shows the Reward plank | pass |
| 4. Equipment "Weapons, 1 / 62 owned"; Compare: Galaxy Sword's Damage cell "best", Lava Katana's not | pass; **"no cell marked by colour alone": needs a human device check** (the cell carries the word "Best" and an outline in the screenshot) |
| 5. Perfection: 11 rows, Obelisks / Golden Clock / Golden Walnuts "Unavailable", Farmer Level 25 / 25, Monster Slayer still 1 / 12 after unticking the claim, Stardrops 1 / 7 | pass |
| 6. Search `slime`, `tiller`, `greenhorn` open their pages on the searched tab; Galaxy Sword → **Equipment details** opens the equipment page | pass |
| 7. Cold restart: every write persisted; `sqlite3` rows match LANES "Persisted names" | pass (`claimed.slimes` absent because step 5 unticked it; no `mastery`, `mines`, `shipped` rows because the demo writes none; so a claimed row persisting across a restart is not shown, BACKLOG 11.9.13) |
| 8. Report button on Abigail (subject "Stardew Guide: Incorrect info — Villager: Abigail") and on a fish page; Schedule Fall / Tue / Rain kept across Today and back; heart after a marriage candidate's name | pass (composer opened and backed out of) |
| 9. Old screens unchanged; on API 35 the old Edit Farms first farm is visible and opens its edit dialog (ASV-341) | pass; whole-screen "unchanged" judgement **needs a human device check** |

**Validate command** on `4de440f9`: Gradle `BUILD SUCCESSFUL` (assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest).

**Defects:** none blocking. Non-blocking observations filed in BACKLOG section 11: Kill goals and skill-page TalkBack labels (11.2.5, 11.3.3, need a TalkBack device check), "Good Ol' Cap" and Galaxy Sword item data (`spriteKey`/category null in the iOS tables, 11.5.3, 11.4.3), "Golden Clock" / "Gold Clock" wording (11.6.4).

## Closed

45 of 46 tickets merged, one PR each (#155 to #201; the PR column maps each, from `gh pr list --state merged --json number,title,mergeCommit`), from #155 (ASV-312) to #201 (ASV-343). **ASV-332** (scroll position on Back, BACKLOG 9.1.9 and 10.1.3) had no PR at the close: `ListScrollRestoreTest` does not exist on `master`. Its Status stays `todo`; it carries as BACKLOG 11.1.1 for the next plan. The five S5 MATRIX rows are ticked (ASV-332 is not part of any of them). Exit demo evidence and result: [demo/README.md](demo/README.md). Follow-ups: `docs/sprints/BACKLOG.md` section 11, including one product question awaiting The Developer's decision (11.0.1, the Perfection "Community Center Bundles" count on a remixed farm).

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| Perfection's Obelisks and Golden Clock counts and their "Buildings" route (iOS `PerfectionFeature.swift:131-134, 171-175, 181-182`, `AppShell/PerfectionCounts.swift:49-52`, `AppShellCoordinator.swift:1174-1193`) | S6 Buildings (noted on that MATRIX row) | The `building` domain has no Android writer or screen until S6. Android uses iOS's nil-count mechanism ("Unavailable", left out of the overall, `PerfectionProgress.swift:65-69`), which iOS itself never reaches for these with the bundled tables: a deferral, not parity. |
| Perfection's Golden Walnuts count and its "Ginger Island" route (`AppShell/PerfectionCounts.swift:26-57` `IslandCounter`) | S7 Ginger Island (noted on that MATRIX row) | Same deferral; `walnuts` / `parrotUnlocks` arrive with the Island feature. |
| Monster page's Mines rows opening the Cave Guide floor (`MonstersViewModels.swift:348-353`, `AppShellCoordinator.swift:560-565`) | S7 Cave guide (noted on that MATRIX row) | Until then the rows take no tap, exactly iOS's behaviour when `showCaveFloor` is nil (`:351`). The Cave Guide is also the `mines`/`deepestFloor` writer. |
| Co-op: per-player switchers on Monsters, Skills, Achievements, Equipment, Perfection (`AppShellCoop.swift:39-55`) and Perfection's "highest player" rule (`PerfectionProgress.swift:162-173`) | S6 co-op | As in S4: the host (viewing) player. |
| Save-import writes (kills, mastery, shipped: `SaveImportMapping+Pipeline.swift:93, 114, 142, 221-225, 348-354`) | S6 Save import | — |
| Perfection's widget, milestones and Goal Planner consumers (`AppShellCoordinator.swift:92-93`, `PerfectionMilestones.swift`, `AppShellGoalPlanner.swift:181, 269-293`) | S8 | Pro features. |
| Two-column / adaptive columns (Compare weapons' picker, Perfection at regular width) | S9 tablet | D5. |
| Check-off sound, review prompt, ad quiet period after a check-off | S8 | As S4. |

## Decisions taken by agents

| Decision | Why |
|---|---|
| One routing ticket (ASV-300) binds all five rows, every every-tab page, the three search kinds and Equipment's `domainRoute` in one edit of `ChecklistsNavGraph.kt`, creating one route file per feature with Coming soon placeholders; screen tickets then edit only their own route file. | The ASV-240 pattern: one writer for the nav graph, screens in parallel. |
| Every S5 table is typed in its feature's own file through `GuideData.typedTable` (`guidedata/GuideData.kt:96`); no S5 ticket edits `guidedata/GuideData.kt` or `Rows.kt`. | ASV-120's seam; keeps `guidedata/` out of the lanes. The search-only rows (`ProgressSearchRows.kt`, `WorldSearchRows.kt`) stay as they are; ASV-340 makes them internal. |
| Perfection's Obelisks, Golden Clock and Golden Walnuts are "Unavailable" until S6/S7 store their domains; the overall re-weights over tracked categories with iOS's nil-count mechanism. | A deferral, not parity (iOS counts 0/4, 0/1, 0/130 there): D12 order (Farm S6, Explore S7) puts the writers later. The new shell stays behind the debug switch until S9 (D11), so no player sees the partial overall; the S6 / S7 MATRIX rows name the work. |
| Achievements and Perfection share one counting file, `perfection/PerfectionCounting.kt` (ASV-309). | iOS `AchievementProgressProvider.swift:27-43` reuses `PerfectionCounting`; two copies of "72 fish" would drift. |
| `achievement/{id}` is an every-tab route from ASV-300, so Equipment's "Reward for" row (ASV-315) does not wait on the Achievements screens. | iOS `AppShellCoordinator.swift:1003-1010` pushes the achievement page from the equipment page, which item detail opens on any tab. |
| "Not reached yet" on monsters reads `mines`/`deepestFloor` as iOS does, though nothing on Android writes it before S7. | D1: same rule; a fresh iOS farm reads the same 0 until its Cave Guide is used. |
| The profession card, the kill-goal stepper chips and the comparison table are feature-local composables (`ui/skills`, `ui/monsters`, `ui/equipment`), not `ui/design` components. Only the villager-lane backlog tickets edit `ComponentCatalog.kt` / `ANDROID.md`: ASV-345 → ASV-349 → ASV-350 → ASV-351. | Each feature composable has one user; keeps the catalog out of the feature lanes. |
| Pulled every BACKLOG row whose Sprint column says S5 (9.x, 8.4.5, 8.4.8, 8.7.4), and 2.12. Rows still marked S2/S4 (carried by the S4 close note) are not tagged S5 and stay, re-noted as carrying to the S6 plan. | The brief: S5-tagged rows; 2.12 is the most player-visible carried row (a player on API 35 cannot edit their first farm, D11). |
| BACKLOG section 10 (sprint-3 follow-ups, merged with #153 as `6111042` during planning) is planned in full: its S5 rows become ASV-343–352 or fold into ASV-332, 333 and 336. 10.1.2 is widened to the S4 pages iOS also reports from: iOS installs a "Report" bar button on every pushed `ReportableScreen` (`CoreUI/Patterns/ReportableScreen.swift:5-8`, `AppShellCoordinator.swift:2822-2825, 2855`): villager, schedule, event, fish, museum, dish and bundle pages (`ReportAndReviewTests.swift:132-160`). ASV-351 builds the button and the S3 pages, ASV-352 the S4 pages. iOS's gift detail has no route (SVG-486, `ReportAndReviewTests.swift:127-130`) and a Gifts tile opens the item page, which already reports, so no gift page is added. 10.2.5's second half (the friendship models' per-villager flows) stays in BACKLOG as 10.2.8; ASV-346's migration of the other screens as 10.1.8. | The coordinator's request after #153 merged; plan review of #154 (finding 1). |
| ASV-342 (art cache race) is a new ticket, not a BACKLOG row: the coordinator found it after the sprint-3 close. Its test is on the PROCESS known-flake list, owned by ASV-342, until it merges. | Coordinator, 2026-12-02. |
| `ui/villagers/**` is free (sprint 3 closed); the villager tickets run as one serial lane V (336 → 344 → 347 → 345 → 349 → 350 → 351 → 348, then 343) because most touch `VillagerDetailScreen.kt`, `ScheduleScreen.kt`, `ANDROID.md` or the catalog. | PROCESS: two tickets that edit one file never run at once. |
| ASV-320 creates the Perfection screen group: a nested graph whose entry holds `PerfectionSourceHolder` (one `PerfectionSource`, ASV-318), remembered once per screen (A14). ASV-319's list models take that source's trackers as parameters, so the lists (ASV-321) read and write through the same source and the Perfection screen's counts follow a tick at once. | DECISIONS A14; plan review of #154. |
| ASV-339 writes every S5 saved list id into `ListDisplayOptions.kt`'s id record at once (they are frozen iOS names), so no S5 model ticket edits that file. | One writer; 9.3.10's point is that the record lists every key. |
| This orchestrator's share: up to 5 implementers (sprints 3 and 4 are closed; PROCESS cap 5). | PROCESS "Parallelism". |
| No `ESCALATE`: every fork above is parity (D1), order (D12) or engineering. | DECISIONS covers them. |
