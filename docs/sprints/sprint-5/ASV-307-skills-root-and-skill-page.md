# ASV-307: Build the Skills root and the skill page with its profession cards

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-300, ASV-306 |

**Parity row:** `docs/parity/MATRIX.md` → Skills, professions, mastery
**iOS reference (at `034ccf35`):** `Packages/SkillsFeature/Sources/SkillsFeature/SkillsFeature.swift:61-68` (root "Skills"; rows push), `SkillsViews.swift:53-66` (root: fact card, plank "Skills", rows, Mastery row), 97-139 (page: stepper card, planks "Level 5 profession" / "Level 10 profession", locked card, plank "Statue of Uncertainty"), 155 (cards side by side; stacked when more than 2 or at large text), 171-218 (card: name, effect, figure, relation, box "Chosen" / "Choose"); `AppShellCoordinator.swift:2204-2210` (search → the skill's page); tests `SkillsScreenTests.swift` (root composes and opens, stepper steps, cards choose with no check-off).

## Scope

- `ui/skills/SkillsRootScreen.kt`: bar "Skills" + farm line; `StardewFactCard` "Farmer level N"; plank "Skills" with five rows; the Mastery row; rows push `skill/{id}` and `skills/mastery` on the same tab.
- `ui/skills/SkillPageScreen.kt`: `StardewStepperCard` (`ui/design/StardewFactCard.kt:92`) for the level; tier planks of `ProfessionCard`s; locked fact card; statue plank. Every write stays on the page (iOS reloads in place) through `launchEdit`.
- `ui/skills/ProfessionCard.kt` (feature-local): a selectable card with name, effect, figure, relation and a box reading "Chosen" / "Choose"; two in a row, stacked when there are four or at font scale ≥ 1.3; one accessibility node with the selected state.
- `ui/skills/SkillsRoutes.kt` (ASV-300's): `skills` and `skill/{id}` render these; group holder `SkillsSourceHolder` remembered once (A14); `skill/{id}` on another tab uses its own source.

## Out of scope

- Mastery list (ASV-308, same route file, after this). A `ui/design` card component (README decisions).

## Acceptance criteria

- [x] `SkillsScreenTest` (`RoomTestDb`): Farming row pushes `skill/farming`; step to 5 shows "Level 5 profession" with Tiller and Rancher; choose Tiller, step to 10, the level-10 plank shows Artisan and Agriculturist only; choose Artisan; Back: root row reads "Level 10 · Tiller, Artisan" and the card "Farmer level 5"; search result `skill:profession.tiller` on Explore shows the Farming page.
- [x] Goldens `skills_root_{light,dark}`, `skill_page_level10_light` (Tiller chosen), `skill_page_four_cards_light` (level 10, no level-5 choice).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The Skills group is a nested graph `tab/Checklists/skillsGroup` holding the root and the Mastery route (still Coming soon); `SkillsSourceHolder` lives in its entry. `skill/{id}` stays an every-tab route outside the group: on the Checklists tab it looks the group entry up (shares the root's source), on any other tab it uses its own entry. | A14 and the review note; as `rememberBooksSource`. Putting Mastery in the group now lets ASV-308 swap only its screen. The group name is a sibling of `skills`, so no `skill/{id}` / `skills/…` pattern matches it. |
| "One per farm id": the holder is remembered once per screen (not keyed on the farm); `SkillsSource.forCurrentFarm` already keeps one `SkillsProgress` per farm id and follows a farm switch. | Re-keying the holder per farm would rebuild the source for nothing; A13's farm-id keying is satisfied inside the source. |
| An unknown `skill/{id}` shows the bar "Skills" over the backdrop alone, never the root. | Review routing rule; same empty state as the book and pond pages. |
| A card's tap calls `SkillPageModel.toggle(id)` only; the stepper calls `setLevel(level ± 1)`; both through `launchEdit`, no go-back. | Review note; A12/A13 (iOS reloads in place). |
| Cards: side by side with equal heights (box at the bottom) for two; stacked for more than two or at font scale ≥ 1.3 (`ProfessionCardMetric.STACKED_FONT_SCALE`). One TalkBack node: label = spoken words, `stateDescription` "Chosen"/"Choose", `selected`, role Button, click labelled "Choose X"/"Remove X" plus the same custom action. | Ticket Scope; iOS `ProfessionPair` / `ProfessionCardView`. |
| Out-of-Files edit: `ui/design/ListDisplayOptions.kt` list-id comment gains `skills.mastery` (comment only). | Review note. |

## Close-out

Built the Skills root (`SkillsRootScreen`), the skill page (`SkillPageScreen`) and the feature-local `ProfessionCardView` / `ProfessionPair`; `SkillsRoutes.kt` now registers the root and Mastery in the nested group graph and `skill/{id}` on every tab with the remembered `SkillsSourceHolder`. `SkillsScreenTest` (7 tests, `RoomTestDb`): the criteria walk, the Explore search result `skill:profession.tiller` opening Farming, un-choose via the model, the Mastery row's route, the unknown-id empty state, the shared group holder, and the stacking rule. `SkillsScreenshotTest`: the four goldens. `SprintFiveRoutesTest` still passes. Comment-only edit to `ui/design/ListDisplayOptions.kt` (see Decisions).

Planned files: `…/ui/skills/{SkillsRootScreen,SkillPageScreen,ProfessionCard}.kt` (new), `…/ui/skills/SkillsRoutes.kt`; tests `test/…/ui/skills/{SkillsScreenTest,SkillsScreenshotTest}.kt`, goldens. About 500 lines.
