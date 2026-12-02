# ASV-340: Make the search row classes internal and fold `SearchText`'s second distance loop

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 8.4.5, 8.4.8 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Global search (ticked; tidy)
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchText.swift` (one edit-distance routine; the fold rules).

## Scope

- 8.4.5: the public `…SearchRow` classes under `search/providers/` (`ProgressSearchRows.kt`, `WorldSearchRows.kt` and any other) become `internal`; nothing outside `search/` uses them (S5's feature rows live in their own packages: README decisions).
- 8.4.8: `search/SearchText.kt`: the offset-distance helper calls the main edit-distance loop instead of copying it; record the fold edge cases (ẞ, dotless ı, iota subscript) in KDoc and pin each with a test.

## Out of scope

- New providers (S5 adds none). Search subtitles into resources (S9).

## Acceptance criteria

- [x] `SearchTextTest`: new cases for ẞ, dotless ı and iota subscript; every existing case unchanged.
- [x] Every row class in `search/providers/ProgressSearchRows.kt` and `search/providers/WorldSearchRows.kt` (the `…SearchRow`s and `MonsterRow`, `MachineRow`, `AnimalRow` … at `WorldSearchRows.kt:22-108`) is `internal`: `grep -nE "^(data )?class " app/src/main/java/com/pickledgames/stardewvalleyguide/search/providers/*Rows.kt` shows none without `internal`.
- [x] Validate command green (search order and timing tests untouched).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The three edge cases now fold as Foundation does (`ẞ` → `ss`, `ı` stays `ı`, the iota subscript drops after a base, a lone `U+0345` → `ι`) rather than pinning the old upper-then-lower result. | Parity: the expected values were measured with Swift's `folding(...)` on macOS (PR #58 review listed the same outputs). A few lines in `fold`; no guidedata string contains these scalars, so no search result changes. |
| The whole-array `FuzzyTerm.distance(word)` calls the offset `distance(words, offset, length)`, which keeps the one loop. | The ticket's aim is one loop; the slice form is the general one, so the whole-array form delegates to it with the full range. |
| The companion `entities` / `areas` functions of the providers that take the rows, and the `GuideData.…SearchRows()` loaders in `ProgressSearchRows.kt`, became `internal` too. | Kotlin forbids a public function exposing an internal type; all live under `search/providers/` (the ticket's Scope). |
| Added `aSliceScoresAsTheWholeWord` to `SearchTextTest`. | Pins that the folded loop gives the same distance on a slice as on the whole word. |

## Close-out

Files: `search/SearchText.kt`; `search/providers/ProgressSearchRows.kt`, `WorldSearchRows.kt`, and the nine providers whose companion functions take those rows (`Achievements`, `Animal`, `Buildings`, `Machine`, `Monster`, `Quests`, `SecretNotes`, `Shops`, `Skills`: one `internal` each); `test/…/search/SearchTextTest.kt`.

- 8.4.5: all 14 row classes are `internal`; `grep -nE "^(data )?class " …/search/providers/*Rows.kt` prints nothing.
- 8.4.8: one Myers loop (`FuzzyTerm.distance(words, offset, length)`); KDoc on `SearchText.fold` lists the three edge cases; `SearchTextTest` 23 tests, 0 failures (19 existing unchanged, 3 edge-case tests, 1 slice test).
- Validate command green (see PR).
