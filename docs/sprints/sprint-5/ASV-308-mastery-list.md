# ASV-308: Build the Mastery list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-307 (`SkillsRoutes.kt`; also needs ASV-306) |

**Parity row:** `docs/parity/MATRIX.md` → Skills, professions, mastery
**iOS reference (at `034ccf35`):** `Packages/SkillsFeature/Sources/SkillsFeature/MasteryListView.swift:1-22`, `SkillsViewModels.swift:178-236` (list id, placeholder, plank "Claimed", row subtitle, cave gate); tests `SkillsScreenTests.swift` (the Mastery list is a tracker with its placeholder and plank).

## Scope

- `ui/skills/MasteryListScreen.kt`: `StardewTrackerList` over `MasteryListModel`: bar "Mastery" + farm line, plank "Claimed, N of 5", search "Search mastery perks", rows with effect subtitle; a box only when the cave is open or the perk is ticked; ticking stays on the list (`launchEdit`). Saved options: sort, show-completed, Relevant now.
- `ui/skills/SkillsRoutes.kt`: `skills/mastery` renders it inside the Skills group (shares the group's source with the root, A14).

## Out of scope

- Mastery perks in search (iOS indexes none).

## Acceptance criteria

- [x] `MasteryListScreenTest` (`RoomTestDb`): on a fresh farm no row has a box and Relevant now (on by default) shows the no-matches state; with every skill at 10 every row has a box; ticking Combat Mastery shows "Claimed, 1 of 5" and the Skills root's Mastery row "1 of 5 claimed" after Back.
- [x] Goldens `mastery_list_light` (all skills at 10, one claimed), `mastery_list_dark`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `MasteryListScreen` is `StardewTrackerList` over `MasteryListModel.state.rows` with no header and no `onOpen` (a row opens nothing); the model is built in the screen's own `rememberCoroutineScope()`, the source is the group's `rememberSkillsSource(deps, Checklists)`; the search text is `rememberSaveable`. | Ticket Scope; iOS `MasteryListView` (no header, no open); A13, A14. |
| Goldens in a new `MasteryListScreenshotTest.kt` (not `SkillsScreenshotTest.kt`), `w410dp-h1000dp-xhdpi`. | Keeps ASV-307's file untouched; the rows draw no sprite and no scaled art, so no threshold is needed. |
| Amendment (a), ASV-307 review: `SkillPageModel.step(up)` reads the level from the fresh snapshot inside `source.write`, under a page-model `Mutex`, and writes ±1 clamped (no write past either end); `SkillPageScreen` calls it. The lock is the model's, not the source's. | Review of #180 (binding). `SkillsSource.write` has no lock and `SkillsSource.kt` is not in this ticket's Files; one page model serves all taps on its stepper, so a model lock serializes them. Test `SkillsScreenTest.twoQuickStepsFrom4_endAt6` fails with the old screen code and fails with the lock removed (3/3 runs). |
| Amendment (b): `SkillsRootModel`'s scope KDoc now says the screen's own scope (A14). The same wrong sentence in `MasteryListModel.kt:70` is fixed the same way. | Review of #180 (binding). Out-of-Files edit: `skills/MasteryListModel.kt`, one KDoc line, because this ticket's screen passes it the screen's own scope. |
| Amendment (c): `SkillsScreenTest.anUnknownSkillId_showsTheBarAlone` waits for the page's own holder to have loaded the source, then asserts no level card, no page column and no locked card. | Review of #180 (binding). It now fails when an unknown id falls back to a page (checked by making `SkillPageModel.of` fall back to `farming`). |

## Close-out

Built `MasteryListScreen` (bar "Mastery" + farm line, plank "Claimed, N of 5", search "Search mastery perks", effect subtitles, a box only with the cave open or the perk claimed, ticks through `launchEdit` staying on the list) and put it on `skills/mastery` inside the `skillsGroup` graph, sharing the root's source. `MasteryListScreenTest` (4 tests, `RoomTestDb`): fresh farm shows "Nothing matches" and, after "Show all", five rows with no box and nothing written; every skill at 10 gives every row a "Not done" box; ticking Combat Mastery shows "Claimed, 1 of 5", stays on `tab/Checklists/skills/mastery`, and after Back the root reads "Mastery, 1 of 5 claimed"; bar and placeholder. Goldens `mastery_list_light`, `mastery_list_dark` (`MasteryListScreenshotTest`). ASV-307 review amendments (a)-(c) applied (see Decisions); `SkillsScreenTest` now has 8 tests. `SprintFiveRoutesTest` still passes.

Planned files: `…/ui/skills/MasteryListScreen.kt` (new), `…/ui/skills/SkillsRoutes.kt`; tests `test/…/ui/skills/MasteryListScreenTest.kt`, goldens. About 300 lines.
