# ASV-215: Build the Museum list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-200, ASV-205 |

**Parity row:** `docs/parity/MATRIX.md` → Museum
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumListViewController.swift:1-228` (a progress plank per kind with its icon and stacked count; rows = box, sprite, name, no price; pill rows Missing | All then Kind "All | Minerals | Lost Books | Artifacts"; box donates in place, row opens the museum detail, or the item screen with "Museum details" when the name has an item; a search that leaves nothing shows one no-matches row with no plank; lost books draw `Lost Book`).

## Scope

- `…/ui/checklists/museum/MuseumScreen.kt` (new): bar "Museum" with the farm line; `StardewListScreen` placeholder "Search donations", Sort & filter, pills from ASV-205's menu; per shown category a `StardewPlank` `Progress` (icon, `donated / total`) then rows (checkbox, sprite by item id or name, title); box toggles `museum`; row opens `openItem(itemId)` when the row has an item, else `museum/{rowId}` (Coming soon until ASV-216).
- `…/ui/checklists/museum/MuseumRoutes.kt`: `tab/Checklists/museum` renders it.

Files: `…/ui/checklists/museum/MuseumScreen.kt`, `…/ui/checklists/museum/MuseumStrings.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, `test/…/ui/checklists/museum/MuseumScreenTest.kt`, `test/…/ui/checklists/museum/MuseumScreenshotTest.kt`, goldens `museum_list_*`.

## Out of scope

- The museum detail (ASV-216). Co-op chip (S6). Sound / review prompt (S8).

## Acceptance criteria

- [x] `MuseumScreenTest`: the hub's "Museum" row opens it; three planks `0 / 53`, `0 / 21`, `0 / 42` on a new farm (from `Museum.json`); donating Amphibian Fossil stores `museum` / `artifact:amphibian-fossil` and its plank reads `1 / 42`; Kind "Lost Books" shows only that section; tapping an artifact with an item opens `item/<id>`; tapping a lost book opens `museum/lostbook:<n>`.
- [x] Goldens `museum_list_{light,dark}`, `museum_list_lost_books_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `MuseumStrings` moves out of `MuseumRoutes.kt` into its own `MuseumStrings.kt` (both on the Files line); the search placeholder reuses `MuseumModel.SEARCH_PLACEHOLDER`. | The ticket lists `MuseumStrings.kt`; one source for the placeholder words. |
| A row's sprite: a lost book draws `Lost Book`; any other row its item's `spriteKey` through the item graph, else its name (`MuseumListMetric.sprite`). Rows and the graph load together, so a row never redraws its art. | iOS `sprite(for:)` through the host's `deps.sprite(id, name)`; goldens stay deterministic. |
| Planks are sticky headers (`stickyHeader`), as the hubs' and search's planks. | iOS table section headers pin; `StardewPlank` is drawn to be sticky. |
| With no farm yet the list draws its header and no rows. | There is nowhere to store a donation; the shell always has a farm after the legacy farm setup. |
| The screen collects the menu's options and the screen-held Kind `StateFlow`, and recomputes the pill layout on either. | Kind is never saved (iOS SVG-175), so options alone would not redraw the Kind pills or sections. |
| Kind's raw value lives in the screen's `rememberSaveable` state (review of PR #113): it lasts through Back from a detail, a tab switch and recreation, never reaches `ListDisplayOptionsStore`, and a list opened fresh from the hub starts at All. | iOS's view model holds Kind for as long as the Museum screen stays open. |
| Box writes use `launchEdit`; the rows reload only when the farm's id changes; a row with an item but no `spriteKey` draws the blank frame (review of PR #113). | A write survives leaving the page; a day change does not blank the list; iOS draws no stand-in by name. |
| The two iOS cases ASV-205 left (`testTheControlIsLabelledAndAChoicePersists`, `testTheMessageRowShowsCompletedAndOpensNothing`) are ported in `MuseumScreenTest` over the real table (53 minerals) instead of iOS's 6-row stub. | Tests must not read the iOS repo; the real table makes the same assertions. |

## Close-out

- `MuseumScreenTest` (11 tests, all pass; the review added Kind surviving Back and a fresh list starting at All): hub row opens `tab/Checklists/museum` with bar "Museum, Test Farm" and planks `Minerals, 0 of 53` / `Lost Books, 0 of 21` / `Artifacts, 0 of 42` and 116 rows; tapping Amphibian Fossil's box stores domain `museum`, entity `artifact:amphibian-fossil`, and the Artifacts plank reads `1 of 42` with the list still up; Kind "Lost Books" leaves only that plank and its 21 rows and saves nothing; tapping Amphibian Fossil's row opens `tab/Checklists/item/<its id>`; tapping a lost book opens `tab/Checklists/museum/lostbook:<n>`; plus the two iOS ports, the search's single no-matches row (no plank, tap clears), and the sprite rule.
- Goldens `museum_list_light`, `museum_list_dark`, `museum_list_lost_books_light` recorded (Ruby donated, so a checked box and `1 / 53` show).
- Validate command: `BUILD SUCCESSFUL in 2m 36s` (1073 unit tests, 0 failures); reference data ok; image names ok (missing 0); `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`.
- The museum detail route `museum/{id}` still shows Coming soon until ASV-216.
