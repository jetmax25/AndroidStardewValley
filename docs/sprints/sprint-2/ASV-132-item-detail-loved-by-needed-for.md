# ASV-132: Item detail: "Loved by" tiles and "Needed for"

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-131, ASV-166 (S3) |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info
**iOS reference (at `034ccf35`):** `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailView.swift:99-131` (`lovedBy` section hidden when empty; `neededFor` with the "Nothing listed in the guide yet." row, group titles as centred heading rows, linked rows); `:275-310` (`VillagerTiles`: villager tiles in the tile-column rule, tap opens the villager); `AppShellContentPacks.swift:59-71` (portrait: the villager's asset, else the initials avatar).

## Scope

- `ui/itemdetail/ItemLovedBy.kt`: plank "Loved by", villager tiles with S3 ASV-166 `StardewTileGrid` (portrait by villager name through `SpriteResolver`), tap → `openVillager(name)`; omitted when empty.
- `ui/itemdetail/ItemNeededFor.kt`: plank "Needed for", empty message, groups as centred heading rows (ASV-127), rows with `Opens` and `openItem` when linked.
- `ItemDetailScreen.kt`: fill the two slots. `openVillager(name)` navigates to `villager/{name}` (ASV-131) on the current tab; S3 ASV-167/169 fill that route, nothing to repoint.

Files: `ui/itemdetail/{ItemLovedBy,ItemNeededFor,ItemDetailScreen}.kt`, tests and goldens in `app/src/test/.../ui/itemdetail/`.

## Out of scope

- The initials avatar for a missing portrait (S3 ASV-166/168 owns `StardewInitialsAvatar`; a missing portrait draws a blank frame meanwhile).

## Acceptance criteria

- [ ] Goldens: `item_prismatic_shard_light` (33 loved-by tiles, Needed for: Bundles The Missing Bundle, Museum Prismatic Shard), `item_parsnip_needed_light` (Needed for: Bundles Spring Crops Bundle ×1; Recipes Parsnip Soup, Farmer's Lunch; no remixed bundle), `item_coffee_bean_light` (no Loved by plank, "Nothing listed in the guide yet.").
- [ ] Tests: "Recipes" group title is a TalkBack heading; tapping "Parsnip Soup" opens its item id; tapping Abigail's tile calls `openVillager("Abigail")`.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
