# ASV-319: Port the Stardrops and Shipping Collection list models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-309, ASV-317 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionLists.swift:12-33` (list ids `perfection.stardrops` "Search stardrops", `perfection.shipping` "Search shipped items"; titles "Stardrops", "Shipping Collection"; planks "Stardrops, n of 7", "Shipped"; words "Computed", "Done"), 86-100 (a computed stardrop: badge "Computed", trailing "Done", no box; a box only when doable today or hand-ticked), 111-125 (shipping: subtitle seasons ", " then "Ginger Island" then "Any flavour", joined " · "; island-only row has no box without the island unless shipped; out-of-season keeps its box, only Relevant now hides it; a row links its item only when the item graph holds it), 133-246 (models; saved: sort, show-completed, Relevant now; refresh on farm change); tests `PerfectionScreenTests.swift` (stardrop box rules, shipping rules, list ids and placeholders, links only held items).

## Scope

Under `…/perfection/`:

- `PerfectionListModels.kt`: `StardropsListModel` and `ShippingListModel` over ASV-241's tracker-list rules (`ui/design/TrackerList.kt`), each with its list id, placeholder, plank, rows, Relevant now (= doable now), toggleable rules and item links; toggles (check-offs) through a trackers parameter of ASV-317's type, never a source of their own: ASV-321 passes the group's `PerfectionSource` (ASV-318), so the lists and the Perfection screen share one source (A14); computed stardrops from ASV-309's counts.

## Out of scope

- Screens (ASV-321).

## Acceptance criteria

- [ ] `PerfectionListModelsTest` (`RoomTestDb`): ports the `PerfectionScreenTests` model cases by name: stardrop box rules (Fair, spouse, Krobus, Angler, ticked-not-doable, computed), shipping island and seasonal rules, list ids and placeholders, shipping links only held items; "Stardrops, 0 of 7" on a fresh farm.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/perfection/PerfectionListModels.kt` (new); `test/…/perfection/PerfectionListModelsTest.kt`. About 350 lines.
