# ASV-334: Fix the sprint-4 page parity notes: fish bar, duplicate location key, remixed slots, note sprite, Joja kinds, caught set

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.3, 9.1.4, 9.1.10, 9.1.11, 9.1.12, 9.3.2 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Fishing, Community Center, Secret notes (ticked; parity fixes)
**iOS reference (at `034ccf35`):** fish detail bar (title only): `Packages/FishingFeature/Sources/FishingFeature/` detail view controller (grep `navigationItem.title`); Joja kinds: `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterJoja.swift:10-21` (unknown kind dropped); remixed: `CommunityCenterRemix.swift:10-30` (remixed needs a non-empty slot table); secret note sprite by id only (`Packages/SecretNotesFeature/Sources/SecretNotesFeature/`, grep `sprite`).

## Scope

- 9.1.3: `ui/checklists/fishing/FishDetailScreen.kt:126`: the bar shows the title only (no farm line), as iOS.
- 9.1.10: `FishDetailScreen.kt:178`: key the locations by index + value (no crash on a duplicate place).
- 9.3.2: `checklists/fishing/FishingModel.kt:273`: `detail(fishId, caught)` loses its `= emptySet()` default; every caller passes the caught set.
- 9.1.11: `ui/checklists/communitycenter/CommunityCenterScreen.kt` `Loaded.isRemixed` = remixed setting **and** a non-empty slot table.
- 9.1.12: `ui/secretnotes/SecretNoteDetailScreen.kt:92`: sprite by id only (drop `?: row.name`).
- 9.1.4: `checklists/communitycenter/CommunityCenterJoja.kt:30-39`: a `JojaProjects.json` row of an unknown `kind` is dropped.

## Out of scope

- Other S4 notes (ASV-337–339).

## Acceptance criteria

- [ ] Tests, each failing on the old code: `FishDetailScreenTest` (bar has no farm line; a fish with a repeated location renders), `CommunityCenterScreenTest` (remixed farm + empty slot table → standard bundles, no picker), `SecretNoteDetailScreenTest` (a reward whose id has no sprite draws the placeholder even when its name matches an asset), `CommunityCenterJojaTest` (unknown kind dropped).
- [ ] `fish_detail_*` goldens re-recorded for the bar (named in the PR); no other golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/checklists/fishing/FishDetailScreen.kt`, `…/checklists/fishing/FishingModel.kt` (+ callers), `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`, `…/ui/secretnotes/SecretNoteDetailScreen.kt`, `…/checklists/communitycenter/CommunityCenterJoja.kt`; tests, goldens. About 200 lines.
