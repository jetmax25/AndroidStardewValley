# ASV-175: Port the friendship models: tracker list, tracker editor and villager relationship

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-161, ASV-164, ASV-165 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagerRelationshipModel.swift` and `Tests/VillagersFeatureTests/VillagerRelationshipTests.swift`; `Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViewModel.swift`, `FriendshipRows.swift`, `FriendshipEditorModel.swift`, `FriendshipFeature.swift`; tests `FriendshipViewModelTests.swift`, `FriendshipTestBed.swift`

## Scope

- `…/villagers/FriendshipListModel.kt`: a port of `FriendshipViewModel` fed by `Flow`s: one row per villager on today's absolute day (hearts, cap, meter full, partner, gifts this week n/2 (not for the partner), gifted today, can gift today, talked today, available, birthday badge "×8" ("Birthday" alone for the partner), decay warning); sort in-game (birthday calendar) or A–Z; search "Search villagers"; hide-completed = meter full; extras `relevantNow` (absent = on, `off`) and `needsAttention` (`on`) of list `friendship` through ASV-165's store; `toggleTalked` (the one check-off; nothing for a villager who is away); empty-state resolution through the existing `ListEmptyState.resolve`.
- `…/villagers/FriendshipEditorModel.kt`: a port of `FriendshipEditorModel`: hearts stepper ("not set" = −1 clears), the dating toggle offered only for a dateable villager who is not the partner, and the "Gifts" row's target (that villager's detail). Edits only.
- `…/villagers/VillagerRelationshipModel.kt`: a port of iOS `VillagerRelationshipModel` (ASV-170's friendship and marriage cards: stepper value and range, hearts text, partner word, partner button title and status line, `togglePartner`).
- JVM tests porting `FriendshipViewModelTests` and `VillagerRelationshipTests` (model cases) case by case.

## Out of scope

- Screens (ASV-176). The day advance that clears talked-to (Sprint 2 ASV-121).

## Acceptance criteria

- [x] `FriendshipListModelTest` ports `FriendshipViewModelTests` (names cited), including: decay warning for hearts 4, not talked, meter not full; none once talked; Kent in Year 1 is away (no box, no warning, hidden under Relevant now); Needs attention hides a villager talked to and gifted today; a spouse shows no "n/2".
- [x] `FriendshipEditorModelTest`: dating offered for Abigail, not for Lewis and not once Abigail is spouse; toggling writes `friendshipDating/Abigail` = `on` then clears it (Room in-memory).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `FriendshipListModel` takes `Flow`s (villagers, marriages, `FarmContext`, one `FriendshipSnapshot`) and a `setTalked` lambda; `forFarm(guideData, store, farmId, displayOptions, playerId)` wires them. | Same shape as ASV-162's `HeartEventsModel.forFarm`; tests feed local fixture villagers. |
| `FriendshipSnapshot.observe` reads the five friendship domains once each (`FarmStore.progress`) and every row is derived from those maps by `FriendshipListModel.row`, which applies `FriendshipProgress`'s rules (cap, clamp, status, meter full, gifts, decay) through `FriendshipRules`. | Reviewer note on ASV-161/162: no Room observer per villager. Five observers for the whole list. |
| Today is `FarmDate.of(context).absoluteDay` of the farm's stored context; Ginger Island from the same context. | iOS reads `dependencies.today()` and `farmContext.currentContext`; one source keeps both in step. |
| The row tags (iOS `FriendshipRowView.tags`, a view in iOS) are ported as `FriendshipText.tags(row)` returning `FriendshipTag(text, spoken, icon)`; the screen maps `icon` to a sprite. | The iOS view-model tests assert through the tags; keeping them in the model makes the cases portable and gives ASV-176 one source of words. |
| `FriendshipRow.isChecked` (null for a villager who is away) carries iOS `content.isChecked`. | The Kent cases assert it; the screen draws no box for null. |
| A–Z uses `String.CASE_INSENSITIVE_ORDER` (stable). | iOS `localizedCaseInsensitiveCompare`; villager names are ASCII. |
| `toggleTalked` and `FriendshipEditorModel.setDating` are `suspend` and return whether they wrote. | Writes suspend in `FriendshipProgress`; the Boolean lets tests and the screen tell a refused tap. |
| `FriendshipEditorModel.state.offersDating` follows the spouse slot live; iOS computes it once when the page opens. | Same result on open; a page left open no longer offers dating to a villager who has become the partner. The ticket AC ("not once Abigail is spouse") holds either way. |
| The editor's "Gifts" row is `giftsTargetId` (the Villagers id) plus `openGifts()` calling the host's `showVillager`; `offersGifts` is false without a host. | The ticket asks for a target id or callback; ASV-176 wires navigation. |
| `VillagerRelationshipModel` exposes a `state` flow (`VillagerRelationshipState`) for the read properties and suspending `setStepper` / `togglePartner`; iOS's `revision` / `refresh()` are not ported. | The flow re-emits on every store write, which is what `revision` existed for. |
| Per-farm iOS cases (`switchFarm`) are ported with one model per farm. | Models are bound to one farm, as `FriendshipProgress` and `HeartEventsModel`. |

## Close-out

- `villagers/FriendshipListModel.kt` (new): `FriendshipRow`, `FriendshipTag`, `FriendshipText` (words and `tags`), `FriendshipSnapshot` (five domain reads per farm), `FriendshipListState`, `FriendshipListModel` (calendar or A–Z sort, "Search villagers", hide-completed = meter full, Relevant now / Needs attention extras of list `friendship` through ASV-165's menu, `toggleTalked`, `resolve` through `ListEmptyState.resolve`, `forFarm`).
- `villagers/FriendshipEditorModel.kt` (new): hearts stepper (−1 clears, capped), dating toggle only for a dateable non-partner, "Gifts" target id and `openGifts()`.
- `villagers/VillagerRelationshipModel.kt` (new): stepper value and range, hearts text, partner word, button title, status line, `togglePartner`.
- Tests: `FriendshipListModelTest` (18: all 15 iOS `FriendshipViewModelTests` cases, each named in its KDoc, plus No matches with no search, All done, `forFarm` over the bundled tables), `FriendshipEditorModelTest` (5: both ticket ACs, the model half of iOS `FriendshipScreenTests.testTheHeartsStepperAndDatingToggleWriteTheStoreAndNeverACheckOff`, spouse cap, Gifts row), `VillagerRelationshipModelTest` (7: the 5 model cases of iOS `VillagerRelationshipTests` plus the never-check-off case and no store).
- Validate command: `BUILD SUCCESSFUL in 1m 53s`; `Reference data ok.`; `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`; 549 JVM tests, 0 failures, 0 errors.
- Not ported (screen halves, ASV-176 / ASV-170): `FriendshipFeatureFactory.title`; iOS `VillagerRelationshipTests` `MarriageFacts`, detail, and Children cases.
