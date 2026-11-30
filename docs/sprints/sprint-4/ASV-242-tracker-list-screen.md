# ASV-242: Add the tracker list screen (progress plank, pinned header, sections, check-off rows)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-241, ASV-210 (shared `ANDROID.md` and catalog files only) |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders; Secret notes + lost books; Raccoon requests, books, fish ponds (shared list pattern)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/TrackerListView.swift:26-234` (`TrackerListContent` 123-165, `TrackerRowView` 168-221, "Open <title>" action 197-198, 223-234); tests `Packages/CoreUI/Tests/CoreUITests/TrackerListViewTests.swift`.

**Shared files:** `docs/design-system/ANDROID.md`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt` (after part A's ASV-208 → 209 → 210; claim at dispatch).

## Scope

- New `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/StardewTrackerList.kt`: `StardewTrackerList(rows, rules, menu, placeholder, search, onSearchChange, progressTitle, progressIcon, pills, onToggle, onOpen, onOpenItem, header)` on the existing `StardewListScreen` + `StardewSortAndFilterButton`/`StardewFilterSheet` (with ASV-208's menu changes; no custom sort is needed by part B): the progress plank (`progressTitle` null draws none), the pinned `header` slot, each section's `StardewPlank(Plain)` and its `StardewRow`s, or `StardewListEmptyState` resolving through `trackerResolve`.
- Row taps as iOS: box → `onToggle(id)` only when `isToggleable` and `onToggle` set; row → `onOpen(id)`, else `onOpenItem(linkedItemId)`, else toggle; accessory `Opens` / `InPlace` / none; subtitle then badge joined " · "; `trailingText` as `detail`; a TalkBack custom action "Open <title>" for a linked item. Test tag `tracker.<listId>.<rowId>`.
- Catalog entry (sample rows of iOS `#Preview`, `TrackerListView.swift:238-271`) and an ANDROID.md row.

## Out of scope

- Two-column regular width (S9). Any feature screen.

## Acceptance criteria

- [ ] `StardewTrackerListTest` (Robolectric/Compose): plank reads "Buildings, 3 of 10" (rows 1, 4 and 9 done) for the preview rows; a non-toggleable row has no checkbox and no "Mark done"; tapping a row with `onOpen` calls it, a row with only a linked item calls `onOpenItem`, else toggles; the empty-state button turns Relevant now off when there is no search.
- [ ] Goldens `component_tracker_list_{light,dark}` (catalog), `tracker_list_empty_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/design/StardewTrackerList.kt` (new), `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/catalog/ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens under `app/src/test/screenshots/`; test `app/src/test/…/ui/design/StardewTrackerListTest.kt`. About 450 lines.
