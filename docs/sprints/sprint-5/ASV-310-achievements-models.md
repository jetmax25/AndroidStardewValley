# ASV-310: Type the achievements table, count the achievement goals, and port the list and page models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-309 |

**Parity row:** `docs/parity/MATRIX.md` → Achievements
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDAchievements.swift:6-51`, `PipelineRows.swift:1637-1661` (row; unknown platform or goal kind drops the row); `Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsRows.swift:32-77` (completed = computed or hand-ticked; count not capped; target shown only with a count; "Computed" badge), `AchievementsProgress.swift:9-40` (domain `achievement`; a computed completion never writes), `AchievementsViewModels.swift:12-28` (list id `achievements`, "Search achievements", plank "Achievements, N of 39"; sort and show-completed only), 67-76 (box toggles the hand flag; row opens the page), 87-152 (page: Done row "24 / 30 · Computed", requirement, "Progress: X / Y" + ". Computed from your checklists.", Reward hats, a hat the item graph lacks is text); `Packages/AppShell/Sources/AppShell/AchievementProgressProvider.swift:27-43` (fish, dishes, museum, crafted counted; quests, money, friendship, crops, other → none); tests `AchievementsViewModelTests.swift`.

## Scope

Under `…/achievements/` (new package):

- `AchievementsRows.kt`: `AchievementRow` (id, name, inGameOrder, platform, requirement, rewardHatItemIds, metric {kind, threshold}) via `typedTable("Achievements", …)`; unknown platform or kind drops the row; every kind iOS decodes is kept, `skillsMaxed` included (no bundled row uses it, but a future one must not be dropped where iOS keeps it).
- `AchievementsProgress.kt`: `DOMAIN = "achievement"` (per-player; test on `ProgressScope.of`); toggle = `FarmStore.toggleCompleted` (a check-off).
- `AchievementCounter.kt`: for a metric kind, the count from `PerfectionCounting` (ASV-309): fish species, dishes cooked, museum donations, crafted recipes (`completedIds(crafting).count`, iOS counts every ticked id); skills maxed = skills whose `skillLevel` is 10 (the raw domain, `AchievementProgressProvider.swift:39-40`; this ticket does not import `skills/`); every other kind → null.
- `AchievementsModels.kt`: `AchievementsSource` (A14), list model (tracker rows in `inGameOrder`: title, subtitle = requirement, trailing "24 / 30" only with a count, badge "Computed" once reached, box always enabled; list id, placeholder, plank), page model (as above); `null` for an unknown id.

## Out of scope

- Screens (ASV-311). Counts iOS does not make (money, friendship, quests, crops): stay hand-ticked, as iOS. Save import (S6).

## Acceptance criteria

- [ ] `AchievementsModelsTest`: ports every `AchievementsViewModelTests` case by name (`testAFishCountOf24CompletesThe24GoalAndShows24Of30OnThe30Goal`, `testAComputedRowIsCompletedWithTheManualFlagOffAndItsBoxStaysEnabled`, `testBelowTheThresholdTheRowFollowsTheManualFlag`, `testANilCountUsesTheManualFlagPerFarm`, `testAComputedCompletionNeverFiresACheckOff`, `testOnlyMetricKindsAreAskedAndTheRowsFollowTheInGameOrder`, `testListIDPlaceholderAndPlank`, `testThePageShowsTheCountTheHatsAndItsBoxTogglesTheManualFlag`, `testTheBundledTableLoads`): 39 rows; exactly 11 rows can compute.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/achievements/{AchievementsRows,AchievementsProgress,AchievementCounter,AchievementsModels}.kt` (new); tests under `test/…/achievements/`. About 450 lines.
