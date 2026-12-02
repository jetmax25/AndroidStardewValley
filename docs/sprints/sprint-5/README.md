# Sprint 5: Checklists hub, part 2

Replaces the last five "Coming soon" rows of the Checklists hub (`ui/shell/ShellHubs.kt` `ShellHubs.checklists` rows 7, 10–13; `ui/checklists/ChecklistsNavGraph.kt` `checklistsTabDestinations` `else` branch) with iOS `MonstersFeature`, `PerfectionFeature`, `SkillsFeature`, `AchievementsFeature` and `EquipmentFeature` at `034ccf35`, and takes every backlog follow-up marked **S5** (sprint-4 section 9, sprint-3 section 10, plus 8.4.5, 8.4.8, 8.7.4), the most player-visible carried row (2.12) and the art cache's check-and-insert race found after the sprint-3 close.

Status lives in each ticket; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md` (A11–A17 above all), `docs/parity/PROCESS.md` (screen rules, known CI flakes). Lanes and shared files: [LANES.md](LANES.md). Persisted tracker domains are the exact iOS names; all ten are already in `farm/ProgressScope.kt`'s scope table.

Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/` and `app/src/test/java/com/pickledgames/stardewvalleyguide/` to `test/…/`. "About N lines" in a ticket is the Kotlin it should take (main + tests), as the S4 close-outs counted it.

## Goal

Every Checklists hub row opens its iOS screen on the new shell; global search opens monster, skill/profession and achievement results on their pages; the item page's "Equipment details" opens the equipment page; the sprint-4 review follow-ups are closed or deliberately deferred.

## Tickets

| Ticket | Title | Layer | Depends on |
|--------|-------|-------|------------|
| ASV-300 | Bind the sprint-5 rows, every-tab pages, search kinds and "Equipment details" in the Checklists nav graph | ui | — |
| ASV-301 | Type the monster and kill-goal tables, and store kills and claimed rewards | logic | — |
| ASV-302 | Port the kill goals, monster list and monster page models | logic | ASV-301 |
| ASV-303 | Build the Monsters root and the Kill goals list | ui | ASV-300, ASV-302 |
| ASV-304 | Build the Monster list and the monster page | ui | ASV-303 (`MonstersRoutes.kt`) |
| ASV-305 | Type the skills tables, and store levels, professions and mastery as iOS does | logic | — |
| ASV-306 | Port the Skills root, skill page and Mastery list models | logic | ASV-305 |
| ASV-307 | Build the Skills root and the skill page with its profession cards | ui | ASV-300, ASV-306 |
| ASV-308 | Build the Mastery list | ui | ASV-307 (`SkillsRoutes.kt`) |
| ASV-309 | Port Perfection's shared counts: fish species, dishes cooked, museum donations, recipes crafted | logic | — |
| ASV-310 | Type the achievements table, count the achievement goals, and port the list and page models | logic | ASV-309 |
| ASV-311 | Build the Achievements list and the achievement page | ui | ASV-300, ASV-310 |
| ASV-312 | Type the five equipment tables, store owned flags, and port the equipment catalog | logic | — |
| ASV-313 | Port the Equipment root, collection list and item page models | logic | ASV-312 |
| ASV-314 | Port the weapon comparison and the Compare weapons model | logic | ASV-312 |
| ASV-315 | Build the Equipment root, the five collection lists and the item page | ui | ASV-300, ASV-313 |
| ASV-316 | Build Compare weapons | ui | ASV-314, ASV-315 (`EquipmentRoutes.kt`), ASV-331 (session pill redraw) |
| ASV-317 | Type the Perfection tables, and store stardrops and shipped items | logic | — |
| ASV-318 | Port the Perfection calculator and the next best step | logic | ASV-301, ASV-305, ASV-309, ASV-317 |
| ASV-319 | Port the Stardrops and Shipping Collection list models | logic | ASV-309, ASV-317 |
| ASV-320 | Build the Perfection screen | ui | ASV-300, ASV-318 |
| ASV-321 | Build the Stardrops and Shipping Collection lists | ui | ASV-319, ASV-320 (`PerfectionRoutes.kt`) |
| ASV-330 | Register the Checklists-only pages on every tab that can push them (BACKLOG 9.1.1) | ui | ASV-300 (`ChecklistsNavGraph.kt`) |
| ASV-331 | Redraw the filter sheet when a session filter changes, and drop Crafting's pill-key workaround (BACKLOG 9.1.2) | ui | — |
| ASV-332 | Keep a list's scroll position on Back when its rows arrive after the screen (BACKLOG 9.1.9, 10.1.3) | ui | ASV-331 (`StardewTrackerList.kt`) |
| ASV-333 | Create the first farm when the new shell opens on a farmless database (BACKLOG 9.1.6, 10.1.7) | logic | — |
| ASV-334 | Fix the sprint-4 page parity notes: fish bar, duplicate location key, remixed slots, note sprite, Joja kinds, caught set (BACKLOG 9.1.3, 9.1.4, 9.1.10–9.1.12, 9.3.2) | ui | — |
| ASV-335 | Fix the two known CI flakes, tighten the legendary-fish golden, and correct the Robolectric comments (BACKLOG 9.2.1, 9.2.6, 9.2.8, 8.7.4) | infra | — |
| ASV-336 | Move the villager tests onto `RoomTestDb` and the heart event page onto `rememberToggleThenGoBack` (BACKLOG 9.2.2, 9.2.3, 10.3.2, 10.3.3) | infra | ASV-335 (`PROCESS.md`; file order only) |
| ASV-337 | Make the sprint-4 tests discriminate and pin the missing order and empty paths (BACKLOG 9.2.4, 9.2.5, 9.2.7) | infra | ASV-334 (`ShoppingListScreen` tests and the Community Center goldens; file order only) |
| ASV-338 | One in-game order, one season title and one money pattern (BACKLOG 9.3.1) | logic | ASV-334 (`FishingModel.kt`) |
| ASV-339 | Tidy the sprint-4 comments, dead token, warnings, golden notes, row "Details" style and saved list ids (BACKLOG 9.3.3–9.3.7, 9.3.10) | ui | ASV-330, ASV-337, ASV-338 |
| ASV-340 | Make the search row classes internal and fold `SearchText`'s second distance loop (BACKLOG 8.4.5, 8.4.8) | logic | — |
| ASV-341 | Keep the old screens below the action bar on API 35 (BACKLOG 2.12) | ui | — |
| ASV-342 | Make the art cache's "already decoded?" check and its in-flight insert one atomic step (new; known CI flake) | logic | — |
| ASV-343 | Tint template art as iOS does in light mode, and tidy the art cache's job (BACKLOG 10.1.1, 10.2.3) | ui | ASV-342 (`StardewArt.kt`) |
| ASV-344 | Keep Schedule's filters across a tab switch and drop its filter mirror (BACKLOG 10.1.4, 10.2.4) | ui | ASV-331, ASV-336 (lane order) |
| ASV-345 | Add the detail header's badge and show "Can be married" on the villager page (BACKLOG 10.1.5) | ui | ASV-347 (lane order) |
| ASV-346 | Draw the bar's farm line in the first frame (BACKLOG 10.1.6) | ui | — |
| ASV-347 | Load the villager gifts off the main thread and read heart events in one query (BACKLOG 10.2.1, 10.2.5) | logic | ASV-344 (lane order) |
| ASV-348 | One item-sprite helper for Cooking, Community Center and Gifts (BACKLOG 10.2.2) | ui | ASV-339, ASV-350 (lane order) |
| ASV-349 | Add the "villager, no gifts" tile form and move the Villagers grid onto the shared tile grid (BACKLOG 10.2.6) | ui | ASV-345 (`ANDROID.md`, catalog) |
| ASV-350 | Remove the villager dead code, close the villager test gaps and list the sprint-3 goldens (BACKLOG 10.2.7, 10.3.1, 10.3.4, 10.4.1) | ui | ASV-349 (`ANDROID.md`) |

