# ASV-205: Port the Museum list model over the farm's donations

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Museum
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumItem.swift:7-99` (categories in order mineral, lostBook, artifact; `sectionTitle`; `plankIconName` `Diamond`/`Artifact`/`Lost Book`); `MuseumViewModel.swift:6-95` (kind filter not stored, `items(in:)`, `summary`, `plank`, `emptyState`, `current`, `toggle`); `MuseumListViewController.swift:20-48` (`listID = "museum"`, `kindSectionTitle = "Kind"`, pill rows Completed then Kind), `:97-110` (Kind choices "All" first); tests `MuseumFeatureTests.swift`, `MuseumDisplayOptionsTests.swift`.

## Scope

- `…/checklists/museum/MuseumModel.kt` (new):
  - Rows from `Museum.json` (`GuideData.museum()`), donated from `museum` (entity = `Museum.json` row id, ASV-008; shared domain).
  - `MuseumCategory` MINERAL, LOST_BOOK, ARTIFACT (table `kind` `mineral`/`lostBook`/`artifact`; a row of another kind is dropped, as `CoreSearchEntities` does), section titles "Minerals"/"Lost Books"/"Artifacts", plank icons as iOS.
  - `sections(farm, options, kind, search)`: shown categories (all, or the Kind choice: session-only, "All" default, never saved); rows by in-game order (item id through the graph by name; lost books, which have none, after, A–Z) or A–Z; Hide completed; search by name; a category with no match left out while a search is up.
  - `summary(category)` / `plank(category)`: `Progress(sectionTitle, icon, donated, total)` over the whole category, whatever is hidden.
  - `emptyState`, `current(rowId)`, `toggle(farm, rowId)` via `FarmStore.toggleCompleted(TrackerDomains.MUSEUM, id)`.
  - `detail(rowId or itemId)`: the row for a `Museum.json` id, else the first row whose name maps to that item id through the graph (ASV-200's route contract); its header line "Mineral · 200g" (no price when 0 or absent), locations ("—" when none), description.
  - Menu: `ListDisplayOptionsMenu.saved("museum", …)`, pill rows `[Completed, Kind]`; placeholder "Search donations".

Files: `…/checklists/museum/MuseumModel.kt`, `test/…/checklists/museum/MuseumModelTest.kt`.

## Out of scope

- Screens (ASV-215, 216). Co-op player chip (S6).

## Acceptance criteria

- [ ] `MuseumModelTest` (Robolectric, in-memory Room, real tables): 53 minerals, 21 lost books, 42 artifacts (counted from `Museum.json` in the test and asserted equal); donating `artifact:amphibian-fossil` writes `museum` / `artifact:amphibian-fossil` with `playerId = ""` and the Artifacts plank reads `1 / 42`; Hide completed does not change the plank; Kind "Lost Books" shows one section; `detail("(O)…")` for an artifact's item id resolves its row; a lost book's line has no price.
- [ ] Ports `MuseumFeatureTests` / `MuseumDisplayOptionsTests` model cases (named in Close-out).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Keys are `Museum.json` row ids, not iOS's names. | ASV-008 fixed the `museum` domain this way (a recorded deviation: iOS keeps a museum service matched by name); every migrated donation uses it. |

## Close-out

(Implementer fills.)
