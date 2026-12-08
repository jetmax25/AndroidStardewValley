# ASV-441: One home for the season name and the museum row filter, and the in-game order tests in one file

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-448 (perfection files order) |

**Backlog:** `docs/sprints/BACKLOG.md` 11.1.8, 11.6.5, 11.9.11 (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (tidy on ticked rows)
**iOS reference (at `034ccf35`):** `GDSeason.displayName` (`rawValue.capitalized`, cited at `villagers/CalendarSort.kt:34`); iOS `museumDonations(museum:)` (cited in `PerfectionCounting.museumDonations` KDoc).

## Scope

- **11.1.8** season name:
  - `farm/FarmContext.kt`: `enum class Season` (line 7) gains a member `val displayName: String` ("Spring", "Fall": `raw` with its first letter upper case).
  - `villagers/CalendarSort.kt:35` `val Season.displayName` becomes a one-line delegate to the member, marked `@Deprecated("Season.displayName is a member now", ReplaceWith("displayName"))`, so its eight importers (`ui/villagers/VillagerDetailScreen.kt`, `ui/villagers/BirthdaysCalendar.kt`, `ui/checklists/communitycenter/BundleScreen.kt`, `checklists/fishing/FishingModel.kt`, `checklists/communitycenter/BundleShoppingList.kt`, `checklists/communitycenter/CommunityCenterListModel.kt`, and the tests `CommunityCenterScreenTest.kt`, `BundleScreenTest.kt`) compile unchanged. Their `import …villagers.displayName` lines are dropped by ASV-442 (decision below); this ticket edits none of them.
  - The two hand-written copies use the member: `search/CoreSearchEntities.kt:72` ("Birthday ${season.raw.replaceFirstChar …}") and `perfection/PerfectionListModels.kt:268` (`it.raw.replaceFirstChar(Char::uppercaseChar)`).
- **11.6.5** museum filter: `perfection/PerfectionCounting.kt` `museumDonations` (lines 87–92) filters `MuseumCategory.fromRaw(row.kind).let { it != null && it != MuseumCategory.LOST_BOOK }` by hand. Put the rule "a museum row that counts as a donation" in one function in `checklists/museum/MuseumModel.kt` (beside the `MuseumCategory.fromRaw(row.kind) ?: return@mapNotNull null` read at about line 203), and call it from both.
- **11.9.11** in-game order tests: `test/…/guidedata/InGameOrderTest.kt` gains direct cases of `sortedInGameOrder` (`guidedata/InGameOrder.kt:8`) for each shape the scattered tests pin: ties by name, A–Z ties by in-game order, an unnumbered row after the numbered ones, sections ordered by their lowest in-game order. A new `test/…/ui/checklists/communitycenter/ShoppingListMetricTest.kt` pins `ShoppingListMetric.sprite`'s money line ("2,500g" draws `CommunityCenterListMetric.GOLD_ART`), an item line's `spriteKey`, and a line with no item id (the name; null while the graph loads).

## Out of scope

- Editing the feature tests that also check order (`TrackerListRulesTest.kt` lines 155, 165, 211, 232; `QuestsCatalogTest.kt:259`; `AchievementsModelsTest.kt:201`): they test the feature's wiring and stay (decision below).
- Any behaviour change.

**File order:** this ticket runs **before** ASV-411 and ASV-412 (both depend on it): ASV-412's lane owns `checklists/**` (`MuseumModel.kt`) and ASV-411's owns `villagers/**` (`CalendarSort.kt`), so their wildcards never overlap this ticket's edit of those two files; ASV-442 follows all three.

**Files:** `…/farm/FarmContext.kt`, `…/villagers/CalendarSort.kt`, `…/search/CoreSearchEntities.kt`, `…/perfection/PerfectionListModels.kt`, `…/perfection/PerfectionCounting.kt` (after ASV-448), `…/checklists/museum/MuseumModel.kt`, `test/…/guidedata/InGameOrderTest.kt`, new `test/…/ui/checklists/communitycenter/ShoppingListMetricTest.kt`, new `test/…/farm/SeasonTest.kt`. About 150 lines.

## Acceptance criteria

- [x] `SeasonTest.everySeasonReadsItsDisplayName`: every `Season` reads "Spring", "Summer", "Fall", "Winter". The hand-written copies are gone: `grep -rn "raw.replaceFirstChar" app/src/main/java/com/pickledgames/stardewvalleyguide/search/CoreSearchEntities.kt app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionListModels.kt` finds nothing (the new member's own body in `FarmContext.kt` is the one allowed use, so the grep names the two files, not `app/src/main`).
- [x] `PerfectionCountingTest` and `MuseumModelTest` green and unchanged; `MuseumModelTest.theDonationFilter_coversEveryCategory` has one case per `MuseumCategory` (Lost Books excluded from donations).
- [x] `InGameOrderTest` new cases (`tiesSortByName`, `aToZTiesSortByInGameOrder`, `anUnnumberedRowFollowsTheNumberedOnes`, `sectionsOrderByTheirLowestInGameOrder`) and `ShoppingListMetricTest` (`aMoneyLineDrawsTheGoldArt`, `anItemLineDrawsItsSpriteKey`, `aLineWithNoItemIdDrawsItsName_andNullWhileTheGraphLoads`) pass; each fails on a deliberately broken comparator / money check (recorded).
- [x] No golden changes. Validate command green. **Close-out:** CI `build` green on PR #232's head `101351ff` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The old extension stays as a deprecated delegate; this ticket does not touch its eight importers; ASV-442 (which depends on this ticket, ASV-411 and ASV-412) repoints them and deletes the delegate. | Sprint-5 lesson: a shared helper is not moved under other lanes' open PRs. The importers are lane CK4 and V files (ASV-443 → 431 → 412, ASV-411), which run after this ticket; a deprecation warning is not an error (`app/build.gradle` sets no `allWarningsAsErrors`). |
| (Plan) Order tests are added to `InGameOrderTest`; the feature tests that also check order are left in place. | 11.9.11's point is one file that pins the rule; moving feature tests would edit lane CK4/CK5 test files this ticket does not own. |
| (Impl) `aToZTiesSortByInGameOrder` and `sectionsOrderByTheirLowestInGameOrder` drive `TrackerListRules` (`ui/design/TrackerList.kt`), not `sortedInGameOrder`. | `sortedInGameOrder` has no A–Z mode and no sections: those two shapes live only in `TrackerListRules.visibleRows` / `sections`, so a direct case of the rule has to call them. Both still sit in `InGameOrderTest`, the one file. |
| (Impl) `MuseumModelTest.kt` gains `theDonationFilter_coversEveryCategory` (and a `MuseumRow` import); no existing case changed. | The criterion names the test in that file; the file is not on the Files line, so it is recorded as an out-of-ticket edit. No open PR touches it; lane CK4's next ticket on it (ASV-412) runs after this one. |
| (Impl) The rule is `MuseumModel.countsAsDonation(row: MuseumRow)` in `MuseumModel`'s companion; `PerfectionCounting.museumDonationIds` filters with it (`NextBestStep` reaches it through `museumDonationIds`). | ASV-448 had already folded the two hand-written filters into `museumDonationIds`, so "call it from both" is one call site (rule 9: cite by content). `MuseumModel.snapshot` keeps Lost Books (the list shows them), so it reads `fromRaw` alone, as before. |
| (Impl) `crops/CropsText.seasonTitle` (ASV-419's stopgap) is left alone. | Out of this ticket's files; ASV-442 or a later ticket can switch it to `Season.displayName`. |

## Close-out

- Season: `Season.displayName` is a member (`farm/FarmContext.kt`); `villagers/CalendarSort.kt`'s extension is a `@Deprecated` delegate (members win, so every caller now reads the member); `CoreSearchEntities.birthdayLabel` and `PerfectionListModels.shippingSubtitle` use it. The criterion's grep finds nothing.
- Museum: `MuseumModel.countsAsDonation` is the one rule; `PerfectionCounting.museumDonationIds` uses it. `PerfectionCountingTest` (10) green; `MuseumModelTest` (33) green, existing cases unchanged.
- Tests run locally (4 GB heap): `SeasonTest` 1/1, `InGameOrderTest` 7/7, `ShoppingListMetricTest` 3/3, `MuseumModelTest` 33/33, `perfection.*` and `search.*` green; `lintDebug` green.
- Each new test failed on a deliberate break (reverted after):
  - `Season.displayName = raw` → `everySeasonReadsItsDisplayName` failed.
  - `countsAsDonation` without the Lost Book check → `theDonationFilter_coversEveryCategory` failed.
  - `sortedInGameOrder` tie branch returning 0 → `tiesSortByName` failed (also `anUnnumberedRowFollowsTheNumberedOnes` and the ASV-338 table cases).
  - `sortedInGameOrder` numbered/unnumbered signs swapped → `anUnnumberedRowFollowsTheNumberedOnes` failed.
  - `TrackerListRules.visibleRows` A–Z without `.then(inGame)` → `aToZTiesSortByInGameOrder` failed.
  - `TrackerListRules.sections` ordered by title → `sectionsOrderByTheirLowestInGameOrder` failed.
  - `ShoppingListMetric.sprite` without the money check → `aMoneyLineDrawsTheGoldArt` failed.
  - `ShoppingListMetric.sprite` returning the item id → `anItemLineDrawsItsSpriteKey` failed.
  - `ShoppingListMetric.sprite` returning the name while the graph loads → `aLineWithNoItemIdDrawsItsName_andNullWhileTheGraphLoads` failed.
- No golden changed. Out-of-ticket edit: `test/…/checklists/museum/MuseumModelTest.kt` (one added case).
- Follow-up: `crops/CropsText.seasonTitle` can switch to `Season.displayName` (ASV-442 or later); ASV-442 drops the eight `import …villagers.displayName` lines and the delegate.
