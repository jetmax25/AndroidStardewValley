# ASV-204: Port "What can I fill this season": the bundle shopping list model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-201 |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/BundleShoppingListBuilder.swift:1-160` (`ShoppingSourceGroup.of`, `ShoppingLine`, `ShoppingList`, `build(rooms:season:)`, `isInSeason`, `nextSeason`); `CommunityCenterShoppingViewModel.swift:1-151` (`listID`, titles, `season`, `sections`, `outOfSeasonToggleTitle`, `matches`, `sorted`, `title(of:)`, `details(of:)`, `qualityName`); tests `CommunityCenterShoppingTests.swift`, `CommunityCenterShoppingScreenTests.swift` (model cases).

## Scope

- `…/checklists/communitycenter/BundleShoppingList.kt` (new), pure over ASV-201's rooms, `Bundles.json` and the item graph's source kinds (`ItemRow.sources[].kind`):
  - One line per (item key, minimum quality) over every open slot of every open bundle the Community Center shows now (mode and slot choices included); Σ quantity; the bundles it fills in Community Center order, each once; seasons from the bundle row; `travelingMerchant`; group = first of forage, grow → Crops, fish, else Other.
  - In season: the row's seasons hold the farm's season, or are empty (58 remixed rows have none). Out of season: `nextSeason` after the farm's, cyclically; "Also at the Traveling Cart" only for an out-of-season Traveling Merchant line.
  - `sections(search, sort)`: a section per non-empty in-season group (Forage, Crops, Fish, Other), then "Out of season" with its count, collapsed by default (screen state, not saved); a header-only note "Nothing left to fill this season" / "Every open bundle is filled". Search matches the item name or a bundle it fills. Sort in-game by item id (money after) or A–Z.
  - `title(line)` ("Parsnip ×3"), `details(line)` (quality "Gold quality or better", bundles, "Next in Summer", cart line).
  - Menu: `ListDisplayOptionsMenu.saved("communityCenter.shopping", …)`, Sort only (`showsCompletedSection = false`); placeholder "Search items"; title "What can I fill this season".

Files: `…/checklists/communitycenter/BundleShoppingList.kt`, `test/…/checklists/communitycenter/BundleShoppingListTest.kt`.

## Out of scope

- The screen (ASV-214). Opening a line's item (the screen's).

## Acceptance criteria

