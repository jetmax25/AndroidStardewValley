# ASV-308: Build the Mastery list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-307 (`SkillsRoutes.kt`; also needs ASV-306) |

**Parity row:** `docs/parity/MATRIX.md` → Skills, professions, mastery
**iOS reference (at `034ccf35`):** `Packages/SkillsFeature/Sources/SkillsFeature/MasteryListView.swift:1-22`, `SkillsViewModels.swift:178-236` (list id, placeholder, plank "Claimed", row subtitle, cave gate); tests `SkillsScreenTests.swift` (the Mastery list is a tracker with its placeholder and plank).

## Scope

- `ui/skills/MasteryListScreen.kt`: `StardewTrackerList` over `MasteryListModel`: bar "Mastery" + farm line, plank "Claimed, N of 5", search "Search mastery perks", rows with effect subtitle; a box only when the cave is open or the perk is ticked; ticking stays on the list (`launchEdit`). Saved options: sort, show-completed, Relevant now.
- `ui/skills/SkillsRoutes.kt`: `skills/mastery` renders it inside the Skills group (shares the group's source with the root, A14).

## Out of scope

- Mastery perks in search (iOS indexes none).

## Acceptance criteria

- [ ] `MasteryListScreenTest` (`RoomTestDb`): on a fresh farm no row has a box and Relevant now (on by default) shows the no-matches state; with every skill at 10 every row has a box; ticking Combat Mastery shows "Claimed, 1 of 5" and the Skills root's Mastery row "1 of 5 claimed" after Back.
- [ ] Goldens `mastery_list_light` (all skills at 10, one claimed), `mastery_list_dark`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/skills/MasteryListScreen.kt` (new), `…/ui/skills/SkillsRoutes.kt`; tests `test/…/ui/skills/MasteryListScreenTest.kt`, goldens. About 300 lines.
