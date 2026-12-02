# ASV-306: Port the Skills root, skill page and Mastery list models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-305 |

**Parity row:** `docs/parity/MATRIX.md` → Skills, professions, mastery
**iOS reference (at `034ccf35`):** `Packages/SkillsFeature/Sources/SkillsFeature/SkillsViewModels.swift:13-55` (root: "Farmer level N", skill rows "Level 10 · Tiller, Artisan" / "Level 3 · No profession yet", Mastery row "X of 5 claimed"), 104-171 (skill page: stepper 0…10, level-5 tier from level 5, level-10 tier at 10 showing the chosen parent's two children or all four, only shown cards toggle), 178-236 (Mastery list: `skills.mastery`, "Search mastery perks", plank "Claimed", subtitle effect + " Gives the X.", cave open when every skill ≥ `masteryRequiredSkillLevel`, box only when open or ticked); `SkillsText.swift:49-52`; `SkillsFeature.swift:92-104, 124-128` (reload on appear and farm change); tests `SkillsViewModelTests.swift`.

## Scope

Under `…/skills/`:

- `SkillsSource.kt`: one source per screen group (A14), over `SkillsProgress` for the current farm; follows a farm switch.
- `SkillsRootModel.kt`: farmer level card, rows in `inGameOrder` with subtitles, Mastery row; opens `skill/{id}` and `skills/mastery`.
- `SkillPageModel.kt`: title = skill name; stepper "Farming level 5" (0…10; each step an edit); tiers and cards (name, effect, figure, relation, chosen); locked text; statue line; `choose(id)` (toggles; ignored for a card not shown); resolves `profession.<id>` to its skill (ASV-300's search route); `null` for an unknown id.
- `MasteryListModel.kt`: tracker-list rows (`TrackerList.kt`), list id `skills.mastery` (sort, show-completed, `relevantNow` saved), placeholder, plank "Claimed"; relevant and toggleable per iOS.

## Out of scope

- Screens (ASV-307, 308).

## Acceptance criteria

- [ ] `SkillsModelsTest`: ports every `SkillsViewModelTests` case by name (13: root, farm switch, tiers, Tiller comparison, all four with no level-5 choice, un-choose, lowering keeps professions, figure, statue, unknown skill, mastery relevance, bundled level 10, list id and placeholder); `skill/profession.tiller` resolves to Farming.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/skills/{SkillsSource,SkillsRootModel,SkillPageModel,MasteryListModel}.kt` (new); tests under `test/…/skills/`. About 450 lines.
