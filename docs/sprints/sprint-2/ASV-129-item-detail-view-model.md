# ASV-129: Build the item detail view model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-120 |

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

- [ ] `ItemDetailViewModelTest` ports iOS `ItemDetailViewModelTests.swift` cases 49-245 and 366-401 (all except status, domain row, map, to-do and UIKit hosting) by name.
- [ ] Real data: Parsnip (`(O)24`) shows Regular 35g, Silver 43g, Gold 52g, Iridium 70g; in summer "Not in season in Summer. In season: Spring."; its source "Grow: Parsnip Seeds" links to Parsnip Seeds (`(O)472`); Needed for = Bundles (Quality Crops Bundle × 5, Spring Crops Bundle, Spring Crops Bundle), Recipes (Parsnip Soup, Farmer's Lunch); loved by Pam.
- [ ] Coffee Bean (`(O)433`) source "Grow: Coffee Bean" does not link (itself); Fried Egg (`(O)194`, no own price) shows "Regular 35g" from `Recipes.json` `stats.price`, and "No source listed in the guide yet."
- [ ] An unknown id has title "Item" and no sections.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
