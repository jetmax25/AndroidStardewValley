# ASV-168: Build the Villagers grid

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-164, ASV-166, ASV-167, ASV-177 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagersListViewController.swift`;  tests `VillagersDisplayOptionsTests.swift`, `VillagersFeatureTests.swift`

## Scope

- `…/ui/villagers/VillagersGridScreen.kt`: the List pattern header ("Search villagers", Sort & filter), Romance as the one inline pill row and Sort in the sheet (list id `villagers`, extra `romance`; Romance "All" is the default; iOS `VillagersListViewController.swift` `pillSections = [romanceSectionTitle]`), framed tiles of `Villager_<Name>` art (portrait with gifts, iOS `VillagerQuickInfo` set) with the name as caption, three per row; the no-matches row clears the search, then sets Romance back to All.
- Tap a tile → `villager/{name}` (detail is ASV-169; until then the route's placeholder).
- `VillagersNavGraph.kt`: the `villagers` route renders this screen.
- Goldens light/dark, Compose UI tests.

## Out of scope

- The detail (ASV-169). Tablet two-pane (`openDetailBeside`, Sprint 9).

## Acceptance criteria

- [ ] `VillagersGridScreenTest`: 34 tiles; Romanceable shows 12; the Romance choice survives recreating the screen (store); search "abi" shows Abigail only; a search with no match shows the no-matches row and tapping it clears the search.
- [ ] Goldens: `villagers_grid_{light,dark}`, `villagers_grid_romanceable_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

