# iOS parity matrix

Source of truth for "done" (D2). iOS paths are in `StardewValleyGuide` at `034ccf35`. A row is ticked by the orchestrator in the sprint-close PR once the tickets that ship it on the new Compose shell are merged to `master` (PROCESS "Shared status files").

| Area | iOS source | Android today | Sprint | Ticket(s) | Done |
|---|---|---|---|---|---|
| **Foundation** | | | | | |
| CI + toolchain | — | none | S1 | ASV-001 | [x] |
| Dead code, release signing | — | — | S1 | ASV-002 | [x] |
| Compose + design system | `Packages/CoreUI`, `docs/design-system/` | AppCompat Views | S1 | ASV-003, ASV-009 | [x] |
| Guide data tables | `Packages/GuideData/Resources/*.json` | 8 raw JSON | S1 | ASV-004 | [x] |
| Sprites | `StardewValleyGuide/StardewValleyGuide/Assets/*.xcassets` | ~930 drawables | S1 | ASV-005, ASV-105 (the 93 wiki sprites replaced, DECISIONS A6) | [x] |
| Farm model, per-farm trackers, migration | `Packages/FarmStorage` | Room v4 `Farm` | S1 | ASV-008, ASV-006 | [x] |
| 5-tab shell behind debug switch | `Packages/AppShell` | 4-tab fragnav | S1 | ASV-007 | [x] |
| **Shell content (S2)** | | | | | |
| Today | `TodayFeature` | — | S2 | ASV-121, ASV-122, ASV-123, ASV-124, ASV-125, ASV-126, ASV-127, ASV-128, ASV-134, ASV-135, ASV-136 (crops ready wired in S6a by ASV-418, #213, and to-dos by ASV-429, #242; goals stay empty until S8; special orders under way were wired in S4 by ASV-251) | [x] |
| Universal item detail + Report incorrect info | `ItemDetailFeature` | — | S2 | ASV-120, ASV-129, ASV-130, ASV-131, ASV-132, ASV-133 | [x] |
| Global search | `SearchFeature` | per-screen search | S2 | ASV-137, ASV-138, ASV-139, ASV-140, ASV-141, ASV-142, ASV-143 | [x] |
| **Villagers (S3)** | | | | | |
| Villagers grid + detail (marriage, children) | `VillagersFeature` | basic | S3 | ASV-160, ASV-161, ASV-164, ASV-165, ASV-166, ASV-167, ASV-168, ASV-169, ASV-170, ASV-175, ASV-177, ASV-178, ASV-179 ("show on map" moved to the S7 Map + pins row; Report incorrect info shipped in S5 by ASV-351, #198) | [x] |
| Gifts (+ gave today) | `GiftsFeature` | basic | S3 | ASV-161, ASV-164, ASV-169, ASV-171 | [x] |
| Birthdays | `BirthdaysFeature` | basic | S3 | ASV-164, ASV-172 | [x] |
| Heart events | `EventsFeature` | data only | S3 | ASV-162, ASV-173 (search results open the event page; Report incorrect info shipped in S5 by ASV-351, #198) | [x] |
| Schedules | `ScheduleFeature` | — | S3 | ASV-163, ASV-174 (Report incorrect info shipped in S5 by ASV-351, #198) | [x] |
| Friendship tracker | `FriendshipFeature` | tab name only (`FriendshipsFragment.kt` hosts villagers/gifts/birthdays) | S3 | ASV-161, ASV-175, ASV-176 | [x] |
| **Checklists (S4–S5)** (S5 rows share: routing, every-tab pages and search kinds ASV-300 (#156); the S5 backlog tickets ASV-330 to 352 (#159 to #203) ship no row of their own. S4 rows share: Checklists nav graph and routes ASV-200, ASV-240; sort menu, menu button, stats block ASV-208 to 210; tracker list, fact and stepper cards ASV-241 to 243; test infrastructure ASV-262, 263, 266. Deferred on every S4 screen, as the tickets say: the co-op player chip and co-op scoping (S6), "Add to to-do" (S6 Notes & to-dos), save-import writes (S6), check-off sound, review prompt and ad quiet period (S8), two-column / beside-the-list layouts on wide screens (S9)) | | | | | |
| Community Center (remixed, Joja, shopping list, slots) | `CommunityCenterFeature` | basic | S4 | ASV-201, ASV-202, ASV-203, ASV-204, ASV-209, ASV-211, ASV-212, ASV-213, ASV-214, ASV-264, ASV-265 (switching a farm to the Joja route is Farm settings, S6; Report incorrect info on the detail page shipped in S5 by ASV-352, #200) | [x] |
| Museum | `MuseumFeature` | basic | S4 | ASV-205, ASV-215, ASV-216 (Report incorrect info on the detail page shipped in S5 by ASV-352, #200) | [x] |
| Fishing | `FishingFeature` | basic | S4 | ASV-206, ASV-210, ASV-217, ASV-218 (Report incorrect info on the detail page shipped in S5 by ASV-352, #200) | [x] |
| Cooking | `CookingFeature` | — | S4 | ASV-207, ASV-208, ASV-219, ASV-220 (Report incorrect info on the detail page shipped in S5 by ASV-352, #200) | [x] |
| Crafting (+ craft-from-materials) | `CraftingFeature` | — | S4 | ASV-244, ASV-245, ASV-246, ASV-247 | [x] |
| Quests + special orders | `QuestsFeature` | — | S4 | ASV-248, ASV-249, ASV-250, ASV-251 (Today's "special orders under way"), ASV-252, ASV-253 | [x] |
| Secret notes + lost books | `SecretNotesFeature` | lost books only | S4 | ASV-254, ASV-255 | [x] |
| Raccoon requests, books, fish ponds | `ExtrasFeature` | — | S4 | ASV-256, ASV-257, ASV-258, ASV-259, ASV-260, ASV-261 (the raccoon gate "any player did The Giant Stump" is S6 co-op) | [x] |
| Monsters + eradication | `MonstersFeature` | — | S5 | ASV-300 (#156), ASV-301 (#158), ASV-302 (#168), ASV-303 (#178), ASV-304 (#189) (the monster page's Mines rows open the Cave Guide floor, shipped in S7b by ASV-570, #369, with the `mines` writer by ASV-562, #346; co-op player switcher S6; save-import kills S6) | [x] |
| Perfection calculator | `PerfectionFeature` | — | S5 | ASV-300 (#156), ASV-309 (#160), ASV-317 (#161), ASV-318 (#176), ASV-319 (#174), ASV-320 (#191), ASV-321 (#194), ASV-353 (#183) (the "Community Center Bundles" row counts the standard bundle set on a remixed farm, as iOS: The Developer's decision of 2026-12-03, BACKLOG 11.0.1, shipped in S6a by ASV-448, #217; Obelisks and Golden Clock counted from the Buildings checklist in S6b by ASV-473, #273, Golden Walnuts counted from the walnut tracker in S7b by ASV-589, #366, which also opens Ginger Island from that row; co-op "highest player" shipped in S6a by ASV-414, #235; widget, milestones and Goal Planner S8) | [x] |
| Skills, professions, mastery | `SkillsFeature` | — | S5 | ASV-300 (#156), ASV-305 (#157), ASV-306 (#167), ASV-307 (#180), ASV-308 (#190) (co-op player switcher S6; save-import mastery S6) | [x] |
| Achievements | `AchievementsFeature` | — | S5 | ASV-300 (#156), ASV-309 (#160), ASV-310 (#175), ASV-311 (#184) (co-op player switcher S6) | [x] |
| Equipment (+ compare weapons) | `EquipmentFeature` | — | S5 | ASV-300 (#156), ASV-312 (#155), ASV-313 (#166), ASV-314 (#165), ASV-315 (#177), ASV-316 (#185) (co-op player switcher S6; two-column Compare weapons picker S9) | [x] |
| **Farm (S6, split into S6a and S6b: `docs/sprints/sprint-6a/`, `sprint-6b/`)** (S6a's ASV-400 binds every Farm hub row, every-tab farm route, the MACHINE / ANIMAL / UPGRADE search kinds and "Crops details" for all rows below; S6a's backlog tickets ASV-440 to 451 and the mid-sprint ASV-452 to 454 ship no row of their own; #205 to #251; sprint 6b #252 to #291) | | | | | |
| Farms list, farm settings (date, type, route, remixed, island, players, packs) | `FarmCreationFeature` | edit farms | S6a | ASV-400 (#207), ASV-401 (#209), ASV-402 (#223), ASV-403 (#234), ASV-406 (#238, the Co-op section) (packs plank needs ASV-408, #212; Import from Save shipped in S6b by ASV-486, #290) | [x] |
| Co-op players, per-player/shared progress | `FarmStorage/CoopPlayers.swift`, `ProgressScope.swift` | — | S6a, S6b | ASV-404 (#208), ASV-405 (#214), ASV-406 (#238), ASV-407 (#237), ASV-411 (#246), ASV-412 (#244), ASV-413 (#245), ASV-414 (#235), ASV-453 (#247, test) (S6a, all merged; the row ticks with S6b: roster, Farm Settings Co-op, switcher and Shared badge on every S2–S5 screen, Perfection's highest player, the raccoon any-player gate); ASV-480 (#289), ASV-481 (#282), ASV-482 (#277), ASV-484 (#280), ASV-487 (#291), ASV-496 (#260, one viewed-player helper, DECISIONS A20), ASV-497 (#264, Artisan and Tiller flipped under the lock) (S6b: co-op save import, the switcher on Crops, Machines, Animals, Buildings; all merged at the sprint-6b close; open follow-ups BACKLOG 13.1.6 and 13.3.1, S7) | [x] |
| Content packs toggle | `GuideData/Resources/Packs`, SVG-543 | — | S6a | ASV-403 (#234), ASV-408 (#212), ASV-409 (#225), ASV-410 (#243) (attributions in More → About: shipped in S7a by ASV-518, #325) | [x] |
| Save import (file picker) | `SaveImport`, `SaveImportFeature` | — | S6b | ASV-474 (#254), ASV-475 (#262), ASV-476 (#266), ASV-477 (#281), ASV-478 (#285), ASV-479 (#284), ASV-480 (#289), ASV-482 (#277), ASV-483 (#271), ASV-484 (#280), ASV-485 (#287), ASV-486 (#290), ASV-487 (#291), ASV-488 (#267), ASV-489 (#279), ASV-490 (#263), ASV-491 (#286), ASV-492 (#288), ASV-493 (#283), ASV-494 (#252), ASV-495 (#257), ASV-498 (#278, the reader hardened against Android's name interning) (both iOS picks: a folder, or `SaveGameInfo` plus the farm file; no "Open with" entry; milestone re-baseline S8) | [x] |
| Crops (profit, my plantings, fruit trees, best use) | `CropsFeature`, `FarmCalc` | basic | S6a | ASV-415 (#205), ASV-416 (#211), ASV-417 (#220), ASV-418 (#213), ASV-419 (#216), ASV-420 (#229), ASV-421 (#236), ASV-422 (#226), ASV-423 (#249), ASV-424 (#251), ASV-452 (#241, deterministic art scaling for the crop goldens) (Today's crops ready: ASV-418; best use "See all" lands on the chain calculator, S6b ASV-464, #274; the switcher S6b ASV-481, #282; `cropGrid` and the Crop Planner S8) | [x] |
| Machines / artisan | `ArtisanFeature` | — | S6b | ASV-460 (#253), ASV-461 (#258), ASV-462 (#269), ASV-463 (#261), ASV-464 (#274) (FarmCalc's profit, chain and best-use maths: S6a ASV-416, ASV-417) | [x] |
| Animals + chores | `AnimalsFeature` | — | S6b | ASV-460 (#253), ASV-465 (#259), ASV-466 (#268), ASV-467 (#275), ASV-468 (#276) | [x] |
| Buildings, tools, renovations (+ Perfection's Obelisks and Golden Clock counts and their "Buildings" route, deferred by S5 ASV-318 / ASV-320) | `BuildingsFeature` | — | S6b | ASV-469 (#255), ASV-470 (#265), ASV-471 (#270), ASV-472 (#272), ASV-473 (#273) (Perfection's Obelisks and Golden Clock) | [x] |
| Notes & to-dos | `NotesFeature` | — | S6a | ASV-425 (#206), ASV-426 (#210), ASV-427 (#215), ASV-428 (#227), ASV-429 (#242, Today's to-dos), ASV-430 (#230), ASV-431 (#240) ("Add to to-do" on the item, bundle and quest pages, the three iOS screens; calendar to-do marks shipped in S7a by ASV-505, #326, and ASV-506, #334; goals S8) | [x] |
| **Explore (S7, split into S7a and S7b: `docs/sprints/sprint-7a/`, `sprint-7b/`)** | | | | | |
| Map + pins (+ "Show on map" on the villager detail, moved from the Villagers row at Sprint 3 close; BACKLOG 5.11) | `MapFeature`, `AppShellCoordinator.swift` `villagerMapFocus` | — | S7a | S7a: ASV-500 (#295, routing), ASV-520 (#294), ASV-521 (#302), ASV-522 (#318), ASV-523 (#324), ASV-524 (#333, "Show on map" on the villager and forage item pages, BACKLOG 5.11) (all merged at the sprint-7a close; exit demo step 7) | [x] |
| Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320) (co-op switcher, iOS `coopScoped`, `CoopScreen.GINGER_ISLAND`, `AppShellCoordinator.swift:520` at `034ccf35`) | `IslandFeature` | — | S7b | S7b: ASV-580 (#345), ASV-581 (#350), ASV-582 (#357), ASV-583 (#349), ASV-584 (#348), ASV-585 (#358), ASV-586 (#364), ASV-587 (#368), ASV-588 (#370), ASV-589 (#366, Perfection's Golden Walnuts); routing S7a ASV-500 (#295) (all merged at the sprint-7b close; exit demo steps 6 to 9) | [x] |
| Cave guide (+ the monster page's Mines rows open their floor, and the `mines`/`deepestFloor` writer, deferred by S5 ASV-304) (co-op chrome: Shared badge, iOS `coopScoped`, `CoopScreen.CAVE_GUIDE`, `AppShellCoordinator.swift:476` at `034ccf35`) | `CaveGuideFeature` | — | S7b | S7b: ASV-560 (#344), ASV-561 (#347), ASV-562 (#346, the `mines` writer), ASV-563 (#351), ASV-564 (#356), ASV-565 (#360), ASV-566 (#352), ASV-567 (#361), ASV-568 (#355), ASV-569 (#367), ASV-570 (#369, the monster page's Mines rows), ASV-571 (#371), ASV-572 (#354), ASV-573 (#363), ASV-574 (#372), ASV-575 (#353), ASV-576 (#359), ASV-577 (#365), ASV-578 (#373), ASV-579 (#374), ASV-590 (#362, teardown lock check); routing S7a ASV-500 (#295) (all merged at the sprint-7b close; exit demo steps 1 to 5, 8 and 9) | [x] |
| Calendar + festivals (co-op chrome: Shared badge, iOS `AppShellCoop.swift:69`, `ProgressScope.swift:91`; `CoopScreen.CALENDAR`, `AppShellCoordinator.swift:580` at `034ccf35`) | `CalendarFeature` | — | S7a | S7a: ASV-500 (#295, routing, Today's festival, festival search), ASV-501 (#297), ASV-502 (#307), ASV-503 (#319), ASV-504 (#317), ASV-505 (#326), ASV-506 (#334), ASV-507 (#337), ASV-508 (#340), ASV-509 (#341) (Shared badge: `festivalBring` is shared, sprint-7a README decision 4) (all merged at the sprint-7a close; exit demo steps 2 to 4 and 8) | [x] |
| Shops | `ShopsFeature` | — | S7a | S7a: ASV-500 (#295, routing, shop search), ASV-510 (#320), ASV-511 (#327), ASV-512 (#332), ASV-513 (#335), ASV-514 (#338) (all merged at the sprint-7a close; exit demo steps 4 and 5) | [x] |
| More (feedback, privacy, sound, about/credits) | `MoreFeature` | — | S7a | S7a: ASV-500 (#295, routing), ASV-515 (#321), ASV-516 (#309), ASV-517 (#313), ASV-518 (#325), ASV-519 (#331) (pack attributions in ASV-516/518; the Privacy section ships behind its consent hook, absent until S8 fills it, as iOS when `privacyOptions` is nil; Pro settings and the UMP privacy form S8; the sound is stored now and played in S8) (all merged at the sprint-7a close; exit demo step 6) | [x] |
| **Pro (S8)** | | | | | |
| Paywall + Pro benefits, grandfathering | `PurchasesFeature`, `CoreKit/ProEntitlement.swift`, `PurchaseManager.swift` | Pro = ad-free | S8 | | [ ] |
| Ads rules + UMP consent | `AdManager.swift` | banner + interstitial | S8 | | [ ] |
| Review prompt policy | `ReviewPromptPolicy.swift` | every 3rd launch | S8 | | [ ] |
| Goal planner | `GoalPlannerFeature` | — | S8 | | [ ] |
| Crop / layout planner | `FarmPlannerFeature` | — | S8 | | [ ] |
| Reminders (notifications) | `AppShell/AppShellReminders.swift` | — | S8 | | [ ] |
| Widgets (Glance) | `StardewGuideWidgets`, `WidgetSupport` | — | S8 | | [ ] |
| Auto Backup | (replaces iCloud sync) | — | S8 | | [ ] |
| **Reach (S9)** | | | | | |
| 6 languages | `*.xcstrings` | en only | S9 | | [ ] |
| Tablet / foldable two-pane | `AppShell/SplitShell.swift` | portrait only | S9 | | [ ] |
| Offline assistant | `AssistantFeature`, `GuideKnowledge` | — | S9 | | [ ] |
| Cut-over: new shell default, old screens removed | — | — | S9 | | [ ] |
| Catch-up vs latest iOS `master` | — | — | S9 | | [ ] |
| **Skipped (D5)** | | | | | |
| Siri / App Intents | `StardewValleyGuide/StardewValleyGuide/Intents` | — | — | n/a | n/a |
| iCloud sync | `SyncReconciler.swift` | — | — | replaced by Auto Backup | n/a |
