# ASV-142: Build the search results screen

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-127, ASV-139 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchResultsViewController.swift:5-216` (prompt "Search the guide" / "Find items, villagers, bundles, recipes and museum entries."; no match "No results for “<query>”" / "Check the spelling, or try fewer letters."; a plank per kind with the plural title; rows with sprite (item id) or the asset named after the title, blank frame otherwise, subtitle, arrow; TalkBack label "title, subtitle, singular kind"; the field's "Clear" button (label "Clear search") shown once there is text; list back to top on new results); `SearchFeature.swift:40-88` (placeholder "Search items, villagers, bundles"; no autocorrect or capitalisation).

## Scope

- `ui/search/SearchResults.kt`: the results list and messages for a `SearchState`, with sticky planks.
- `ui/search/GlobalSearchField.kt`: ASV-009 `StardewSearchField` with the placeholder, the "Clear" text button, keyboard options (no autocorrect, no capitalisation), `onFocusChanged` → `prepare()`.
- `search/SearchStrings.kt`: kind titles and singulars (17 each) and the messages.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/search/{SearchResults,GlobalSearchField}.kt`, `search/SearchStrings.kt`, tests and goldens `search_*` in `app/src/test/.../ui/search/`.

## Out of scope

- Placing it on the hubs and opening results (ASV-143).

## Acceptance criteria

