# ASV-511: Port the shops catalog, a shop's stock model and the Center reads Shops needs

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-510 (`shops/ShopsTables.kt`, `shops/ShopHours.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Shops
**iOS reference (at `034ccf35`):** `Packages/ShopsFeature/Sources/ShopsFeature/ShopsRows.swift:5-21` (`ShopRow`: id, title, subtitle "Pierre · Pelican Town", badge = the status text, no box), `:23-44` (`ShopStockRow`: id = the stock's index, title, subtitle "<seasons> · <condition>", section = the kind's title only when the shop sells more than one kind, trailing price, `relevantNow` nil when sold all year, the linked item, no box), `:46-83` (`ShopsText`: season names, "Items" / "Recipes" / "Animals" / "Buildings", `number` with en-US grouping ("25,000"), `days` ("every day" for all seven, else "A, B and C"), `list`), `:85-149` (`ShopsCatalog`: `status` on the farm's day at a time with `ccRestored`; `rows(time)`; `stockRows`; `price` "250g", "500 Qi Coins", "5 × Iridium Ore" (the item graph's name, else "items"); `linkedItem`: an item row its item, a recipe whose ref id is an item the graph knows, never an animal or building); `ShopsViewModels.swift:112-193` (`ShopStockViewModel`: list id `shops.stock`, "Search stock", "The app lists none of this shop's stock."; the tracker menu with "Relevant now", no Completed section; `init?` nil for an unknown id; `facts`: "Run by <owner>, <place>", "Hours: <open> to <close>", "Open <days>", "At <time>: <status>", the closure's note, the shop's note, "Part of the stock changes from day to day and is not listed." when it rotates and lists stock, the no-stock line; `openItem`); `ShopsFeature.swift:71-77` (`today`, `hours`); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:895-896` (`ccRestored` and `bundleRooms` read the Community Center service's rooms), `:903-908` (`isCommunityCenterRestored`: restored once there are bundles and every one is complete); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDCommunityCenterService.swift:24-55` (the service's rooms: the farm's stored standard bundles, each item's `travelingMerchant` and its availability from the bundle row's seasons, `SDContentTopUp.swift:67-82`). Tests: `ShopsViewModelTests.swift:135` `testRelevantNowInSummerHidesASpringOnlySeed`, `:154` `testAnItemRowOpensItsItemAndANullRowIsText`, `:167` `testPricesReadInTheirCurrency`, `:177` `testKindsAreSectionsAndRecipesLinkTheirItem`, `:186` `testTheFactsCardSaysWhoWhereWhenAndTheNotes`; `Packages/AppShell/Tests/AppShellTests/ShopsWiringTests.swift:48` `testCCRestoredIsTheCommunityCenterServices`; test bed `ShopsTestBed.swift:49-124`.

## Scope

- `…/shops/ShopsCatalog.kt` (new): `ShopRow` and `ShopStockRow` as `TrackerRow`s (`ui/design/TrackerList.kt:14`; `isToggleable = false`, never completed), `ShopsText`, `ShopsCatalog(tables, itemNames, context: FarmContext, ccRestored: Boolean)` with `status`, `rows(time)`, `stockRows`, `price` (grouping as `NumberFormatter` en-US `.decimal`), `linkedItem`.
- `…/shops/ShopStockModel.kt` (new): iOS `ShopStockViewModel` over `ShopsCatalog`, `ListDisplayOptionsStore` list id `shops.stock` (`trackerMenu`, `TrackerList.kt:156`, with `showsCompletedSection = false`; "Relevant now" on by default) and the farm's context; `of(shopId, time)` null for an unknown id; `facts` (lines joined by newline), `visibleRows`, `openItem`. Re-reads on a farm change (A13: keyed on the farm id).
- `…/shops/ShopsCenter.kt` (new): what Shops reads of the Community Center, read only: `standardRooms(farm): Flow<List<CcRoom>>` = `CommunityCenterRooms.rooms` (`checklists/communitycenter/CommunityCenterRooms.kt:92`) of the farm read with Remixed Bundles off (iOS's service holds the standard records whatever the setting); `isRestored(rooms)` = there are bundles and every one is complete (iOS `isCommunityCenterRestored`). No write: Shops never toggles a bundle item.

## Out of scope

- The shops list model, the cart alert and the cart's items (ASV-512). The screens (ASV-513, ASV-514).

**Files:** new `…/shops/{ShopsCatalog,ShopStockModel,ShopsCenter}.kt`; tests new `test/…/shops/{ShopStockModelTest,ShopsCenterTest}.kt`, edit `test/…/shops/ShopsFixtures.kt` (the test bed's fixed farm and the fake rooms). About 400 lines.

## Acceptance criteria

- [ ] `ShopStockModelTest` (the bundled tables; `ListDisplayOptionsStore` over Robolectric prefs): `relevantNowInSummerHidesASpringOnlySeed` (Parsnip Seeds' subtitle "Spring", hidden in Summer, shown by "Show all"), `anItemRowOpensItsItemAndANullRowIsText` (Parsnip Seeds → `(O)472`; Wallpaper and Flooring open nothing; both Grass Starters → `(O)297`, sections "Items" and "Recipes"; row ids unique), `pricesReadInTheirCurrency` ("20g", "25,000g", every Casino row ends " Qi Coins", Mega Bomb "5 × Iridium Ore"), `kindsAreSectionsAndRecipesLinkTheirItem`, `theFactsCardSaysWhoWhereWhenAndTheNotes` (Pierre's six lines on Spring 3 at 10:00 AM, word for word as iOS `:190-197`; the cart's facts hold "Open Friday and Sunday" and the no-stock line; `of("nope")` is null).
- [ ] `ShopsCenterTest` (`RoomTestDb`): `ccRestoredIsTheCommunityCenterServices` (iOS's three cases over the farm's real standard bundles: one open bundle → not restored; every bundle checked → restored; and `isRestored` of rooms with no bundle → false), `aRemixedFarmStillReadsTheStandardBundles`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 450 iOS lines: `ShopsRows.swift` 149, `ShopsViewModels.swift:112-193` 82, `ShopsFeature.swift:71-77` 7, `AppShellCoordinator.swift:895-896,903-908` 8, `ShopsViewModelTests.swift:126-204` 79, `ShopsWiringTests.swift:47-66` 20, `ShopsTestBed.swift:49-124` 76, plus the Center reads (`SDCommunityCenterService.swift:24-55` 32). | Budget (PROCESS). |
| The Center's rooms are `CommunityCenterRooms` read as a standard farm, not a new reader. | Reuse; iOS's service reads the stored standard bundles (`SDCommunityCenterService.swift:24-55`), which is what `CommunityCenterRooms` builds for a farm with Remixed Bundles off. |
| `ccRestoredIsTheCommunityCenterServices` checks bundles off in the farm's store rather than stubbing rooms. | Android has no Community Center service to stub; the store is the source the screen reads. |
| `aRemixedFarmStillReadsTheStandardBundles` is added. | The Android reader switches on the setting; iOS's does not (gate G2 KnownLimit: remixed picks are not counted). |

## Close-out

(Implementer fills.)