- [x] `BundleShoppingListTest` (real tables): a new standard farm in Spring lists Parsnip under Crops in season; a Summer-only item is out of season with "Next in Summer"; two quality requirements of one item stay two lines; a checked slot leaves its line's quantity; a completed bundle contributes nothing; a remixed farm's placed remixed-only bundle contributes its rows; counts of in-season and out-of-season lines on a new farm in Spring are computed from `Bundles.json` in the test and match.
- [x] Ports the `CommunityCenterShoppingTests` builder and view-model cases (named in Close-out).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A line's key is the bundle table row's item id, else the row's name (iOS `item.itemID ?? tableItem?.itemID ?? item.name`), never the by-name item-graph lookup. `ShoppingLine.itemId` (open, sort, group) is `CcItem.itemId`, else the builder's `itemIdForName`: `of(guideData)` passes iOS `bundleItemIDForName` (the name, else the quality row's base name with " High Quality", " Silver Quality", " (Gold Quality)", " (Gold or iridium Quality)" stripped, `AppShellCoordinator.swift:2328-2342`), so the 7 standard quality rows open and group as their base item ("Parsnip High Quality" → `(O)24`, Crops). Corrected in review round 1 (PR #129). | iOS standard records carry no id, so iOS keys "Parsnip High Quality" by its name and resolves its item through `bundleItemIDForName`; the line id is never stored, but keeping iOS's key keeps iOS's merging exactly. |
| Out-of-ticket edit: `ui/design/ListDisplayOptions.kt` KDoc "Saved list ids" gains `communityCenter.shopping` (doc comment only). | The list says "a new list adds its id here"; asked for in review round 1. |
| `sections(list, search, sort = model's, showsOutOfSeason = false)` takes the built `ShoppingList`; the screen builds it from ASV-201's rooms and `FarmContext.season` with `BundleShoppingListBuilder.of(guideData)`. The out-of-season expanded flag is a parameter, not model state. | The ticket keeps the model pure and the collapse state the screen's (not saved). |
| `outOfSeasonToggleTitle(count, showsOutOfSeason)` says "item" for 1, "items" otherwise. | iOS's String Catalog plural variation ("1 … item"), English until S9. |
| Real-table "two quality requirements of one item" uses a remixed farm with the remixed Spring Crops (Parsnip, any) and remixed Quality Crops (Parsnip, gold) placed: lines `(O)24|any` and `(O)24|gold`. | On the standard table the quality rows have no item id ("Parsnip High Quality"), so they never share a key with the plain row; the remixed table is where one item id carries two qualities. |
| iOS cases that need the iOS remix bed (`testChangingARemixedSlotChoiceChangesTheList`) and the ASV-201 left-over `testACompletedRemixedAdventurersContributesNoShoppingLines` run on the real tables; the rest run on a Kotlin copy of the iOS `ShopFixture`. | The iOS remix bed's fixture tables are not in this repo; the real tables are (A1). |

## Close-out

- `BundleShoppingList.kt`: `ShoppingSourceGroup`, `ShoppingLine`, `ShoppingList`, `BundleShoppingListBuilder` (`build`, `isInSeason`, `nextSeason`, `of(guideData)`), and the view model `BundleShoppingList` (`menu` saved as `communityCenter.shopping` with Sort only, `sections`, `outOfSeasonToggleTitle`, `title`, `details`, `qualityName`, `LIST_ID` / `PLACEHOLDER` / `TITLE` and the note strings).
- Ticket criteria (real tables, `BundleShoppingListTest`): `aNewStandardFarmInSpringListsParsnipUnderCropsInSeason`, `aSummerOnlyItemIsOutOfSeasonInSpringWithNextInSummer`, `twoQualityRequirementsOfOneItemStayTwoLines`, `aCheckedSlotLeavesItsLinesQuantity`, `aCompletedBundleContributesNothing`, `aRemixedFarmsPlacedRemixedOnlyBundleContributesItsRows`, `theSpringCountsOfANewFarmMatchTheTable`; plus `aQualityRowTakesItsBaseItemAndGroup` (review round 1).
- Ported iOS cases (`CommunityCenterShoppingTests`): `testTheSpringListOnTheFixture`, `testCompletedBundlesAndCompletedSlotsAreLeftOut`, `testAnAllSeasonAndASeasonlessItemAreInSeasonEverySeason`, `testASummerOnlyItemIsOutOfSeasonInSpringLabelledSummer`, `testTheNextSeasonIsTheFirstAfterTheFarmsNotTheFirstListed`, `testQuantitiesSumAcrossBundlesAndAQualityRequirementIsItsOwnLine`, `testLinesAreGroupedBySourceKind`, `testTheTravelingCartBadgeIsOnlyOnOutOfSeasonMerchantLines`, `testAdvancingTheFarmSeasonChangesTheInSeasonSection`, `testEachLineSaysItsQualityBundlesNextSeasonAndCart`, `testTheOutOfSeasonSectionStartsCollapsed`, `testACheckedSlotLeavesTheListOnTheNextRead`, `testTheNotesWhenNothingIsLeftToFill`, `testSearchMatchesItemOrBundle`, `testSortInGameAndAToZ`, `testChangingARemixedSlotChoiceChangesTheList` (real tables), `testTheListIDAndPlaceholderAreTheFrozenLiterals`. (`CommunityCenterShoppingScreenTests`, model half): `testSortIsStoredUnderTheShoppingListsEntry`. (`CommunityCenterRemixCompletionTests`, left by ASV-201): `testACompletedRemixedAdventurersContributesNoShoppingLines`.
- Not ported: the other `CommunityCenterShoppingScreenTests` cases (screen, ASV-214).
- No persisted key or domain changed; no edit to `CommunityCenterRooms.kt` or `CommunityCenterListModel.kt`; outside the ticket's Files line, only the `ListDisplayOptions.kt` KDoc line (see Decisions).
