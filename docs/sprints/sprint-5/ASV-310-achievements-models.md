# ASV-310: Type the achievements table, count the achievement goals, and port the list and page models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-309 |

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

- [x] `AchievementsModelsTest`: ports every `AchievementsViewModelTests` case by name (`testAFishCountOf24CompletesThe24GoalAndShows24Of30OnThe30Goal`, `testAComputedRowIsCompletedWithTheManualFlagOffAndItsBoxStaysEnabled`, `testBelowTheThresholdTheRowFollowsTheManualFlag`, `testANilCountUsesTheManualFlagPerFarm`, `testAComputedCompletionNeverFiresACheckOff`, `testOnlyMetricKindsAreAskedAndTheRowsFollowTheInGameOrder`, `testListIDPlaceholderAndPlank`, `testThePageShowsTheCountTheHatsAndItsBoxTogglesTheManualFlag`, `testTheBundledTableLoads`): 39 rows; exactly 11 rows can compute.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| An empty Fish, Dishes or Museum table counts 0 for Achievements (`ProgressCount?.completed ?: 0`), where `ProgressCount.counted` gives Perfection no count. | ASV-309 review amendment (binding): iOS `AppShellAchievementProgress` reads `.completed` of a non-optional count, so 0. Test `anEmptyTableCountsZeroNotNothing` fails without it. |
| The crafted figure is `completedIds(crafting).count` (every ticked recipe, Wedding Ring included), not `PerfectionCounting.craftedRecipes().completed` (the 149 that count toward Perfection). | ASV-309 review amendment (binding), iOS `AchievementProgressProvider.swift:37-38`. Test `craftedCountsEveryTickedRecipeIncludingOnesPerfectionLeavesOut` fails without it. |
| The counter is a `fun interface AchievementCounts { count(farmId, kind): Flow<Int?> }`, asked once per farm for each distinct metric kind of the table; `AchievementCounter` implements it. | iOS `AchievementProgressProviding` is the seam its tests fake; asking per kind keeps iOS's "only metric kinds are asked" testable. |
| Skills maxed reads the `Skills` table's ids (a local `SkillIdJson`) and the raw `skillLevel` domain, a stored value equal to 10 (not clamped). | Scope forbids importing `skills/`; iOS compares `tracker.value(.skillLevel) == 10` over `skills()`. |
| No lock: `AchievementsProgress.toggle` is one `toggleCompleted` row per write. | Nothing writes several rows, so no lock and no lock test (notes: a lock needs a failing test only where one exists). |
| Page text helpers live on `AchievementPageState`: `doneSubtitle` ("24 / 30 · Computed"), `progressLine` ("Progress: 24 / 30"), `progressCardText` (+ ". Computed from your checklists."). | iOS builds the Done subtitle and the card text in the view (`AchievementsViews.swift:68-89`); kept in the model so ASV-311 draws strings only and they are unit-tested. |
| Hat names come through an `itemNames` lambda on `AchievementsSource` (`load` passes the item graph). | Same shape as `MonstersSource`; tests use the bundled graph. |

## Close-out

Files (new): `app/src/main/java/com/pickledgames/stardewvalleyguide/achievements/{AchievementsRows,AchievementsProgress,AchievementCounter,AchievementsModels}.kt`; tests `app/src/test/java/com/pickledgames/stardewvalleyguide/achievements/{AchievementsModelsTest,AchievementCounterTest,AchievementsRowsTest}.kt`.

- `AchievementsModelsTest` (9): every iOS `AchievementsViewModelTests` case by name, over iOS's six fixtures and a fake `AchievementCounts`; `testTheBundledTableLoads` reads 39 rows in order 1…39 with the real counter, and exactly 11 rows show a figure.
- `AchievementCounterTest` (7): fresh farm 0 for the five counted kinds and null for the other six; fish/dishes/museum equal Perfection's; the two amendments; skills maxed; farmhand isolation; `ProgressScope.of("achievement")` is per-player.
- `AchievementsRowsTest` (3): bundled table, drop rules (unknown platform, unknown kind), `skillsMaxed` kept, raw values.
- Validate command green (see PR).

Actual: about 610 main lines (most of it doc comments) and 580 test lines.
