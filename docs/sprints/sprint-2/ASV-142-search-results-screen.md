# ASV-142: Build the search results screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-127, ASV-139 |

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

- [ ] Goldens: `search_prompt_{light,dark}`, `search_results_puffer_light`, `search_no_match_light`.
- [ ] Tests: a Pufferfish row reads "Pufferfish, Fish, Item" to TalkBack; "Clear" appears only with text and empties it; the 17 kind titles equal the iOS list (`SearchResultsViewController.swift:152-194`).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
