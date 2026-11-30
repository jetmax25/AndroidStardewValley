# ASV-202: Port the Community Center list model: season, Missing | All, sort and search

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-201 |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterViewModel.swift:15-20` (sort, `showOnlyIncomplete`, `seasonFilter` default All, SVG-152), `:123-209` (`filteredByChoice`, `visibleItems`, `emptyState`, `plank`, `listID`, `seasonExtra`, `pillSections`, `apply`, `seasonSection`, `perform`); `CommunityCenterListViewController.swift:172-212` (`repaint`: a search keeps a bundle whose name matches whole, else the matching rows); `ItemInfoDetailViewController.swift:142-172` (the bundle screen's search over its own rows); tests `CommunityCenterDisplayOptionsTests.swift`, `CommunityCenterFeatureTests.swift`.

## Scope

- `…/checklists/communitycenter/CommunityCenterListModel.kt` (new), pure over ASV-201's `CcRoom`/`CcBundle`:
  - `apply(options: ListDisplayOptions)`: sort (`IN_GAME` via `villagers/CalendarSort.kt` `sortedInGameOrder` by item id, money rows after, A–Z; `ALPHABETICAL` by name), Missing | All (`showCompleted`), season extra `season` (`spring`…`winter`, absent = All).
  - `visibleItems(bundle)`: season keeps items available in that season **or with no season**; Hide completed clears a completed bundle whole; rooms and bundles keep order, only items move.
  - `sections(rooms, search)`: one section per bundle with its visible rows; search keeps a bundle whose name matches whole, else its matching rows; bundles with no row left out.
  - `emptyState(bundles, search)`: `ListEmptyState` resolved as iOS (`AllDone` with Hide completed, `NoMatches` with a season filter or search); `perform(state)`: `AllDone` → show completed, `NoMatches` → clear the season (the screen clears the search first).
  - `plank(bundle)`: `StardewPlankForm.Progress(name, null, completedCount, needed)`, the bundle's own count whatever is hidden.
  - `menu(store)` (placeholder "Search bundle items", iOS `StardewListHeader.swift:270`): `ListDisplayOptionsMenu.saved("communityCenter.items", …)` with a Season section (key `Season`, choices "All seasons"/pill "All" default, then Spring…Winter) and pill rows `[Season, Completed]` (iOS `pillSections`).
- Both the list (ASV-211) and the bundle screen (ASV-212) use this model and the **same** list id, as iOS does.

Files: `…/checklists/communitycenter/CommunityCenterListModel.kt`, `test/…/checklists/communitycenter/CommunityCenterListModelTest.kt`.

## Out of scope

- Composables. Joja and shopping list display options (ASV-203, 204).

## Acceptance criteria

- [ ] `CommunityCenterListModelTest`: season Spring keeps Parsnip and every no-season row (count from `Bundles.json`); Hide completed with a finished bundle hides all its rows; search "spring crops" keeps the whole Spring Crops Bundle, search "parsnip" keeps only Parsnip rows; empty states and `perform` as iOS `CommunityCenterDisplayOptionsTests` (ported cases named in Close-out); the saved entry is `communityCenter.items` with extra `season` (JSON string asserted).
- [ ] The plank count of a bundle stays `n / needed` with Missing on.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
