# ASV-410: Draw a pack villager's initials avatar where iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-407 (`StardewInitialsAvatar`), ASV-409, ASV-430 (`ItemDetailScreen.kt` order) |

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

- [x] `VillagerArtTest` ports `testAPackVillagerWithNoArtGetsTheInitialsAvatarAndAnItemStaysBlank`: with the fixture pack on, "Pack Fixture" draws its initials in the grid, on Gifts, in a search result and in Amethyst's "Loved by"; an item with no sprite stays blank; Abigail keeps her sprite.
- [x] Golden `villagers_grid_pack_light` (fixture pack on; tie-free sizes); every existing villager golden unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Item detail's portrait lookup is one call-site edit; it lands **after** ASV-430's "Add to to-do" edit of `ItemDetailScreen.kt` (this ticket depends on ASV-430). | Both edit the file; one owner per stage (LANES rule 1). |
| The avatar reaches the design components through a new design hook, `LocalStardewArtFallback` (`ui/design/StardewArtFallback.kt`), read by `StardewPortraitArt` at four call sites: `StardewTileGrid.kt` (the villager portrait and the composite art), `StardewDetailHeader.kt` (the header art) and `StardewRow.kt` (the row sprite). Files outside the Files line, recorded. | Android's components take art by iOS asset name, so a feature cannot hand them an image as iOS's `sprite` closure does. The hook is null by default (every other place keeps its blank). `StardewArtImage` itself was not edited because `StardewArt.kt` has an open PR (ASV-452, #241; LANES rule 1). |
| Each place's villager set is the names it already read from `GuideData.villagers()` or a table merged on it: the grid's rows, the villager page's row, item detail's "Loved by" names (merged gift tastes), a search's `VILLAGER` results (ASV-409's rebuilt index). | The same set iOS checks (`content.villagers()`), with no second read and no blank first frame. |
| "On Gifts" is the villager page's header. `VillagersNavGraph.kt` and `GiftsListScreen.kt` are unchanged. | iOS's villager-keyed gifts page (`GiftDetailViewController`) has been unreachable since SVG-486, and Android merged it into the villager page (ASV-169). The item-keyed Gifts list draws item tiles, which iOS's lookup never draws initials for. `VillagersDependencies.sprite` (a drawable id) draws no portrait on the Compose screens. |
| In the grid, a pack villager's tile art is square (`VillagersGridMetric.INITIALS_ASPECT`), not 300 × 152. | iOS's tile takes the image's own aspect, and the avatar image is square. |
| The tests read the drawn avatars through a test-only probe (`LocalVillagerInitialsProbe`). | The avatar is not a TalkBack node, and the tiles and rows clear their children's semantics. |

## Close-out

- Lookup: `ui/villagers/VillagerArt.kt`. `VillagerArt.initialsFor(assetName, itemId)` returns null for an item id, an exported sprite (`SpriteResolver.find`) or a name no listed villager has. Otherwise it returns the villager, with the `Villager_` prefix dropped. `ProvideVillagerArt` hands the lookup to the design hook.
- Places: the Villagers grid (`VillagersGridScreen.kt`), the villager page's header (`VillagerDetailScreen.kt`), search rows with no item id (`SearchResults.kt`) and item detail's "Loved by" (`ItemDetailScreen.kt`, one call site, after ASV-430).
- Tests: `VillagerArtTest` (8 cases) covers the iOS test's assertions and each place with the `test` pack on. "Pack Fixture" draws initials in the grid, on the villager page, in a search result and in Amethyst's "Loved by". Abigail's page and an Abigail search draw none. With the pack off, the grid draws none. An item id or a non-villager name stays blank.
- Golden: `villagers_grid_pack_light`. "Pack Fixture"'s name wraps, so its row is taller; the art sits at the bottom and the name is centred in the slack (ASV-449). The other villager goldens are unchanged.
- Validate: `verifyRoborazziDebug lintDebug` green locally (4 GB heap).
