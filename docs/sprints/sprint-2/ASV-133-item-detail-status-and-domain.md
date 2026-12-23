# ASV-133: Item detail: "Your status" and the domain-details row

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-131, ASV-123 |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info
**iOS reference (at `034ccf35`):** `ItemDetailView.swift:133-172` (status rows: box, `InPlace` accessory, whole-row tap toggles; "Shipped · Not tracked yet"; domain button before the report); `ItemDetailViewModel.swift:235-253` (`toggle` re-reads; `domainDetailTitle` "<name> details" / "More details"); `AppShellCoordinator.swift:2480-2520` (`itemStatus`: Caught, Cooked, Donated, Community Center records titled by bundle or "bundle: record"), `:2378-2420` (`domainDetail(for:)`: Fishing, Crops, Cooking, Museum, Equipment, Books in that order); `EquipmentFeature.swift:127-134`, `ExtrasFeature.swift:90-92` (equipment and book id lookups).

## Scope

- `itemdetail/ItemStatus.kt`: status entries for the current farm: "Caught" (`fish` domain, entity = item id, per-player), "Donated" (`museum` domain, ASV-008 keys, `tools/build_v4_id_map.py:262-268`), one row per **standard** Community Center record of the item from ASV-123 `standardRecords` (`ccStandard` keys, whatever the remix setting or route, as iOS `itemStatus` reads `communityCenterService.rooms()`, `AppShellCoordinator.swift:2509-2519`; a record whose name resolves to no item, e.g. "Parsnip High Quality", shows on none; title = bundle name, or "<bundle>: <record>" when the record's name differs), each with a toggle through `FarmStore`; then the fixed "Shipped" row with "Not tracked yet".
- `itemdetail/ItemDomain.kt`: the domain lookup (fish, crop, dish = `Recipes.json` id, museum, weapon/ring/boots/hat/trinket by item id via `untypedTable`, book) → its name.
- `ui/itemdetail/ItemStatusSection.kt` and the domain button ("<name> details") above "Report incorrect info"; it opens the named Coming soon "<name> details" until that feature's sprint binds it.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/itemdetail/{ItemStatus,ItemDomain,ItemDetailViewModel,ItemDetailStrings}.kt` (status list, domain title, re-read after a toggle), `ui/itemdetail/{ItemStatusSection,ItemDetailScreen}.kt`, tests and goldens in `app/src/test/.../itemdetail/` and `.../ui/itemdetail/`.

## Out of scope

- "Cooked" (no cooking store before S4 Cooking; added there). The domain screens themselves.

## Acceptance criteria

- [x] `ItemStatusTest` (Room in-memory): Parsnip on a new standard farm has exactly one Community Center row, "Spring Crops Bundle", not done (no Quality Crops row); toggling writes `ccStandard` / `spring-crops-bundle.(O)24` once and re-reads done; on a remixed farm and on a Joja farm the same single row shows and toggles the same `ccStandard` key (never `ccRemixed`); Pufferfish has "Caught" and a "Specialty Fish Bundle" row; a farmhand's Caught is stored under its `playerId`.
- [x] `ItemDomainTest`: Pufferfish → "Fishing", Parsnip → "Crops", Fried Egg → "Cooking", Prismatic Shard → "Museum"; an item in none → no row.
- [x] Goldens: `item_pufferfish_status_light`, `item_pufferfish_status_dark`.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Cooked" waits for S4 Cooking. | iOS reads it from the cooking checklist's store, which Android does not have yet. |
| A Community Center row matches by the record's **name** through the graph (`itemNamed(record.itemName)`), not by `StandardRecord.itemId`. | iOS `itemStatus` matches `item(named: record.name)`. `StandardRecord.itemId` is not that rule: for a name that resolves to no item it falls back to the row's own `itemId`, which is null for the Quality Crops rows (e.g. "Parsnip High Quality"), so those show on no item either way (reason corrected by ASV-603, BACKLOG 8.3.6). |
| "Caught" is keyed by the `Fish.json` row id; "Donated" by the `Museum.json` row id, one row per museum record whose name resolves to the item. | The ASV-008 keys (`tools/build_v4_id_map.py:204-205`, `:262-275`); a fish row id equals its item id. |
| Status reads and writes the host's view (`playerId = ""`); `ItemStatus.entries` takes a `playerId` for later. | Android has no viewing-player choice yet; per-player storage is `FarmStore`'s (`ProgressScope`), tested with a farmhand id. |
| No farm: no status rows, only "Shipped". | A check-off needs a farm to write to. |
| Every toggle goes through `FarmStore.toggleCompleted` (read and write in one transaction), then the view model re-subscribes the status. | iOS `toggle` re-reads; re-subscribing re-reads even from a source that does not notify. |
| A failing status read shows no rows; a failing toggle changes nothing; a failing domain lookup hides only the button; cancellation is rethrown. | Binding review note (async errors); the rest of the item still shows. |
| Domain button: every domain (Fishing, Crops, Cooking, Museum, Equipment, Books) opens Coming soon "<name> details" through `ShellNavigator.openComingSoon` (`StardewShell.kt` `sharedTabDestinations`). | No domain screen exists in the Compose shell yet; each domain's sprint binds its screen in that one place. |
| The domain button sits alone above "Report incorrect info". | iOS pairs it with "Add to to-do" (SVG-405), which Android does not have yet (S7). |
| The existing ASV-131 goldens were re-recorded on a new summer farm with the real status and domain. | Every known item now shows "Your status" and its domain button, as on iOS. |

## Close-out

- `itemdetail/ItemStatus.kt` (Caught, Donated, standard Community Center rows; toggle through `FarmStore`), `itemdetail/ItemDomain.kt` (iOS order), `ItemDetailViewModel` (status re-subscribed on each current-farm emission and after each toggle; `domainDetailTitle`), `ui/itemdetail/ItemStatusSection.kt` (box, `InPlace`, whole-row tap, fixed "Shipped · Not tracked yet"), the domain button in `ItemDetailScreen.kt`, wired to Coming soon in `StardewShell.kt`.
- Tests: `ItemStatusTest` (8, Room in-memory, incl. remixed and Joja farms, a farmhand, and the view model re-reading on a same-season farm switch and after a toggle), `ItemDomainTest` (9), 7 new `ItemDetailViewModelTest` cases (state, toggle re-read, failing read / toggle / domain, cancellation), one `ItemDetailScreenTest` (row toggle, domain button → `tab/Explore/soon/named/{feature}` = "Fishing details").
- Goldens: `item_pufferfish_status_light`, `item_pufferfish_status_dark`; `item_parsnip_light`, `item_parsnip_dark`, `item_parsnip_all_seasons_light`, `item_fried_egg_light` re-recorded.
- Validate command green locally (BUILD SUCCESSFUL; all four checkers ok).
