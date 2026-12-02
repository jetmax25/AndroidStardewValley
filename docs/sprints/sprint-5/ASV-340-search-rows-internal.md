# ASV-340: Make the search row classes internal and fold `SearchText`'s second distance loop

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 8.4.5, 8.4.8 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Global search (ticked; tidy)
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchText.swift` (one edit-distance routine; the fold rules).

## Scope

- 8.4.5: the public `…SearchRow` classes under `search/providers/` (`ProgressSearchRows.kt`, `WorldSearchRows.kt` and any other) become `internal`; nothing outside `search/` uses them (S5's feature rows live in their own packages: README decisions).
- 8.4.8: `search/SearchText.kt`: the offset-distance helper calls the main edit-distance loop instead of copying it; record the fold edge cases (ẞ, dotless ı, iota subscript) in KDoc and pin each with a test.

## Out of scope

- New providers (S5 adds none). Search subtitles into resources (S9).

## Acceptance criteria

- [ ] `SearchTextTest`: new cases for ẞ, dotless ı and iota subscript; every existing case unchanged.
- [ ] Every row class in `search/providers/ProgressSearchRows.kt` and `search/providers/WorldSearchRows.kt` (the `…SearchRow`s and `MonsterRow`, `MachineRow`, `AnimalRow` … at `WorldSearchRows.kt:22-108`) is `internal`: `grep -nE "^(data )?class " app/src/main/java/com/pickledgames/stardewvalleyguide/search/providers/*Rows.kt` shows none without `internal`.
- [ ] Validate command green (search order and timing tests untouched).

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/search/providers/*SearchRows.kt`, `…/search/SearchText.kt`; `test/…/search/SearchTextTest.kt`. About 150 lines.
