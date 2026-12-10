# ASV-514: Build a shop's page: its facts card and its stock

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-513 (`ui/shops/ShopsRoutes.kt` after the list and cart routes), ASV-511 (`shops/ShopStockModel.kt`), ASV-500 (`ui/shops/ShopsRoutes.kt` `shop(tab, id)` placeholder; `ui/search/SearchRouting.kt` SHOP) |

**Parity row:** `docs/parity/MATRIX.md` → Shops
**iOS reference (at `034ccf35`):** `Packages/ShopsFeature/Sources/ShopsFeature/ShopsViews.swift:119-151` (`ShopStockView`: the shared tracker list, "Search stock", the sort and "Relevant now" sheet, rows with no box, section planks when the shop sells several kinds, the price at the trailing end, an item row opens its item ("Open <name>" action), the facts card pinned above as one stop); `ShopsFeature.swift:101-107` (`makeStock(shopID:time:)`: the list passes its picked time; nil for an unknown id), `:163-192` (bar = the shop's name + the farm line, back title, re-reads on appearance); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2211-2216` (a `shop` search result opens its stock at 9:00 AM). Not a `ReportableScreen`. Tests: `ShopsScreenTests.swift:80` `testTheRenderedStockDrawsItsFactsAndItsItemRowsOpenThem`; `Packages/AppShell/Tests/AppShellTests/ShopsWiringTests.swift:94` `testTheShopsHubRowOpensTheListAndARowPushesItsStock`, `:141` `testAStockItemOpensItsItemDetail`; `SearchTests.swift:690` `testABlacksmithSearchReturnsTheShopAndOpensItsStock`.

## Scope

- `ui/shops/ShopStockScreen.kt` (new): bar = the shop's name + the farm line, no co-op chrome; `StardewTrackerList` over ASV-511's model (list id `shops.stock`, "Search stock", sort and "Relevant now" sheet, no box, section planks, trailing price, an item row opens the item page with the custom action "Open <name>", a row with no item is text), the facts pinned above in one `StardewFactCard` (one node, its text the facts). Header-only while loading.
- `ui/shops/ShopsRoutes.kt` (edit): `shop/{id}` renders the page on every tab with a `ShopStockModel` per back-stack entry (A22) keyed on the farm id (A13); an optional `time` argument (`shop/{id}?time={time}`, same destination; default 900) carries the list's picked time, added as an overload `shop(tab, id, time)` beside ASV-500's `shop(tab, id)`, which search keeps calling; the list's row tap (ASV-513) passes its time; an unknown id still draws the Shops list in place.

## Out of scope

- Anything the list or the cart's page draws (ASV-513).

**Files:** new `ui/shops/ShopStockScreen.kt`; edit `ui/shops/{ShopsRoutes,ShopsListScreen}.kt`; tests edit `test/…/ui/shops/{ShopsScreenTest,ShopsScreenshotTest}.kt`; goldens `shops_stock_light.png`, `shops_stock_dark.png`. About 220 lines.

## Acceptance criteria

- [ ] `ShopsScreenTest`: `theRenderedStockDrawsItsFactsAndItsItemRowsOpenThem` (Pierre's on Spring 1: "Search stock"; one node holding the facts text; the Parsnip Seeds node holds "20g", at least 44 dp, its custom action "Open Parsnip Seeds" and its tap both push `tab/Explore/item/(O)472` (encoded); Wallpaper offers no action).
- [ ] Same test: `theShopsHubRowOpensTheListAndARowPushesItsStock` (hub → `tab/Explore/shops`; Pierre's row → bar "Pierre's General Store"; Back; the cart row → bar "Cart bundle items"), `aStockPageShowsTheListsPickedTime` (two steps on the list, then Pierre's: the facts hold "At 10:00 AM:"), `aStockItemOpensItsItemDetail` (Parsnip Seeds → the item page titled "Parsnip Seeds"), `aBlacksmithSearchReturnsTheShopAndOpensItsStock` (the search row reads "Blacksmith, Clint · Pelican Town, Shop" as Sprint 2 draws it; a tap → `tab/Explore/shop/blacksmith`, bar "Blacksmith").
- [ ] Goldens `shops_stock_{light,dark}.png` (Pierre's General Store, Spring 1, Year 1), exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 150 iOS lines: `ShopsViews.swift:119-151` 33, `ShopsFeature.swift:101-107,163-192` 37, `ShopsScreenTests.swift:80-101` 22, `ShopsWiringTests.swift:93-113,140-149` 31, `SearchTests.swift:688-704` 17, `AppShellCoordinator.swift:2211-2216` 6. | Budget (PROCESS). |
| The picked time reaches the page through an optional route argument. | iOS `makeStock(shopID:time:)` takes the list's time (`ShopsFeature.swift:90-91`); search opens at the default 9:00 AM (`AppShellCoordinator.swift:2214`), so ASV-500's `shop(tab, id)` keeps its meaning. |
| `aStockPageShowsTheListsPickedTime` is added. | It guards the argument the Android route adds; iOS passes the time in code, untested. |

## Close-out

(Implementer fills.)
