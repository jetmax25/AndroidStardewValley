# ASV-132: Item detail: "Loved by" tiles and "Needed for"

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-131, ASV-166 (S3) |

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

- [x] Goldens: `item_prismatic_shard_light` (33 loved-by tiles, Needed for: Bundles The Missing Bundle, Museum Prismatic Shard), `item_parsnip_needed_light` (Needed for: Bundles Spring Crops Bundle ×1; Recipes Parsnip Soup, Farmer's Lunch; no remixed bundle), `item_coffee_bean_light` (no Loved by plank, "Nothing listed in the guide yet.").
- [x] Tests: "Recipes" group title is a TalkBack heading; tapping "Parsnip Soup" opens its item id; tapping Abigail's tile calls `openVillager("Abigail")`.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The tiles use `StardewTileStack`, the non-lazy form of the S3 ASV-166 tile grid, not the lazy `StardewTileGrid` itself. | The item screen is a plain `verticalScroll` column; a lazy list inside it cannot measure. Same column rule and tiles; iOS also draws a plain `Grid` here. |
| Portrait: `StardewTileForm.Villager(name, portrait = name)`, the sprite resolved by the villager's name. | iOS `villagerPortrait` is `imageNamed(name)`; every `Villagers.json` name has an imageset in `SPRITES.json` (Abigail, Pam, ...). |
| `ItemDetailStrings.kt` gets the three strings ("Loved by", "Needed for", "Nothing listed in the guide yet."), and `StardewShell.kt`'s item destination passes `onOpenVillager = navigator.openVillager(tab, name)`. | Both are needed to fill the slots: strings live with the other item strings, and the shell is the only place a tab is known. Two-line edit in the shell. |
| `ItemDetailScreen(itemId, ...)` gains a required `onOpenVillager`; the view-model overload gets it with a no-op default. | Mirrors `onOpenItem` / `onOpenDomain`; the shell must wire it, tests may omit it. |
| `item_prismatic_shard_light` compares at a 0.25% change threshold (the others keep 0.05%). | Linux CI resampled ~8,300 portrait pixels (0.15% of the 822x6800 shot, all inside the 33 tiles); a missing tile or changed row differs by more than 0.25% (~14,000 px). |
| The new goldens use taller method-level qualifiers (Prismatic Shard 3400dp, Parsnip 1600dp, Coffee Bean 1400dp). | So each shot shows both sections whole; the class default (1100dp) cuts Prismatic Shard's 11 tile rows. |

## Close-out

- `ui/itemdetail/ItemLovedBy.kt` (plank + villager tiles, omitted when empty), `ui/itemdetail/ItemNeededFor.kt` (plank, empty message, heading group rows, linked rows with `Opens`), slots filled in `ItemDetailScreen.kt`; shell wires `openVillager(tab, name)` via `ShellNavigator`/`ShellRoutes`.
- New goldens: `item_prismatic_shard_light` (33 tiles; Bundles: The Missing Bundle; Museum: Prismatic Shard), `item_parsnip_needed_light` (Loved by Pam; Bundles: Spring Crops Bundle; Recipes: Parsnip Soup, Farmer's Lunch), `item_coffee_bean_light` (no Loved by plank, "Nothing listed in the guide yet.").
- Re-recorded goldens, changed only by the added "Loved by" / "Needed for" sections (everything below "How to get it now" moves down): `item_parsnip_light`, `item_parsnip_dark`, `item_parsnip_all_seasons_light`, `item_fried_egg_light`, `item_pufferfish_status_light`, `item_pufferfish_status_dark`. `item_missing_light` unchanged.
- Tests (`ItemDetailScreenTest`): "Recipes"/"Bundles" are headings and "Parsnip Soup" opens `(O)199`; Abigail's tile calls `onOpenVillager("Abigail")`; Coffee Bean has no "Loved by"; through the shell, Abigail's tile lands on `tab/Explore/villager/{name}` with `name = Abigail` on the Explore graph.
