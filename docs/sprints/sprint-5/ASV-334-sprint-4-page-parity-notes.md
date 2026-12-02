# ASV-334: Fix the sprint-4 page parity notes: fish bar, duplicate location key, remixed slots, note sprite, Joja kinds, caught set

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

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

- [x] Tests, each failing on the old code: `FishDetailScreenTest` (bar has no farm line; a fish with a repeated location renders), `CommunityCenterScreenTest` (remixed farm + empty slot table → standard bundles, no picker), `SecretNoteDetailScreenTest` (a reward whose id has no sprite draws the placeholder even when its name matches an asset), `CommunityCenterJojaTest` (unknown kind dropped).
- [x] `fish_detail_*` goldens re-recorded for the bar (named in the PR); no other golden changes.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Remixed is decided on the screen from `guideData.bundleSlots().rows.isNotEmpty()` beside the setting, the same test `CommunityCenterRooms.build` already uses for the rooms. | One rule for the rooms and the Remixed line; iOS `CommunityCenterFeature.swift:22-23` ("no slots is the Standard set"). |
| Joja kinds are filtered in `GuideData.jojaProjects()` against `KNOWN_KINDS = {membership, project}`. | iOS `GDJojaProject.Kind` decodes only those two; every reader of the table (snapshot, gold, list) then drops the row. |
| The secret note sprite rule moved into `SecretNoteDetailMetric.sprite(row, items)`. | Lets `SecretNoteDetailScreenTest` pin the by-id rule (and the in-graph no-spriteKey case) without driving the whole page. |
| Location keys are `location.<index>.<place>`. | Unique even when a place repeats; order is fixed per fish, so keys stay stable. |
| `SecretNoteDetailScreenTest` is a new file. | The ticket names it; no such test class existed. |

## Close-out

- Fish detail bar: fish name only (no farm line); locations keyed by index + place; `FishingModel.detail(fishId, caught)` has no default and every caller (the screen, `FishingModelTest`) passes the caught set.
- Community Center: `Loaded.isRemixed` = Remixed setting **and** a non-empty `BundleSlots.json`.
- Secret note rewards: sprite by item id only (no `?: row.name`).
- Joja: a `JojaProjects.json` row of an unknown `kind` is dropped.
- Tests: all six new tests failed with the old main code restored and pass with the fix (`FishDetailScreenTest` x2, `CommunityCenterScreenTest` x1, `SecretNoteDetailScreenTest` x2 of 3, `CommunityCenterJojaTest` x1).
- Goldens re-recorded: `fish_detail_light.png`, `fish_detail_dark.png`, `fish_detail_legendary_light.png` (bar only). No other golden changed.
- Validate: `assembleDebug testDebugUnitTest verifyRoborazziDebug` green; `performanceTest` hit the known `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen` timing flake (PROCESS "Known CI flakes", 9.2.8) and passed on its one re-run; `lintDebug` green; the four Python checks ok.

Files: `…/ui/checklists/fishing/FishDetailScreen.kt`, `…/checklists/fishing/FishingModel.kt` (+ callers), `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`, `…/ui/secretnotes/SecretNoteDetailScreen.kt`, `…/checklists/communitycenter/CommunityCenterJoja.kt`; tests, goldens. About 200 lines.
