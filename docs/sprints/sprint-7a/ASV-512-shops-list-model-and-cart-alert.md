# ASV-512: Port the Shops list model, the time picker and the Traveling Cart alert

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-511 (`shops/ShopsCatalog.kt`, `shops/ShopsCenter.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Shops
**iOS reference (at `034ccf35`):** `Packages/ShopsFeature/Sources/ShopsFeature/ShopsViewModels.swift:7-110` (`ShopsListViewModel`: list id `shops`, "Search shops", "Time", "Bundle items the cart can sell"; the tracker menu, sort only, no Completed section, no extras; `time` starts at 9:00 AM and is never saved; `reload` re-reads the day, the Center and the cart's rooms; `cartID` `traveling-cart`; `dayLine` "Wednesday, Spring 3"; `timeText` "Time: 9:00 AM"; `canStepEarlier` / `canStepLater`; `stepTime`; `status(of:)`; `open`; `openCart`), `:195-233` (`CartItemsViewModel`: lines name / bundle / the item the graph names; "No open bundle item out of season is flagged for the Traveling Cart."; `open` only when the item is known); `TravelingCartAlert.swift:5-58` (counts an item when it is open, its bundle is open, it is flagged `travelingMerchant`, and its availability is known and leaves out the farm's season; only on the cart's days; text for 0, 1 ("1 open bundle item") and N; `remixNote` "Counts the standard bundles only: remixed bundle picks are not included."); `ShopsFeature.swift:116-130` (`ShopsFarmObserver`: reload on a farm change). Tests: `ShopsViewModelTests.swift:16` `testTheListIDAndPlaceholderAreFixed`, `:25` `testEachShopShowsItsStatusForTheFarmsDayAndTheNextDay`, `:47` `testAFarmContextEditReloads`, `:56` `testTheTimePickerSavesNothing`, `:72` `testNeitherSheetHasACompletedSection`, `:83` `testTheCartAlertIsInTheHeaderOnCartDays`, `:98` `testTheHostsCenterStateReachesTheStatus`, `:107` `testSearchAndSortReadTheSavedChoice`, `:117` `testARowOpensItsStock`, `:208` `testTheItemsAreListedAndOpenTheirDetail`; `TravelingCartAlertTests.swift:16` `testTheAlertIsOnFridayAndSundayOnlyAndCountsTwo`, `:32` `testOnlyOpenFlaggedOutOfSeasonItemsOfOpenBundlesCount`, `:40` `testTheWordsForOneAndNone`, `:48` `testARemixedFarmCarriesTheNote`; `Packages/AppShell/Tests/AppShellTests/ShopsWiringTests.swift:71` `testTheCartAlertReadsTheServicesRooms`.

## Scope

- `…/shops/TravelingCartAlert.kt` (new): `TravelingCartAlert(items, isRemixed)` with `count`, `text`, `REMIX_NOTE`, `make(weekday, cartDays, season, bundles, remixed)`, `openItems(season, bundles)`, over a small input (`CartBundle(name, isCompleted, items: List<CartBundleItem(name, isCompleted, travelingMerchant, seasons: Set<Season>?)>)`) so iOS's "no known availability" case ports; `CartBundle.from(rooms: List<CcRoom>)` maps the Center's standard rooms (each `CcItem.seasons` read as the item's availability, as iOS fills it from the bundle row's seasons).
- `…/shops/ShopsListModel.kt` (new): iOS `ShopsListViewModel` over `ShopsCatalog`, `ShopsCenter` (restored, rooms) and `ListDisplayOptionsStore` list id `shops` (`trackerMenu` without a Completed section); `time` is model state only (the screen keeps it with `rememberSaveable`, A13; it reaches no store); `rows`, `visibleRows`, `cartAlert`, `dayLine`, `timeText`, `stepTime`, `status(id)`, `open(id)` and `openCart()` through callbacks. Re-reads the farm's day, the Center and the rooms on every farm or check-off change.
- `…/shops/CartItemsModel.kt` (new): iOS `CartItemsViewModel` (item ids by name through the item graph).

## Out of scope

- The screens (ASV-513). Any write: Shops writes neither the tracker nor the Center (iOS R21).

**Files:** new `…/shops/{TravelingCartAlert,ShopsListModel,CartItemsModel}.kt`; tests new `test/…/shops/{TravelingCartAlertTest,ShopsListModelTest}.kt`. About 400 lines.

## Acceptance criteria

- [ ] `TravelingCartAlertTest` (Kotlin copy of `ShopsFixtures.rooms`): `theAlertIsOnFridayAndSundayOnlyAndCountsTwo`, `onlyOpenFlaggedOutOfSeasonItemsOfOpenBundlesCount` (["Melon", "Blueberry"]; in Summer ["Parsnip"]), `theWordsForOneAndNone`, `aRemixedFarmCarriesTheNote`.
- [ ] `ShopsListModelTest` (bundled tables; the fake rooms through a fake `ShopsCenter`): `theListIdAndPlaceholderAreFixed`, `eachShopShowsItsStatusForTheFarmsDayAndTheNextDay` (17 rows; "Wednesday, Spring 3"; Pierre's "Pierre · Pelican Town", badge "Closed on Wednesdays", no box; after two steps "Time: 10:00 AM"; next day "Open until 5:00 PM"), `aFarmContextEditReloads`, `theTimePickerSavesNothing` (saved prefs unchanged; a new model starts at 900; 60 steps back stop at "Time: 6:00 AM"), `neitherSheetHasACompletedSection` (list ["Sort"]; stock in Summer ["Sort", "Relevant now"]), `theCartAlertIsInTheHeaderOnCartDays`, `theHostsCenterStateReachesTheStatus`, `searchAndSortReadTheSavedChoice` (A–Z first "Adventurer's Guild"; saved sort alphabetical), `aRowOpensItsStock`, `theItemsAreListedAndOpenTheirDetail` (Melon → `(O)254`).
- [ ] Same test (`RoomTestDb`, the real standard bundles): `theCartAlertReadsTheCentersRooms` — on a Friday in Spring the count equals the open, flagged, out-of-season items of the farm's open standard bundles; checking one of them off in the store drops the count by one on the next emission; `nothingOnTheShopsScreensIsACompletionOrAStoreWrite` (stepping the time, choosing A–Z, "Show all" on a stock, opening a stock item and a cart item leave every tracker row of the farm unchanged).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 460 iOS lines: `ShopsViewModels.swift:7-110,195-233` 143, `TravelingCartAlert.swift` 58, `ShopsFeature.swift:116-130` 15, `ShopsViewModelTests.swift:1-124,206-219` 138, `TravelingCartAlertTests.swift` 55, `ShopsWiringTests.swift:68-91,115-138` 48. | Budget (PROCESS). |
| `testTheCartAlertReadsTheServicesRooms` is ported over the farm's real standard bundles. | iOS stubs the service's rooms; Android reads the store through `ShopsCenter` (ASV-511), so the test checks an item off in the store. |
| The alert's input type keeps a nullable availability though Android's rows always carry seasons. | Ports iOS's "no known availability" case by name; on Android every bundle row lists its seasons, so the null case comes only from tests. |
| `testNothingOnTheShopsScreensIsACheckOffOrAStoreWrite` is asserted as no tracker row written (renamed `…IsACompletionOrAStoreWrite`). | Android has no ad hook until S8 (as ASV-471). |
| The time is session state (A13), not a saved choice. | iOS Q6: the picker saves nothing (`ShopsViewModels.swift:16-17`). |

## Close-out

(Implementer fills.)
