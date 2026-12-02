# ASV-311: Build the Achievements list and the achievement page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-300, ASV-310 |

**Parity row:** `docs/parity/MATRIX.md` → Achievements
**iOS reference (at `034ccf35`):** `Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsFeature.swift:57-66, 105-148` (list title "Achievements" + farm line; row → page; reload on appear and farm change), `AchievementsViews.swift:33-39` (tracker list), 75-110 (page: header, Done row whose box and row both toggle, "Requirement" plank + card, progress card, "Reward" plank with hat rows opening the item; page stays open after a toggle); `AppShellCoordinator.swift:2217-2222` (search → page); tests `AchievementsScreenTests.swift` (accessibility labels, toggles, hat taps).

## Scope

- `ui/achievements/AchievementsListScreen.kt`: `StardewTrackerList` with plank "Achievements, N of 39", search "Search achievements", rows with trailing count and "Computed" badge; box → `launchEdit { toggle }` (stays); row → `achievement/{id}` on the same tab.
- `ui/achievements/AchievementDetailScreen.kt`: bar = name + farm line; header; Done row ("24 / 30 · Computed"; box and row toggle, page stays, A12); Requirement card; progress card; Reward plank of hat rows (sprite by item id) opening the item, or plain text.
- `ui/achievements/AchievementsRoutes.kt` (ASV-300's): `achievements` and `achievement/{id}` render these; group holder remembered (A14); the page on another tab (search, Equipment's "Reward for") uses its own source.

## Out of scope

- Equipment's "Reward for" link (ASV-315 pushes ASV-300's route).

## Acceptance criteria

- [ ] `AchievementsScreenTest` (`RoomTestDb`): "Achievements, 0 of 39"; tick Greenhorn → "1 of 39"; Greenhorn's row opens `achievement/greenhorn`; on the page ticking Done keeps the page (`currentRoute()` unchanged) and Back shows the list's box ticked; with 24 fish caught "Ol' Mariner" shows "Computed" (threshold 24) and "Master Angler" "24 / 72"; a Reward hat opens `item/<hat id>`; search `achievement:greenhorn` on Explore opens the page there.
- [ ] Goldens `achievements_list_{light,dark}`, `achievement_detail_light` (Gourmet Chef: two hats).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/achievements/{AchievementsListScreen,AchievementDetailScreen}.kt` (new), `…/ui/achievements/AchievementsRoutes.kt`; tests `test/…/ui/achievements/{AchievementsScreenTest,AchievementsScreenshotTest}.kt`, goldens. About 450 lines.
