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
| Today | `TodayFeature` | — | S2 | ASV-121, ASV-122, ASV-123, ASV-124, ASV-125, ASV-126, ASV-127, ASV-128, ASV-134, ASV-135, ASV-136 (crops ready, special orders, to-dos and goals stay empty until S4/S6/S8 wire them) | [x] |
| Universal item detail + Report incorrect info | `ItemDetailFeature` | — | S2 | ASV-120, ASV-129, ASV-130, ASV-131, ASV-132, ASV-133 | [x] |
| Global search | `SearchFeature` | per-screen search | S2 | ASV-137, ASV-138, ASV-139, ASV-140, ASV-141, ASV-142, ASV-143 | [x] |
| **Villagers (S3)** | | | | | |
| Villagers grid + detail (marriage, children) | `VillagersFeature` | basic | S3 | ASV-160, ASV-161, ASV-164, ASV-165, ASV-166, ASV-167, ASV-168, ASV-169, ASV-170, ASV-175, ASV-177, ASV-178, ASV-179 ("show on map" moved to the S7 Map + pins row; Report incorrect info → BACKLOG 10.1.2) | [x] |
| Gifts (+ gave today) | `GiftsFeature` | basic | S3 | ASV-161, ASV-164, ASV-169, ASV-171 | [x] |
| Birthdays | `BirthdaysFeature` | basic | S3 | ASV-164, ASV-172 | [x] |
| Heart events | `EventsFeature` | data only | S3 | ASV-162, ASV-173 (search results open the event page; Report incorrect info → BACKLOG 10.1.2) | [x] |
| Schedules | `ScheduleFeature` | — | S3 | ASV-163, ASV-174 (Report incorrect info → BACKLOG 10.1.2) | [x] |
| Friendship tracker | `FriendshipFeature` | tab name only (`FriendshipsFragment.kt` hosts villagers/gifts/birthdays) | S3 | ASV-161, ASV-175, ASV-176 | [x] |
| **Checklists (S4–S5)** | | | | | |
| Community Center (remixed, Joja, shopping list, slots) | `CommunityCenterFeature` | basic | S4 | | [ ] |
| Museum | `MuseumFeature` | basic | S4 | | [ ] |
| Fishing | `FishingFeature` | basic | S4 | | [ ] |
| Cooking | `CookingFeature` | — | S4 | | [ ] |
| Crafting (+ craft-from-materials) | `CraftingFeature` | — | S4 | | [ ] |
| Quests + special orders | `QuestsFeature` | — | S4 | | [ ] |
| Secret notes + lost books | `SecretNotesFeature` | lost books only | S4 | | [ ] |
| Raccoon requests, books, fish ponds | `ExtrasFeature` | — | S4 | | [ ] |
| Monsters + eradication | `MonstersFeature` | — | S5 | | [ ] |
| Perfection calculator | `PerfectionFeature` | — | S5 | | [ ] |
| Skills, professions, mastery | `SkillsFeature` | — | S5 | | [ ] |
| Achievements | `AchievementsFeature` | — | S5 | | [ ] |
| Equipment (+ compare weapons) | `EquipmentFeature` | — | S5 | | [ ] |
| **Farm (S6)** | | | | | |
| Farms list, farm settings (date, type, route, remixed, island, players, packs) | `FarmCreationFeature` | edit farms | S6 | | [ ] |
| Co-op players, per-player/shared progress | `FarmStorage/CoopPlayers.swift`, `ProgressScope.swift` | — | S6 | | [ ] |
| Content packs toggle | `GuideData/Resources/Packs`, SVG-543 | — | S6 | | [ ] |
| Save import (file picker) | `SaveImport`, `SaveImportFeature` | — | S6 | | [ ] |
| Crops (profit, my plantings, fruit trees, best use) | `CropsFeature`, `FarmCalc` | basic | S6 | | [ ] |
| Machines / artisan | `ArtisanFeature` | — | S6 | | [ ] |
| Animals + chores | `AnimalsFeature` | — | S6 | | [ ] |
| Buildings, tools, renovations | `BuildingsFeature` | — | S6 | | [ ] |
| Notes & to-dos | `NotesFeature` | — | S6 | | [ ] |
| **Explore (S7)** | | | | | |
| Map + pins (+ "Show on map" on the villager detail, moved from the Villagers row at Sprint 3 close; BACKLOG 5.11) | `MapFeature`, `AppShellCoordinator.swift` `villagerMapFocus` | — | S7 | | [ ] |
| Ginger Island | `IslandFeature` | — | S7 | | [ ] |
| Cave guide | `CaveGuideFeature` | — | S7 | | [ ] |
| Calendar + festivals | `CalendarFeature` | — | S7 | | [ ] |
| Shops | `ShopsFeature` | — | S7 | | [ ] |
| More (feedback, privacy, sound, about/credits) | `MoreFeature` | — | S7 | | [ ] |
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
