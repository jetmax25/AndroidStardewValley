# ASV-307: Build the Skills root and the skill page with its profession cards

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-300, ASV-306 |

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

- [ ] `SkillsScreenTest` (`RoomTestDb`): Farming row pushes `skill/farming`; step to 5 shows "Level 5 profession" with Tiller and Rancher; choose Tiller, step to 10, the level-10 plank shows Artisan and Agriculturist only; choose Artisan; Back: root row reads "Level 10 · Tiller, Artisan" and the card "Farmer level 5"; search result `skill:profession.tiller` on Explore shows the Farming page.
- [ ] Goldens `skills_root_{light,dark}`, `skill_page_level10_light` (Tiller chosen), `skill_page_four_cards_light` (level 10, no level-5 choice).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/skills/{SkillsRootScreen,SkillPageScreen,ProfessionCard}.kt` (new), `…/ui/skills/SkillsRoutes.kt`; tests `test/…/ui/skills/{SkillsScreenTest,SkillsScreenshotTest}.kt`, goldens. About 500 lines.