- [x] Goldens: `search_prompt_{light,dark}`, `search_results_puffer_light`, `search_no_match_light`.
- [x] Tests: a Pufferfish row reads "Pufferfish, Fish, Item" to TalkBack; "Clear" appears only with text and empties it; the 17 kind titles equal the iOS list (`SearchResultsViewController.swift:152-194`).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Extra scope (PR #67 review) 1:** in `search/SearchViewModel.kt` the engine, its version and the build count are stored first, then `logFailures` runs inside `runCatching`. Nothing else in that file changed. New test `SearchViewModelTest.aThrowingLoggerKeepsTheBuild` (a logger throwing "not mocked" keeps the results and one build). | The default logger (`android.util.Log.w`) throws in plain JVM tests and used to run before the engine was stored, so it failed the search and lost the build. |
| **Extra scope (PR #67 review) 2:** iOS `testKeystrokeToRowsOnScreen` is ported as `ui/search/SearchKeystrokePerformanceTest`, so it runs alone in the `performanceTest` task (ASV-109, merged before review round 1), held to iOS's **100 ms**. | Review round 1. Worst of the 27 timed keystrokes, run alone: local 36 ms; CI 63 ms ("a", pass 0; run 46373044421, `performanceTest` report), a 1.6x margin. (Round 0, as a normal test in parallel with the other unit tests: local 65-170 ms, CI 157 ms, so it had a 500 ms limit then.) |
| The keystroke test runs the view model on `Dispatchers.Main.immediate` with the tables read up front, so a keystroke searches inline and the timed span is text change -> search -> laid-out frame, like iOS's synchronous `updateSearchResults` + `layoutIfNeeded`. Each keystroke's state is checked against the engine's own answer. **Deviation:** on iOS the first timed keystroke also builds the index (the untimed empty-text update returns the prompt before `prepare()`); here the index is built before the clock and one untimed JIT warm-up pass runs first. | With the default dispatcher the search lands after the frame and the clock would stop early. On Android the host builds the index on focus (`onFocused` -> `prepare()`), so no keystroke pays for it; `SearchPerformanceTest.coldBuild` measures the build. Review round 1 note 2. |
| `StardewSearchField` (ASV-009, `ui/design/StardewList.kt`) gains an optional `trailing` slot inside the field, after the text; with no slot the old layout path runs unchanged (every existing golden still passes). `GlobalSearchField` always passes the slot, which draws Clear only while there is text, so the text field keeps one place in the layout (no node recreated on the first key or on Clear). | The ticket asks for the "Clear" button in the field (iOS `rightView`). A button drawn over the field let long text run under it; a row behind the field doubled the translucent `fillButton` fill (seen in a first golden). One call site: review round 1 note 4. |
| The "Clear" word is in the `tint` role, the body style, at least 44 x 44 dp, TalkBack "Clear search", shown only while the field has text, and its tap draws no ripple (`indication = null`, D3). `NoRippleSourceTest` checks that every `clickable` / `selectable` / `toggleable` / `combinedClickable` in `src/main/java` passes `indication = null` and nothing calls `ripple(`. | iOS: a plain button in the search bar's tint (`searchBar.tintColor = navigationBarTint`, `StardewColorRoles.tint`), `max(height, 44)`, label "Clear search", hidden while empty. Review round 1 blocking 1 and note 3. |
| A result row is `StardewRow` (subtitled, sprite frame always shown, `Opens` arrow) inside a wrapper that is the one TalkBack stop, a button, reading "title, subtitle, singular kind". | `StardewRow` reads only title and subtitle; iOS sets the cell's label to add the kind. Wrapping kept the shared component unchanged. |
| `SearchResults` takes `sprite: (itemId, title) -> String?` (default: no art, a blank frame), as iOS's `sprite` dependency; the host (ASV-143) passes the item's `spriteKey` by id, else the row's title as the asset name. The tests and goldens pass exactly that lookup. | iOS `SearchFeatureDependencies.sprite`; AppShell owns the art lookup. |
| Planks are sticky headers (`stickyHeader`, `StardewPlank` plain form, the kind's plural); new results scroll the list back to the top (`LaunchedEffect(state)`); a user drag hides the keyboard. | iOS: plain table section headers, `render()` resets the offset on new results, `keyboardDismissMode = .onDrag`. |
| The prompt and no-match messages are `StardewMessage` centred in the list's place. | iOS `contentUnavailableConfiguration` (`stardewMessage`). |
| Goldens show the field over its results on the backdrop at 411 x 891 dp, xhdpi, with the hub search slot's padding; `search_results_puffer_light` is the query "puffer" on the shipped tables (one row, Pufferfish / Fish, sprite `Pufferfish`); no-match uses "zzqqx". Compared with a 0.05 % threshold, as the item screen's goldens. | Closest to how ASV-143 places it; the threshold covers Linux/macOS nearest-neighbour sprite sampling only. |
| Strings are English constants in `search/SearchStrings.kt` (the placeholder repeats `StardewComponentStrings.HUB_SEARCH_PLACEHOLDER` rather than importing UI code into `search/`). | D9: the languages ticket moves them to resources. |

## Close-out

- `ui/search/SearchResults.kt`: prompt / no-match messages (`StardewMessage`, centred), or a sticky plural plank per kind over glass rows (sprite frame always, subtitle, arrow); row TalkBack "title, subtitle, singular kind", one button; back to top on new results; drag hides the keyboard.
- `ui/search/GlobalSearchField.kt`: `StardewSearchField` with "Search items, villagers, bundles", the "Clear" word inside the field only while it has text (TalkBack "Clear search"), focus -> `onFocused` (host calls `prepare()`), Clear in `tint` with no ripple; autocorrect off and no capitalisation come from `StardewSearchField`.
- `search/SearchStrings.kt`: 17 titles, 17 singulars, the prompt, no-match and Clear words.
- `ui/design/StardewList.kt`: optional `trailing` slot on `StardewSearchField` (unchanged without it).
- `search/SearchViewModel.kt`: engine stored before the logger; logger in `runCatching` (PR #67 review).
- Tests: `SearchResultsTest` 10 (titles and singulars equal iOS, Pufferfish row reads "Pufferfish, Fish, Item", row is a button that opens `item:(O)128`, planks, messages, Clear only with text and empties it, focus calls `onFocused`, view model drives the screen), `SearchResultsScreenshotTest` 4 goldens, `SearchKeystrokePerformanceTest` 1 (in `performanceTest`; worst 36 ms locally, CI 63 ms ("a", pass 0; run 46373044421, `performanceTest` report), a 1.6x margin, against 100 ms), `NoRippleSourceTest` 1, `SearchViewModelTest.aThrowingLoggerKeepsTheBuild`.
- Validate command green locally: `BUILD SUCCESSFUL`, 656 tests, 0 failures; `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- Follow-ups: none.
