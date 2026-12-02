# ASV-318: Port the Perfection calculator: category counts, summary, overall and other checklists

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-301, ASV-305, ASV-309, ASV-317 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:18-47` (`PerfectionCategory`; Stardrops, Monster Slayer and Golden Clock all-or-nothing; Obelisks per unit), 65-69 and 79-124 (summary; a nil count is "Unavailable" and leaves the overall; overall = Σ weight × scored fraction / Σ tracked weight, floored with 1e-9), 192-246 (calculator; "Other Checklists": Community Center Bundles over the farm's bundle set, `communityCenterService.rooms()` at 232, remixed on a remixed farm; Museum Donations; Lost Books); `PerfectionFeature.swift:131-134, 163-196` (count per kind; Obelisks and Gold Clock from the `building` flags, 171-175, 181-182); `Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:20-57` (farmer level over `skillLevel`, Monster Slayer = goals with kills ≥ target, crafting, walnuts, buildings 49-52); tests `PerfectionCalculatorTests.swift`, `PerfectionProgressTests.swift`, `PerfectionCategoryCountsTests.swift`, `PerfectionOverallPercentTests.swift`.

## Scope

Under `…/perfection/`:

- `PerfectionCalculator.kt`: per category kind a count: produce shipped, Great Friends, stardrops (ASV-317's trackers), cooking, crafting, fish (ASV-309); farmer level from ASV-305's `SkillsProgress.farmerLevel` over 25; Monster Slayer from ASV-301's `EradicationProgress` (kills ≥ `killTarget`, **not** claimed); **Obelisks, Golden Clock and Golden Walnuts return null** (no Android `building` / `walnuts` writer before S6/S7; README "Deferred": a deferral, not parity). Summary (rows in `inGameOrder`, "c / t · p%" or "Unavailable", "W% of Perfection"), overall percent or null, "X of 11 categories tracked in this app", Other Checklists: Community Center bundles over the farm's own bundle set through S4's `checklists/communitycenter/CommunityCenterRooms.kt` (remixed bundles on a remixed farm, not `ccStandard` alone), museum donations (ASV-309), Lost Books (`secretnotes/LostBooks.kt`).
- `PerfectionSource.kt`: the one source of the Perfection screen group (A14; ASV-320's holder keeps it): recomputes when any read domain changes for the current farm, and exposes ASV-317's trackers (stardrop and shipped toggles, under one `Mutex` with a read inside it, a test failing without it) so ASV-319's list models write through it.

## Out of scope

- The next best step (ASV-353). Screens (ASV-320, 321). Co-op `highest` (S6). Widget / milestones / Goal Planner consumers (S8).
- The cases ASV-317 already ports (the stardrop, flag and gate cases): not repeated here.

## Acceptance criteria

- [x] `PerfectionCalculatorTest`: ports by name the `PerfectionCalculatorTests`, `PerfectionProgressTests`, `PerfectionCategoryCountsTests` and `PerfectionOverallPercentTests` cases that ASV-317 did not port and that need no building or walnut writer (ids and order from the table; 7/7 stardrops add 10; 11/12 monsters add 0; total 0 → Unavailable; overall is the weighted average of tracked categories, null when none, floored; Great Friends reads the current farm). Every case left out is listed in the close-out with its iOS name and reason.
- [x] Obelisks, Golden Clock and Golden Walnuts read null and leave the overall's tracked weight at 81; a fresh farm reports "8 of 11 categories tracked".
- [x] A remixed farm's Community Center row counts its remixed bundle set (a test with a remixed farm and one remixed-only bundle ticked).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (a) ASV-317's plain counts (shipped, Great Friends, stardrops done) and the building counts go through `ProgressCount.counted` in `PerfectionCalculator`; `PerfectionSummary.of` re-reads every count through `counted` as iOS `count(for:)` does. | Binding amendment (a) from the reviews of #160/#161; a total of 0 is "Unavailable", never 0 %. |
| (b) iOS `testWeightsComeFromTheDecodedFixture` ported as `PerfectionCalculatorTest.weightsComeFromTheDecodedFixture` (overall 10/100 and 30/120). The doc comment of `PerfectionRowsTest.elevenCategoriesInTheTrackersOrderWhoseWeightsSumTo100` no longer cites it: that test checks the weight sum only. | Binding amendment (b). |
| (c) `greatFriendsCount` (`PerfectionTrackers.kt`) now takes `(store, farmId, rows, playerId)` and reads the hearts once: one `friendshipHearts` domain query combined with the spouse slot (for `FriendshipProgress`'s 14/10 clamp), not 34 × 2 live queries. `PerfectionTrackersTest.greatFriendsThreshold` calls the new signature; its assertions are unchanged. | Binding amendment (c). The clamp is kept so the count is exactly `FriendshipProgress.storedHearts`'s; no edit to `villagers/`. |
| (d) Lock: **N/A — single-transaction writes.** `PerfectionSource.toggleStardrop` / `toggleShipped` are each one `FarmStore.toggleCompleted` (read and write in one Room transaction); this ticket adds no read-modify-write, so no `Mutex` and no lock test (the Scope line asking for one is not claimed as done). | Binding amendment (d); DECISIONS A14 asks for a failing test only for a source that locks. |
| The summary is keyed on the farm id and its Remixed Bundles setting; `PerfectionSource.farm` still emits every farm change (for ASV-319/353's doable-now date). | DECISIONS A13: loads keyed on the farm id and the setting they snapshot; a day change does not rebuild the summary. |
| Museum Donations with an empty table reads `ProgressCount(0, 0)`, as iOS's plain `ProgressCount(completed:total:)` in `otherGoals()`. | iOS parity; the other checklists are never "Unavailable" on iOS. |
| iOS cases whose figures depend on the 11 fake providers are restated for 8 tracked categories (empty friendship table: 70 over 7, not 89 over 10; the 40-shipped overall over 81) and say so in their doc comment. | Obelisks, Golden Clock and Golden Walnuts have no writer before S6/S7 (ticket Scope). |
| The words "Unavailable", "c / t · p%", "W% of Perfection", "X of 11 categories tracked in this app" and the three other-checklist titles live in `PerfectionText` (English, as `SkillsText`). | ASV-320 draws them; one place for the strings. |

## Close-out

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionCalculator.kt` (new: `PerfectionSummary`, `PerfectionCategoryProgress`, `ChecklistGoalProgress`, `PerfectionText`, `PerfectionData`, `PerfectionCalculator`), `PerfectionSource.kt` (new); `PerfectionTrackers.kt` (amendment c); tests `app/src/test/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionCalculatorTest.kt` (22 tests, `RoomTestDb`), `PerfectionSourceTest.kt` (4 tests, `RoomTestDb`), `PerfectionTrackersTest.kt` and `PerfectionRowsTest.kt` (amendments b, c). About 870 lines with tests. Ticket estimate was: `…/perfection/{PerfectionCalculator,PerfectionSource}.kt` (new); tests under `test/…/perfection/`. About 500 lines.

