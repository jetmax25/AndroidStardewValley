# ASV-306: Port the Skills root, skill page and Mastery list models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-305 |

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

- [x] `SkillsModelsTest`: ports every `SkillsViewModelTests` case by name (13: root, farm switch, tiers, Tiller comparison, all four with no level-5 choice, un-choose, lowering keeps professions, figure, statue, unknown skill, mastery relevance, bundled level 10, list id and placeholder); `skill/profession.tiller` resolves to Farming.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Amendment (a), from the ASV-305 review (#157, binding): the profession lock is per farm and player at companion level (`SkillsProgress.lockFor`, a `ConcurrentHashMap<(farmId, playerId), Mutex>`, like `FriendshipProgress.giftLock`), not per instance. `SkillsSource` also keeps one `SkillsProgress` per farm id (current farm mapped to its id, repeats dropped). Test `twoInstancesForOneFarmAndPlayerShareTheLock`. | A new instance on each farm-flow emission (a day change) would hold a second lock for the same rows. The companion lock holds whoever builds the instance; the per-farm-id instance is the A14 shape. |
| Amendment (b), binding: `SkillsProgress.toggle(id)` decides "un-choose if chosen, else choose" on the fresh read under the lock. `SkillPageModel.toggle` calls it and never checks `isChosen`. Test `aQuickDoubleTapChoosesThenUnchooses`. | Deciding outside the lock lets a quick double tap read "not chosen" twice, so the second tap is lost. |
| Amendment (c), binding: the `levels()` KDoc says a stored 0 or negative value appears as 0. The test at the old `SkillsProgressTest.kt:151` now reads `store.completedIds(farmA, PROFESSION_TOGGLES)`. The private `apply(plan)` is renamed `writePlan`. The `skillRules()` KDoc says Android throws on an unreadable file. `ProfessionToggle`'s KDoc warns that future single-toggle writers (Crops, Machines, Animals) must go through `SkillsProgress`'s lock. `SkillsProgress.kt`, `SkillsRows.kt`, `ProfessionToggle.kt` and `SkillsProgressTest.kt` are edited for this (the lock map's KDoc now says how it differs from `giftLock`, which is one global `Mutex`); the amendment adds `SkillsProgress.kt` to Files. | Review of #157, findings 3, 4, 6, 7, 8. |
| Lock proofs: with `lockFor(farmId, playerId)` swapped for `Mutex()`, `twoInstancesForOneFarmAndPlayerShareTheLock` fails at round 0 (`expected:<[tiller]> but was:<[tiller, rancher]>`). With `toggle` written as `if (isChosen(id).first()) unchoose(id) else choose(id)`, `aQuickDoubleTapChoosesThenUnchooses` fails at round 0 (`expected:<[]> but was:<[tiller]>`). Both pass on the real code. | A14: a lock needs a test that fails without it. |
| The page's card-tap method is named `toggle(id)`, not the Scope's `choose(id)`. It toggles, as the Scope says, and ignores a card the page does not show. | Amendment (b) and iOS name it `toggle`; `choose` would read as never un-choosing. |
| "Card not shown" is checked against a fresh read in `SkillsSource.write`, not against the drawn state (iOS checks the drawn tiers). The choose/un-choose decision itself is made under the `SkillsProgress` lock. | The Android sources guard writes with a fresh read (`BooksSource`). The only race left is a level-10 tap against the other branch. It still ends on a valid tree, because the parent rules apply under the lock. |
| `SkillsSource` has no lock of its own. | Choices are the only multi-row writes and are serialized in `SkillsProgress`. A level is one row and a mastery claim is one transaction (`toggleCompleted`). |
| `SkillsData` bundles the six tables (iOS `SkillsFeatureDependencies` minus the stores). `SkillsSnapshot` is one read of levels, chosen and claimed. | The three models share both. Tests swap in the iOS fixtures (`SkillsFixtures.data`). |
| "Check-off" on Android is a completion flag, as in ASV-305. iOS's `bed.store.checkOffs == []` becomes "no row on either farm has `completed`". | `FarmStore` has no check-off hook. |
| `skills.mastery` is not added to the list-id comment in `ui/design/ListDisplayOptions.kt:78`. | That file is outside this ticket's Files. Listed as a follow-up in the PR. |

## Close-out

Done. Files: `…/skills/{SkillsSource,SkillsRootModel,SkillPageModel,MasteryListModel}.kt` (new); `…/skills/{SkillsProgress,SkillsRows,ProfessionToggle}.kt` (amendments a–c); tests `test/…/skills/SkillsModelsTest.kt` (new), `SkillsProgressTest.kt` and `SkillsFixtures.kt` (skills, masteries and `data` added, as iOS `SkillsFixtures`).

Tests:
- `SkillsModelsTest` (16): the 13 iOS cases by name, `aProfessionRouteOpensItsSkillsPage` (`profession.tiller` → Farming, `profession.luck` → null), `theMasteryPlankIsClaimedAndRelevantNowHidesPerksBeforeTheCave` and `aQuickDoubleTapOnACardChoosesThenUnchooses`.
- Review round 1 (#167): the level-9 cave checks now assert on a fresh read (`MasteryListModel.rows(data, source.snapshots().first())`), not on a wait the model's unchanged state satisfies at once. Proofs, with the code changed temporarily and then restored:
  - `required` hard-wired to 9 in `MasteryListModel.caveOpen` makes `testTheBundledMasteryNeedsLevel10` fail with "the bundled cave opened at level 9".
  - `SkillPageModel.toggle` deciding by itself (`snapshot.isChosen`, then `choose` / `unchoose`) makes `aQuickDoubleTapOnACardChoosesThenUnchooses` fail at round 0 with `expected:<[]> but was:<[tiller]>`.
- `SkillsProgressTest` (14): the 12 from ASV-305 and the two lock proofs above.

Validate command: `BUILD SUCCESSFUL in 5m 2s`; the four Python checks all exit 0.
