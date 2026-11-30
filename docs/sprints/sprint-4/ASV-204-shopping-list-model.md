# ASV-204: Port "What can I fill this season": the bundle shopping list model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-201 |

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

- [ ] `BundleShoppingListTest` (real tables): a new standard farm in Spring lists Parsnip under Crops in season; a Summer-only item is out of season with "Next in Summer"; two quality requirements of one item stay two lines; a checked slot leaves its line's quantity; a completed bundle contributes nothing; a remixed farm's placed remixed-only bundle contributes its rows; counts of in-season and out-of-season lines on a new farm in Spring are computed from `Bundles.json` in the test and match.
- [ ] Ports the `CommunityCenterShoppingTests` builder and view-model cases (named in Close-out).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
