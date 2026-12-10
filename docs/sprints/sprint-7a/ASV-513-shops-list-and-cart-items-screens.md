# ASV-513: Build the Shops list with its day, time picker and cart alert, and the cart's items page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-512 (`shops/ShopsListModel.kt`, `shops/CartItemsModel.kt`), ASV-500 (`ui/shops/ShopsRoutes.kt` placeholders; `ui/search/SearchRouting.kt` SHOP) |

**Parity row:** `docs/parity/MATRIX.md` → Shops
**iOS reference (at `034ccf35`):** `Packages/ShopsFeature/Sources/ShopsFeature/ShopsViews.swift:9-29` (`ShopsMetric` 44 pt; `ShopsFactCard`: one card, one stop), `:33-54` (`ShopsListView`: the shared tracker list, "Search shops", "Sort & filter", rows with no box, a row's tap opens its stock), `:56-85` (`ShopsListHeader`: a card with the day line and the time stepper; on the cart's days the alert card (with the remix note on a remixed farm) and, when it counts any, the row "Bundle items the cart can sell" that opens the items), `:87-117` (`ShopsTimeStepper`: visible "Time: 9:00 AM", one adjustable stop named "Time" with value "9:00 AM", at least 44 pt), `:155-200` (`CartItemsView`: one row per item read "<name>, <bundle>", a tap opens a known item; the empty text; the remix note); `ShopsFeature.swift:80-114` (titles "Shops", "Cart bundle items"; `make`, `makeCartItems`), `:132-161` (list bar "Shops" + the farm line, back title, re-reads on appearance), `:194-213` (cart items bar); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:877-901` (`makeShopsScreen`, not `coopScoped`: no co-op chrome), `:2211-2216` (a `shop` search result whose shop is gone falls back to the Shops list). Not a `ReportableScreen`. Tests: `ShopsScreenTests.swift:27` `testTheRenderedListComposesItsPartsAndItsControlsAct`, `:103` `testTheRenderedCartItemsOpenTheirItems`; `Packages/AppShell/Tests/AppShellTests/SearchTests.swift:706` `testAShopNoLongerInTheTableFallsBackToShops`.

## Scope

- `ui/shops/ShopsListScreen.kt` (new): bar `StardewBarTitle("Shops", farm = …)` with no co-op chrome (iOS mounts no `coopScoped` here); `StardewTrackerList` over ASV-512's model (list id `shops`, "Search shops", sort sheet, rows with no box, `badge` = the status text, a tap pushes `ShopsRoutes.shop(tab, id)`), its pinned header: a card with the day line and the time stepper (visible "Time: 9:00 AM", one node with content description "Time" and state "9:00 AM", increment / decrement actions, at least 44 dp; the time kept with `rememberSaveable`, A13), the cart alert card (`StardewFactCard`, with the remix note on a remixed farm) and "Bundle items the cart can sell" when it counts any. Header-only while loading.
- `ui/shops/CartItemsScreen.kt` (new): bar "Cart bundle items" + the farm line; one row per line (one node "<name>, <bundle>", at least 44 dp; a known item opens the item page), the empty text, the remix note.
- `ui/shops/ShopsRoutes.kt` (ASV-500's file, edit): the `shops` destination renders the list on every tab with a `ShopsListModel` per back-stack entry (A22) keyed on the farm id (A13); a new builder `cartItems(tab)` = `tab/<key>/shops/cartItems` and its destination; an unknown id on `shop/{id}` draws the Shops list in place (iOS `:2211-2216`) until ASV-514 renders the page.

## Out of scope

- The stock page (ASV-514, same route file after this). The Explore hub row, its icon `Pierre` and its order (ASV-500).

**Files:** new `ui/shops/{ShopsListScreen,CartItemsScreen}.kt`; edit `ui/shops/ShopsRoutes.kt`; tests new `test/…/ui/shops/{ShopsScreenTest,ShopsScreenshotTest}.kt`; goldens `shops_list_light.png`, `shops_list_dark.png`, `shops_cart_items_light.png`. About 420 lines.

## Acceptance criteria

- [ ] `ShopsScreenTest` (Robolectric, `RoomTestDb`, the bundled tables, a farm on Spring 5): `theRenderedListComposesItsPartsAndItsControlsAct` (the search field "Search shops"; the day "Friday, Spring 5"; the alert's text; no box and no "Mark" action on any row; the "Time" node's state "9:00 AM", increment → "Time: 9:30 AM", decrement → 900, at least 44 dp; "Bundle items the cart can sell" at least 44 dp pushes `tab/Explore/shops/cartItems`; Pierre's node holds "Open until 5:00 PM", has no custom action, at least 44 dp, and pushes `tab/Explore/shop/pierres-general-store`; on Spring 6 there is no alert and no items row), `theRenderedCartItemsOpenTheirItems` (a farm whose open standard bundles hold an out-of-season cart item: its node holds its bundle's name, at least 44 dp, a tap pushes its item route).
- [ ] Same test: `theShopsHubRowOpensTheList` (from the Explore hub, `currentRoute()` = `tab/Explore/shops`, bar "Shops"); `aShopNoLongerInTheTableFallsBackToShops` (`shop:nope` from search draws the bar "Shops").
- [ ] Goldens `shops_list_{light,dark}.png` (Spring 5, Year 1: the alert shown) and `shops_cart_items_light.png`, exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 380 iOS lines: `ShopsViews.swift:9-117,155-200` 155, `ShopsFeature.swift:80-114,132-161,194-213` 85, `AppShellCoordinator.swift:877-883,2211-2216` 13, `ShopsScreenTests.swift:27-79,103-118` 69, `SearchTests.swift:706-713` 8. | Budget (PROCESS). |
| `ShopsScreenTests.swift:120-173` (the hosting harness): not ported. | UIKit accessibility plumbing; Compose tests read semantics nodes. |
| The cart's items get their own route, `cartItems(tab)` in `ShopsRoutes.kt`. | iOS pushes a page (`makeCartItems`); the shell needs no other route (no other feature opens it), so it stays in the lane's own route file. |
| No co-op chrome on any Shops screen. | iOS `makeShopsScreen` is not `coopScoped` (`:881-883`): "The screens take no tracker". |
| The time stepper is one node with increment / decrement custom actions. | iOS one adjustable stop (`:87-117`). |

## Close-out

(Implementer fills.)
