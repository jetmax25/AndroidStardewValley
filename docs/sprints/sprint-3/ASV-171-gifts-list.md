# ASV-171: Build the Gifts list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-164, ASV-166, ASV-167, ASV-177, S2 ASV-131 |

**Parity row:** `docs/parity/MATRIX.md` → Gifts (+ gave today)
**iOS reference (at `034ccf35`):** `Packages/GiftsFeature/Sources/GiftsFeature/GiftsListViewController.swift`, `GiftsViewModel.swift` (`itemCategories`); tests `GiftsDisplayOptionsTests.swift`, `GiftsFeatureTests.swift`

**Starts only after** Sprint 2 ASV-131 (universal item detail, `item/{id}`) is merged on `master`: the list's only action is opening an item.

## Scope

- `…/ui/villagers/GiftsListScreen.kt`: List pattern header (search, Sort & filter; list id `gifts`), every gift item once as a tile under its category plank (A–Z, "Other" last), items ordered by the sort, in a lazy grid (no paging; ASV-164 decision); tapping a tile calls `openItem(id)`.
- `VillagersNavGraph.kt`: the `gifts` route renders this screen.

## Out of scope

- "Gave as gift today" (lives on a villager's gifts, ASV-169: the item-keyed list has no villager).

## Acceptance criteria

- [ ] `GiftsListScreenTest`: planks in A–Z with "Other" last; each item once; search narrows; A–Z sort survives recreating the screen; tapping Amethyst opens the item detail route for its item id.
- [ ] Goldens: `gifts_list_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

