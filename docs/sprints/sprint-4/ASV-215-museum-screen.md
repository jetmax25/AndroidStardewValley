# ASV-215: Build the Museum list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-200, ASV-205 |

**Parity row:** `docs/parity/MATRIX.md` → Museum
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumListViewController.swift:1-228` (a progress plank per kind with its icon and stacked count; rows = box, sprite, name, no price; pill rows Missing | All then Kind "All | Minerals | Lost Books | Artifacts"; box donates in place, row opens the museum detail, or the item screen with "Museum details" when the name has an item; a search that leaves nothing shows one no-matches row with no plank; lost books draw `Lost Book`).

## Scope

- `…/ui/checklists/museum/MuseumScreen.kt` (new): bar "Museum" with the farm line; `StardewListScreen` placeholder "Search donations", Sort & filter, pills from ASV-205's menu; per shown category a `StardewPlank` `Progress` (icon, `donated / total`) then rows (checkbox, sprite by item id or name, title); box toggles `museum`; row opens `openItem(itemId)` when the row has an item, else `museum/{rowId}` (Coming soon until ASV-216).
- `…/ui/checklists/museum/MuseumRoutes.kt`: `tab/Checklists/museum` renders it.

Files: `…/ui/checklists/museum/MuseumScreen.kt`, `…/ui/checklists/museum/MuseumStrings.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, `test/…/ui/checklists/museum/MuseumScreenTest.kt`, `test/…/ui/checklists/museum/MuseumScreenshotTest.kt`, goldens `museum_list_*`.

## Out of scope

- The museum detail (ASV-216). Co-op chip (S6). Sound / review prompt (S8).

## Acceptance criteria

- [ ] `MuseumScreenTest`: the hub's "Museum" row opens it; three planks `0 / 53`, `0 / 21`, `0 / 42` on a new farm (from `Museum.json`); donating Amphibian Fossil stores `museum` / `artifact:amphibian-fossil` and its plank reads `1 / 42`; Kind "Lost Books" shows only that section; tapping an artifact with an item opens `item/<id>`; tapping a lost book opens `museum/lostbook:<n>`.
- [ ] Goldens `museum_list_{light,dark}`, `museum_list_lost_books_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
