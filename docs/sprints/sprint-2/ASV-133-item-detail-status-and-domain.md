# ASV-133: Item detail: "Your status" and the domain-details row

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-131, ASV-123 |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info
**iOS reference (at `034ccf35`):** `ItemDetailView.swift:133-172` (status rows: box, `InPlace` accessory, whole-row tap toggles; "Shipped · Not tracked yet"; domain button before the report); `ItemDetailViewModel.swift:235-253` (`toggle` re-reads; `domainDetailTitle` "<name> details" / "More details"); `AppShellCoordinator.swift:2480-2520` (`itemStatus`: Caught, Cooked, Donated, Community Center records titled by bundle or "bundle: record"), `:2378-2420` (`domainDetail(for:)`: Fishing, Crops, Cooking, Museum, Equipment, Books in that order); `EquipmentFeature.swift:127-134`, `ExtrasFeature.swift:90-92` (equipment and book id lookups).

## Scope

- `itemdetail/ItemStatus.kt`: status entries for the current farm: "Caught" (`fish` domain, entity = item id, per-player), "Donated" (`museum` domain, ASV-008 keys, `tools/build_v4_id_map.py:262-268`), one row per Community Center record of the item from ASV-123 slots (title = bundle name, or "<bundle>: <record>" when the record's name differs), each with a toggle through `FarmStore`; then the fixed "Shipped" row with "Not tracked yet".
- `itemdetail/ItemDomain.kt`: the domain lookup (fish, crop, dish = `Recipes.json` id, museum, weapon/ring/boots/hat/trinket by item id via `untypedTable`, book) → its name.
- `ui/itemdetail/ItemStatusSection.kt` and the domain button ("<name> details") above "Report incorrect info"; it opens the named Coming soon "<name> details" until that feature's sprint binds it.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/itemdetail/{ItemStatus,ItemDomain}.kt`, `ui/itemdetail/{ItemStatusSection,ItemDetailScreen}.kt`, tests and goldens in `app/src/test/.../itemdetail/` and `.../ui/itemdetail/`.

## Out of scope

- "Cooked" (no cooking store before S4 Cooking; added there). The domain screens themselves.

## Acceptance criteria

- [ ] `ItemStatusTest` (Room in-memory): Parsnip on a new standard farm has a "Spring Crops Bundle" row (and the Quality Crops row only on a remixed farm that places it), not done; toggling writes the ASV-008 key once and re-reads done; Pufferfish has "Caught" and a "Specialty Fish Bundle" row; a farmhand's Caught is stored under its `playerId`.
- [ ] `ItemDomainTest`: Pufferfish → "Fishing", Parsnip → "Crops", Fried Egg → "Cooking", Prismatic Shard → "Museum"; an item in none → no row.
- [ ] Goldens: `item_pufferfish_status_light`, `item_pufferfish_status_dark`.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Cooked" waits for S4 Cooking. | iOS reads it from the cooking checklist's store, which Android does not have yet. |

## Close-out

(Implementer fills.)
