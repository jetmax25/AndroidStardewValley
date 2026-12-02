# ASV-321: Build the Stardrops and Shipping Collection lists

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-319, ASV-320 (`PerfectionRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionListViews.swift:1-105` (both lists on the tracker list), `PerfectionLists.swift:86-125`; tests `PerfectionScreenTests.swift` (rendered lists toggle and open items; titles).

## Scope

- `ui/perfection/StardropsListScreen.kt` and `ui/perfection/ShippingListScreen.kt`: `StardewTrackerList` with bar title + farm line, plank, search, Relevant now; a computed stardrop shows "Computed" and trailing "Done" with no box; a box → `launchEdit { toggle }` (stays); a shipping row with a held item opens it (`deps.openItem`), else no action.
- `ui/perfection/PerfectionRoutes.kt`: `perfection/stardrops` and `perfection/shipping` render these inside ASV-320's Perfection group, handing ASV-319's models the trackers of the group's one `PerfectionSource` (A14), so a tick writes through the same source and Back to the Perfection screen shows the new counts.

## Out of scope

- Shipped status on the item page (iOS also says "Not tracked yet").

## Acceptance criteria

- [ ] `PerfectionListsScreenTest` (`RoomTestDb`): tick Old Master Cannoli → "Stardrops, 1 of 7" → Back → the Stardrops row reads "1 / 7"; with Relevant now off, Krobus has no box below 60 donations; shipping: Parsnip's row opens `item/<id>`, an island-only row has no box on a farm without the island; search text survives Back from an item page.
- [ ] Goldens `stardrops_list_{light,dark}`, `shipping_list_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/perfection/{StardropsListScreen,ShippingListScreen}.kt` (new), `…/ui/perfection/PerfectionRoutes.kt`; tests `test/…/ui/perfection/{PerfectionListsScreenTest,PerfectionListsScreenshotTest}.kt`, goldens. About 400 lines.