Ported by name (iOS → Android):
- `PerfectionCalculatorTests`: `testWithEveryProviderWiredAllElevenCategoriesHaveACount`, `testTheCategoriesFollowTheTablesOrderTitlesAndTargets`, `testWeightsComeFromTheDecodedFixture`, `testThreeOfSevenStardropsLeaveTheOverallUnchanged`, `testSevenOfSevenStardropsAddTheirWholeWeight`, `testElevenOfTwelveMonsterGoalsScoreNothing`, `testObelisksAndPerUnitKindsScorePerUnit`, `testAnEmptyFriendshipTableIsUnavailableAndLeftOutOfTheOverall`, `testATotalOfZeroIsUnavailableNotZeroPercent`, `testEmptyPerfectionTablesAreUnavailable` (crafting has no table to empty here; its empty case is ASV-309's `countedOfZeroIsNull`), `testGreatFriendsReadsTheCurrentFarmsHearts` (in `PerfectionSourceTest`, through a current-farm switch).
- `PerfectionProgressTests`: `testListsAllElevenWikiCategoriesWithWeightsSummingTo100`, `testEmptyFarmCountsPerCategory`, `testCompletedItemsAreCountedPerCategory`, `testOverallUsesOnlyTrackedCategoriesWeightedByWiki`, `testOverallIsWeightedAverageOfTrackedCategories`, `testOverallIsNilWhenNothingIsTracked`, `testValuesUpdateAfterItemIsCheckedAndUnchecked`, `testScreenReloadsSummaryOnFarmUpdate` (in `PerfectionSourceTest`: the shared summary re-emits).
- `PerfectionOverallPercentTests`: `testTheOverallPercentIsTheScreensSummary` (the summary's figure; the widget entry point is S8).
- Added: `aNilCategoryReadsUnavailable`, `monsterSlayerCountsKillsAtTheTargetNotClaims`, `farmerLevelIsOverTwentyFive`, `aRemixedFarmCountsItsRemixedBundleSet` (criterion 3), `theTogglesWriteTheCurrentFarm`, `turningRemixedBundlesOnRecountsTheCommunityCenter`.

Left out (iOS name: reason):
- `testTheCategoryIdsAreTheTablesStrings`: ASV-317 (`PerfectionRowsTest`).
- `testTheScreenSaysUnavailableForANilCategory`: a screen test (ASV-320); its words are `aNilCategoryReadsUnavailable`.
- `testGreatFriendsCountsAVillagerOnlyAtTheTablesHearts`: ASV-317 (`greatFriendsThreshold`).
- `testTheFishProviderStillExcludesTheExtendedFamily`, `testExtendedFamilyLegendariesDoNotCount`, `testPercentRoundsDownLikeTheInGameTracker`: ASV-309 (`PerfectionCountingTest`).
- `testObelisksAndTheGoldClockReadTheBuildingFlags`: ASV-317, and needs the S6 `building` writer.
- `testTheStardropAndShippedDomainRawValues`, `testStardropAndShippedFlagsArePerFarm`, `testTickingThreeAlwaysDoableStardropsCountsThreeOfSeven`, `testTheMuseumStardropIsComputedOnceEveryDonationIsIn`, `testKrobusIsNeverComputedFromDonations`, `testTheMasterAnglerStardropIsComputedOnceEveryFishIsCaught`, `testAManualTickIsDoneAndTogglesBack`: ASV-317 (`PerfectionTrackersTest`).
- `testTheTableLeavesRoomForTheBubbleAndRederivesItOnALiveTextChange`, `testEachCardReadsItsDrawnCaptionAndTheFootersAreSubheadline`: screen layout and accessibility (ASV-320).
- `PerfectionCategoryCountsTests.testCategoryCountsAreTheScreensSummary`: the Goal Planner consumer (S8), and it asserts Golden Walnuts 0 / 130 (no walnut writer until S7).
