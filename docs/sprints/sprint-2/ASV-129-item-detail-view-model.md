# ASV-129: Build the item detail view model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-120 |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info
**iOS reference (at `034ccf35`):** `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailViewModel.swift:6-285`; `AppShellCoordinator.swift:2468-2478` (`tablePrice`: a dish's `stats.price` > 0, else a museum price > 0); tests `Packages/ItemDetailFeature/Tests/ItemDetailFeatureTests/ItemDetailViewModelTests.swift`.

## Scope

- `itemdetail/ItemDetailViewModel.kt` (new; state flow), everything but status and domain detail:
  - title (item name, else "Item"), sprite key, category (else "Category not listed");
  - sell prices: only qualities with a price ("Regular", "Silver", "Gold", "Iridium", `"<n>g"`); with none of its own, the table price as Regular; none at all → "Sell price not listed";
  - season from the current farm (reloads on farm flow), sources for the season or all (`showAllSeasons`), `canShowAllSeasons`, "No source listed in the guide yet.", "Not in season in <Season>. In season: <A, B and C>.";
  - a source row: kind label (fish → "Fishing", grow → "Grow", forage → "Forage", museum-find → "Found", else capitalised), `"<kind>: <detail>"`, conditions joined by " · " (seasons or "All seasons", `"<h> to <h>"` with 26 = 2am, weather unless `any`), link item when the detail names another item exactly (never itself);
  - loved by (taste love only), needed-for groups in order Bundles, Recipes, Quests, Special orders, Museum, Shipping (empty groups dropped; `"<owner> × <n>"` when n > 1; link when the owner id is an item);
  - `reportContext = "Item: <title>"`.
- `itemdetail/ItemDetailStrings.kt`: every string above, English constants.
- `itemdetail/TablePrice.kt`: the `tablePrice` port.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/itemdetail/{ItemDetailViewModel,ItemDetailStrings,TablePrice}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/itemdetail/ItemDetailViewModelTest.kt`.

## Out of scope

- "Your status" entries and the domain-detail row (ASV-133). Show on map (S7) and Add to to-do (S6): hidden.

## Acceptance criteria

- [x] `ItemDetailViewModelTest` ports iOS `ItemDetailViewModelTests.swift` cases 49-245 and 366-401 (all except status, domain row, map, to-do and UIKit hosting) by name.
- [x] Real data: Parsnip (`(O)24`) shows Regular 35g, Silver 43g, Gold 52g, Iridium 70g; in summer "Not in season in Summer. In season: Spring."; its source "Grow: Parsnip Seeds" links to Parsnip Seeds (`(O)472`); Needed for = Bundles (Spring Crops Bundle), Recipes (Parsnip Soup, Farmer's Lunch): standard bundles only (ASV-120); loved by Pam.
- [x] Coffee Bean (`(O)433`) source "Grow: Coffee Bean" does not link (itself); Fried Egg (`(O)194`, no own price) shows "Regular 35g" from `Recipes.json` `stats.price`, and "No source listed in the guide yet."
- [x] An unknown id has title "Item" and no sections.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The view model is an `androidx.lifecycle.ViewModel` with one `state: StateFlow<ItemDetailState>`; its primary constructor takes `farmContext: Flow<FarmContext>`, `loadGraph` and `tablePrice` lambdas; a secondary constructor wires `GuideData` + `FarmStore` (`currentFarmContext`). | JVM-testable with a real `ItemGraph` over hand-made rows (the iOS `FakeGraph` role) without Room; same pattern ASV-126 names (`ViewModel` + `StateFlow`). `lifecycle-viewmodel` already arrives through `activity-compose`, so no build file edit. |
| An unknown id: title "Item", every list empty and every message (including "Sell price not listed") null. | Acceptance "no sections"; ASV-131 shows "This item isn't in the guide." for it instead. iOS would still compute the empty-section messages. |
| A table that fails to load reads as an unknown item; a farm flow that fails before any emission uses a new farm's season (spring); cancellation is rethrown and never reported. | Brief: async work must never reach an unhandled-error path; a crash in `viewModelScope` would take the app down. |
| iOS `testAnItemWithNoPriceInAnyTableSaysSo` uses Apple `(O)613`; the port uses Topaz Node `(O)10`. | The pinned `Items.json` gives Apple its own prices (100/125/150/200g), so the iOS case's premise does not hold on this data; Topaz Node has no price in any table. |
| iOS cases skipped: status (`:284`, `:303`, `:388` farm switch re-reads status), domain row, map, to-do and UIKit hosting (`:307-364`, `:417-470`). `openItem` / `openVillager` / `report()` callbacks are not in the view model: the row carries `itemId`, and `reportContext` is the string. | Out of scope (ASV-133, S6, S7); navigation and the composer belong to the screen (ASV-131). |
| `TablePrice` matches the dish by `Recipes.json` row id (= the dish's item id) and museum prices from `Museum.json` by name through `ItemGraph.itemNamed`. | iOS reads `GDDish.itemID` and the museum service's records, which are seeded from the same tables. |

## Close-out

- Files: `itemdetail/{ItemDetailViewModel,ItemDetailStrings,TablePrice}.kt`, `ItemDetailViewModelTest.kt` (31 tests: 24 iOS ports by name, 3 real-data acceptance cases, 4 Android load, failure and cancel cases).
- "Needed for" comes from `ItemGraph.neededFor` (standard bundles only, ASV-120). This ticket does not touch status or the Community Center domain.
- Validate command: `BUILD SUCCESSFUL`, `Reference data ok.`, `placeholders 0`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
