# ASV-410: Draw a pack villager's initials avatar where iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-407 (`StardewInitialsAvatar`), ASV-409, ASV-430 (`ItemDetailScreen.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Content packs toggle
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellContentPacks.swift:47-55` (`villagerAwareSprite`: the sprite, else — for a name with no item id — the initials avatar), `:57-61` (`villagerPortrait`, item detail's "Loved by"), `:64-70` (`initialsPortrait`: only for a name the loader lists as a villager, `Villager_<name>` prefix dropped; an item stays blank); wired at `AppShellCoordinator.swift:1277` (Gifts), `:2125` (search results), `:2441` (item detail "Loved by"), `:2601` (Villagers); test `AppShellTests/ContentPackWiringTests.swift:162` `testAPackVillagerWithNoArtGetsTheInitialsAvatarAndAnItemStaysBlank`.

## Scope

- A villager-aware art lookup in `…/ui/villagers/`: returns the exported sprite when `SpriteResolver` has one, else, for a name `GuideData.villagers()` lists (merged, ASV-408), `StardewInitialsAvatar` (ASV-407) at the same frame size; anything else keeps today's blank or placeholder (D11 untouched: old screens never call it).
- Used by: the Villagers grid (`VillagersGridScreen.kt`, `quickInfoArt` `Villager_<name>`), the villager page and Gifts (`VillagersNavGraph.kt` `spriteLookup`, `:78`), search results (`ui/search/SearchResults.kt`), and item detail's "Loved by" portraits (`ui/itemdetail/…`).
- A catalog entry is not needed (the avatar's own entry is ASV-407's); `ANDROID.md` gains one line on the lookup.

## Out of scope

- Pack villagers' schedules, heart events or art beyond the avatar (iOS has none).

**Files:** `…/ui/villagers/{VillagersNavGraph,VillagersGridScreen,GiftsListScreen,VillagerDetailScreen}.kt` (as the lookup reaches them), `…/ui/search/SearchResults.kt`, the item detail portrait call (`…/ui/itemdetail/ItemDetailScreen.kt`, ordered with ASV-430 — see Decisions), `docs/design-system/ANDROID.md`; tests new `test/…/ui/villagers/VillagerArtTest.kt`, golden `villagers_grid_pack_light`. About 250 lines.

## Acceptance criteria

- [ ] `VillagerArtTest` ports `testAPackVillagerWithNoArtGetsTheInitialsAvatarAndAnItemStaysBlank`: with the fixture pack on, "Pack Fixture" draws its initials in the grid, on Gifts, in a search result and in Amethyst's "Loved by"; an item with no sprite stays blank; Abigail keeps her sprite.
- [ ] Golden `villagers_grid_pack_light` (fixture pack on; tie-free sizes); every existing villager golden unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Item detail's portrait lookup is one call-site edit; it lands **after** ASV-430's "Add to to-do" edit of `ItemDetailScreen.kt` (this ticket depends on ASV-430). | Both edit the file; one owner per stage (LANES rule 1). |

## Close-out

(Implementer fills.)