43 tickets: 22 feature tickets (ASV-300–321), 21 backlog tickets (ASV-330–350).

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, PROCESS emulator lock; debug build, "Try the new app" → Checklists), on a fresh install (ASV-333 makes the first farm):

1. **Monsters** → Kill goals: "Slimes" row → **+10** twice, then **Set kills** `1000` → the row reads "1000 / 1000 · Reward ready at the Guild"; tick "Reward claimed" (screenshot). Back → **Monster list** → Green Slime → "Where it spawns" lists The Mines floors; a drop chip opens its item (screenshot).
2. **Skills** → Farming → step to level 5 → choose **Tiller** → step to 10 → choose **Artisan**; back on the root the Farming row reads "Level 10 · Tiller, Artisan" and the card "Farmer level 5" (screenshot). Mastery row → list "Claimed" with no boxes (not every skill at 10).
3. **Achievements**: "Achievements, 0 of 39"; tick **Greenhorn** → "1 of 39"; its page shows the Reward plank (screenshot).
4. **Equipment** → Weapons → tick Galaxy Sword → root "Weapons 1 / 62 owned"; **Compare weapons** → pick Galaxy Sword and Lava Katana → the table marks "Best" cells (screenshot).
5. **Perfection**: 11 category rows; Obelisks, Golden Clock, Golden Walnuts read "Unavailable" (deferred, decisions below); Farmer Level reads "5 / 25" from step 2; Monster Slayer "1 / 12" from step 1; Stardrops → tick one → back → "1 / 7" (screenshot).
6. Global search: `slime` → the Green Slime result opens its page; `tiller` → the Farming page; `greenhorn` → the achievement page, each on the searched tab. An item page of Galaxy Sword → **Equipment details** opens the equipment page.
7. Restart the app; every write above persisted. Copy the database (`-wal`, `-shm` too); `sqlite3` lists the rows of steps 1–5 with the domains and ids in LANES "Persisted names" (query and output committed).
8. Villagers → a villager → **Schedule**: pick Fall, Tuesday, Rain; switch to Today and back: the same filters show (ASV-344). A marriage candidate's page shows the heart after the name (ASV-345) (screenshot).
9. Old app screens unchanged (D11), and on API 35 the old Edit Farms list's first farm is visible and tappable (ASV-341) (screenshot).

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| Perfection's Obelisks and Golden Clock counts and their "Buildings" route (iOS `PerfectionTrackers.swift:132-134, 172-175`, `AppShellCoordinator.swift:1174-1193`) | S6 Buildings | The `building` domain has no Android writer or screen until S6; iOS's own rule shows a category with no count as "Unavailable" and leaves it out of the overall (`PerfectionProgress.swift:67-69`). |
| Perfection's Golden Walnuts count and its "Ginger Island" route (`AppShell/PerfectionCounts.swift:26-57` `IslandCounter`) | S7 Ginger Island | Same rule; `walnuts` / `parrotUnlocks` arrive with the Island feature. |
| Monster page's Mines rows opening the Cave Guide floor (`MonstersViewModels.swift:348-353`, `AppShellCoordinator.swift:560-565`) | S7 Cave guide | Until then the rows take no tap, exactly iOS's behaviour when `showCaveFloor` is nil (`:351`). The Cave Guide is also the `mines`/`deepestFloor` writer. |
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
| Perfection's Obelisks, Golden Clock and Golden Walnuts are "Unavailable" until S6/S7 store their domains; the overall re-weights over tracked categories as iOS does. | iOS's own nil-count rule (`PerfectionProgress.swift:67-69`), D12 order (Farm S6, Explore S7). The new shell stays behind the debug switch until S9 (D11), so no player sees the partial overall. |
| Achievements and Perfection share one counting file, `perfection/PerfectionCounting.kt` (ASV-309). | iOS `AchievementProgressProvider.swift:27-43` reuses `PerfectionCounting`; two copies of "72 fish" would drift. |
| `achievement/{id}` is an every-tab route from ASV-300, so Equipment's "Reward for" row (ASV-315) does not wait on the Achievements screens. | iOS `AppShellCoordinator.swift:1003-1010` pushes the achievement page from the equipment page, which item detail opens on any tab. |
| "Not reached yet" on monsters reads `mines`/`deepestFloor` as iOS does, though nothing on Android writes it before S7. | D1: same rule; a fresh iOS farm reads the same 0 until its Cave Guide is used. |
| The profession card, the kill-goal stepper chips and the comparison table are feature-local composables (`ui/skills`, `ui/monsters`, `ui/equipment`), not `ui/design` components. Only the backlog tickets ASV-345 and ASV-349 edit `ComponentCatalog.kt` / `ANDROID.md` (in that order, then ASV-350's doc list). | Each feature composable has one user; keeps the catalog out of the feature lanes. |
| Pulled every BACKLOG row whose Sprint column says S5 (9.x, 8.4.5, 8.4.8, 8.7.4), and 2.12. Rows still marked S2/S4 (carried by the S4 close note) are not tagged S5 and stay, re-noted as carrying to the S6 plan. | The brief: S5-tagged rows; 2.12 is the most player-visible carried row (a player on API 35 cannot edit their first farm, D11). |
| BACKLOG section 10 (sprint-3 follow-ups, merged with #153 as `6111042` during planning) is planned in full: its S5 rows become ASV-343–350 or fold into ASV-332, 333 and 336. 10.1.2 ("Report incorrect info" on the villager pages) gets no ticket: at `034ccf35` iOS has it on the item page only (`AppShellCoordinator.swift:2450-2453` is its only caller), so Android matches; the MATRIX notes are corrected. | The coordinator's request after #153 merged; the brief's "pull every S5 row"; D1 for 10.1.2. |
| ASV-342 (art cache race) is a new ticket, not a BACKLOG row: the coordinator found it after the sprint-3 close. Its test is on the PROCESS known-flake list, owned by ASV-342, until it merges. | Coordinator, 2026-12-02. |
| `ui/villagers/**` is free (sprint 3 closed); the villager tickets run as one serial lane V (336 → 344 → 347 → 345 → 349 → 350 → 348) because most touch `VillagerDetailScreen.kt`, `ScheduleScreen.kt`, `ANDROID.md` or the catalog. | PROCESS: two tickets that edit one file never run at once. |
| ASV-339 writes every S5 saved list id into `ListDisplayOptions.kt`'s id record at once (they are frozen iOS names), so no S5 model ticket edits that file. | One writer; 9.3.10's point is that the record lists every key. |
| This orchestrator's share: up to 5 implementers (sprints 3 and 4 are closed; PROCESS cap 5). | PROCESS "Parallelism". |
| No `ESCALATE`: every fork above is parity (D1), order (D12) or engineering. | DECISIONS covers them. |
