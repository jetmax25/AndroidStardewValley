# ASV-216: Build the museum detail and open it from item detail and search

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-215 (shared `MuseumRoutes.kt`; also needs ASV-205) |

**Parity row:** `docs/parity/MATRIX.md` → Museum
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumDetailViewController.swift:1-168` (framed header with sprite, name and "Mineral · 200g"; a Locations plank over a centred row per place, "—" with none; a Description plank; "Mark Donated" / "Mark Not Donated" at the foot, state read afresh); `MuseumFeature.swift:45-58` (`makeDetail`); `AppShellCoordinator.swift:2246-2254` (search: a museum result with no item is a lost book, opens this), `:2396-2398` (item detail "Museum details").

## Scope

- `…/ui/checklists/museum/MuseumDetailScreen.kt` (new): `StardewDetailHeader` (sprite, name, line from ASV-205 `detail`); `Plain` plank "Locations" over `StardewCenteredRow`s; plank "Description" over the text on glass (none when empty); `StardewButton` "Mark Donated" / "Mark Not Donated" toggling `museum`, state from the store's Flow.
- `MuseumRoutes.kt`: `tab/<key>/museum/{id}` renders it on every tab (row id or item id, ASV-200's contract; unknown → the Museum list).

Files: `…/ui/checklists/museum/MuseumDetailScreen.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, `…/ui/checklists/museum/MuseumStrings.kt`, `test/…/ui/checklists/museum/MuseumDetailScreenTest.kt`, `test/…/ui/checklists/museum/MuseumScreenshotTest.kt`, goldens `museum_detail_*`.

## Out of scope

- Anything on the item screen itself (its button and route are ASV-200's).

## Acceptance criteria

- [ ] `MuseumDetailScreenTest`: `museum/lostbook:1` shows the book with no price and its locations from `Museum.json`; "Mark Donated" stores `museum` / `lostbook:1` and the button reads "Mark Not Donated"; from item detail of an artifact's item, "Museum details" opens this screen for that row; a `museum:lostbook:1` search result on the Farm tab opens it on Farm.
- [ ] Goldens `museum_detail_{light,dark}`, `museum_detail_lost_book_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
