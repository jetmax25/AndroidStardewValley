# ASV-311: Build the Achievements list and the achievement page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-300, ASV-310 |

**Parity row:** `docs/parity/MATRIX.md` → Achievements
**iOS reference (at `034ccf35`):** `Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsFeature.swift:57-66, 105-148` (list title "Achievements" + farm line; row → page; reload on appear and farm change), `AchievementsViews.swift:33-39` (tracker list), 75-110 (page: header, Done row whose box and row both toggle, "Requirement" plank + card, progress card, "Reward" plank with hat rows opening the item; page stays open after a toggle); `AppShellCoordinator.swift:2217-2222` (search → page); tests `AchievementsScreenTests.swift` (accessibility labels, toggles, hat taps).

## Scope

- `ui/achievements/AchievementsListScreen.kt`: `StardewTrackerList` with plank "Achievements, N of 39", search "Search achievements", rows with trailing count and "Computed" badge; box → `launchEdit { toggle }` (stays); row → `achievement/{id}` on the same tab.
- `ui/achievements/AchievementDetailScreen.kt`: bar = name + farm line; header; Done row ("24 / 30 · Computed"; box and row toggle, page stays, A12); Requirement card; progress card; Reward plank of hat rows (sprite by item id) opening the item, or plain text.
- `ui/achievements/AchievementsRoutes.kt` (ASV-300's): `achievements` and `achievement/{id}` render these; group holder remembered (A14); the page on another tab (search, Equipment's "Reward for") uses its own source.

## Out of scope

- Equipment's "Reward for" link (ASV-315 pushes ASV-300's route).

## Acceptance criteria

- [x] `AchievementsScreenTest` (`RoomTestDb`): "Achievements, 0 of 39"; tick Greenhorn → "1 of 39"; Greenhorn's row opens `achievement/greenhorn`; on the page ticking Done keeps the page (`currentRoute()` unchanged) and Back shows the list's box ticked; with 24 fish caught "Ol' Mariner" shows "Computed" (threshold 24) and "Master Angler" "24 / 72"; a Reward hat opens `item/<hat id>`; search `achievement:greenhorn` on Explore opens the page there.
- [x] Goldens `achievements_list_{light,dark}`, `achievement_detail_light` (Gourmet Chef: two hats).
- [x] Amendment (ASV-300/310 reviews): an achievement id the table does not hold follows iOS. From search, `achievement/{id}` (the every-tab route) draws the Achievements list on the searched tab, whose rows push only every-tab pages (`AppShellCoordinator.swift:2217-2222`); from the list's own row, `AchievementsRoutes.page` is null and nothing is pushed (`AchievementsFeature.swift:63-66`). Tests `searchingAnUnknownAchievement_showsTheListOnTheSearchedTab_whoseRowsOpenPagesThere`, `anUnknownIdFromTheList_pushesNothing`. Equipment's "Reward for" (`AppShellCoordinator.swift:1005-1009`) is not covered here: `EquipmentPageScreen.kt` pushes `achievement(tab, id)` directly, unreachable with an unknown id today because Equipment reads ids from the same table; follow-up in BACKLOG (orchestrator): "`EquipmentCatalog` reads the typed `AchievementsTables` so ids always exist".
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `AchievementsRoutes.page(tab, id, source)` returns the page route or null; the list's row uses it. Equipment's "Reward for" (ASV-315) pushes `achievement(tab, id)` directly; making its ids always exist is a BACKLOG follow-up (review of #184). | One place carries iOS's "`makeDetail` is nil, push nothing" rule (amendment); `achievement(tab, id)` stays the search route, whose unknown id shows the list. |
| The every-tab page draws `AchievementsListScreen` in place for an unknown id (as `QuestDetailScreen` does), not a pushed list route. | iOS pushes `makeAchievementsScreen` on the opener's stack; the hub route is Checklists-only, so the every-tab route is the only one search may push (amendment, PROCESS screen rules). |
| The hats draw no sprite: `(H)18`, `(H)35`, `(H)61` and every reward hat have no `spriteKey` in `Items.json`. The row keeps the blank frame (`showsSprite = true`). | iOS `ItemSpriteLookup` draws nothing for an item with no `spriteKey` (binding note); the frame keeps the title aligned as iOS's `showsImage: true`. |
| The hats' `spriteKey` is looked up in `GuideData.itemGraph()` from the page, not added to `AchievementsSource`. | The source is ASV-310's file; the graph is cached, so this is a lookup. Ready for when hats get art. |
| Out-of-Files edits: the comment on `ChecklistsRoutes.searchRoute` (`ChecklistsNavGraph.kt`, comment only, per the amendment) and one test, `theHandFlagIsStoredPerPlayer`, in ASV-310's `AchievementsModelsTest.kt` (the optional per-player check, `AchievementsProgress.kt:30/33`). After the #184 review: the `scope` KDoc of `AchievementsListModel` in `AchievementsModels.kt` (KDoc only). | Both were asked for by the ASV-300/310 reviews; the test belongs with the progress model, not a screen test. |

## Close-out

Files: `…/ui/achievements/AchievementsListScreen.kt`, `…/ui/achievements/AchievementDetailScreen.kt` (new), `…/ui/achievements/AchievementsRoutes.kt` (nested graph `tab/Checklists/achievements/group` + `AchievementsSourceHolder` + `rememberAchievementsSource`, A14); comment in `…/ui/checklists/ChecklistsNavGraph.kt`; tests `test/…/ui/achievements/AchievementsScreenTest.kt` (8 tests), `AchievementsScreenshotTest.kt` (3 goldens), one test in `test/…/achievements/AchievementsModelsTest.kt`; goldens `achievements_list_light.png`, `achievements_list_dark.png`, `achievement_detail_light.png`. With 24 fish caught the plank reads "2 of 39" (Fisherman, threshold 10, also computes). Planned: `…/ui/achievements/{AchievementsListScreen,AchievementDetailScreen}.kt` (new), `…/ui/achievements/AchievementsRoutes.kt`; tests `test/…/ui/achievements/{AchievementsScreenTest,AchievementsScreenshotTest}.kt`, goldens. About 450 lines.
