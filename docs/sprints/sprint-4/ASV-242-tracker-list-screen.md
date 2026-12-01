# ASV-242: Add the tracker list screen (progress plank, pinned header, sections, check-off rows)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-241, ASV-210 (shared `ANDROID.md` and catalog files only) |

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

- [x] `StardewTrackerListTest` (Robolectric/Compose): plank reads "Buildings, 3 of 10" (rows 1, 4 and 9 done) for the preview rows; a non-toggleable row has no checkbox and no "Mark done"; tapping a row with `onOpen` calls it, a row with only a linked item calls `onOpenItem`, else toggles; the empty-state button turns Relevant now off when there is no search.
- [x] Goldens `component_tracker_list_{light,dark}` (catalog), `tracker_list_empty_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Signature takes `listId` instead of `rules`; the rules are `TrackerListRules(menu.options)` read inside | Android's `TrackerListRules` holds the options, not the list id (iOS `TrackerListState` holds both). Passing both a menu and rules could disagree after a Sort & filter choice; the id is needed for the row tag `tracker.<listId>.<rowId>` |
| `onToggle` / `onOpen` / `onOpenItem` take the row id or item id as `String`; `progressIcon` is an asset name | As the rest of the design layer (`TrackerRow.id` is a `String`; plank icons are asset names) |
| The empty state is drawn as a list item under the plank and the header, not through `StardewListScreen(emptyState = …)` | iOS `TrackerListContent` puts it under the plank and the header; the list screen's own slot sits above them |
| Section planks are plain items, not sticky headers | iOS `TrackerListContent` is a `VStack` in a scroll view: its planks scroll away |
| No bottom clearance for the ask bubble | Android has no assistant bubble (no `assistantBubbleClearance` token) |
| Out of Files: `StardewRow.kt` gains `actions: List<CustomAccessibilityAction>` (after "Mark done") | `StardewRow` clears and sets its own semantics, so a caller's `customActions` modifier would replace its "Mark done"; a parameter keeps both, as iOS's outer `accessibilityAction` does |
| Out of Files (review note): `TrackerWayOut.apply` renamed `take` in `TrackerList.kt`; callers `quests/QuestsListModel.kt`, `quests/SpecialOrdersListModel.kt`, `secretnotes/SecretNotesListModel.kt`, `extras/FishPondModels.kt`, `extras/BooksModels.kt`, `extras/RaccoonModels.kt` and `TrackerListRulesTest.kt` updated (no test of books or raccoon calls it) | `apply` shadowed Kotlin's scope function (`wayOut.apply { }` compiled and did nothing) |
| Out of Files (review note): the vacuous `assertTrue("never a completion write", done.single().isCompleted)` dropped from `TrackerListRulesTest.kt` | It read an immutable test value, so could never fail; the no-write rule is pinned by `StardewTrackerListTest` (no `onToggle` call from the way out or "Open <title>") |
| Out of Files (review note): `ListDisplayOptions.kt` docs: saved list ids now list `museum`, `cooking`, `crafting`, `communityCenter.items`, `fishing`, `quests`, `quests.townOrders`, `quests.qiOrders`, `secretNotes`, `extras.fishPonds`, `extras.myPonds`, `extras.books`, `extras.raccoon`; the `TrackerListState` doc points at `TrackerList.kt` and `StardewTrackerList` | Stale since ASV-241 and the sprint-4 lists. |
| `launchEdit` stays in `ui/villagers` | The tracker list writes nothing itself (`onToggle` is the feature's); the first feature screen on it can move it to `ui/design` with its write |
| The menu layout (Sort & filter count, pill rows) is worked out on every draw, not remembered on the options (review of PR #125) | Its sections depend on the rows ("Relevant now" only while some row has a relevance) and on feature session state (Books' Kind pill); iOS and `StardewSortAndFilterButton(menu)` do the same. Pinned by `sortAndFilterCount_followsTheRows_notOnlyTheOptions` |
| Out of Files (review): `ANDROID.md` rows `TrackerRow` / `TrackerSection` marked ported by ASV-241, count line updated; the tracker row says screens wire `search` to the model and leave the way out to the component | Stale since ASV-241 |
| Goldens exact (no threshold) | No sprite: the plank, box and arrow art are drawn as in `component_list_screen_*`, which pass exactly on Linux CI |

## Close-out

- `StardewTrackerList` (`ui/design/StardewTrackerList.kt`) on `StardewListScreen` + `StardewFilterSheet`; the row taps live in the pure `TrackerRowTaps`. Catalog section "Tracker list" (iOS preview rows) and the ANDROID.md row and goldens bullet.
- Goldens (named): `component_tracker_list_light.png`, `component_tracker_list_dark.png`, `tracker_list_empty_light.png`, all exact.
- `StardewTrackerListTest`: 10 tests, all pass. Validate command result: see the PR body.

Files: `…/ui/design/StardewTrackerList.kt` (new), `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/catalog/ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens under `app/src/test/screenshots/`; test `app/src/test/…/ui/design/StardewTrackerListTest.kt`. About 450 lines.
