# ASV-175: Port the Friendship tracker's list and editor models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-161, ASV-165 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker
**iOS reference (at `034ccf35`):** `Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViewModel.swift`, `FriendshipRows.swift`, `FriendshipEditorModel.swift`, `FriendshipFeature.swift`; tests `FriendshipViewModelTests.swift`, `FriendshipTestBed.swift`

## Scope

- `…/villagers/FriendshipListModel.kt`: a port of `FriendshipViewModel` fed by `Flow`s: one row per villager on today's absolute day (hearts, cap, meter full, partner, gifts this week n/2 (not for the partner), gifted today, can gift today, talked today, available, birthday badge "×8" ("Birthday" alone for the partner), decay warning); sort in-game (birthday calendar) or A–Z; search "Search villagers"; hide-completed = meter full; extras `relevantNow` (absent = on, `off`) and `needsAttention` (`on`) of list `friendship` through ASV-165's store; `toggleTalked` (the one check-off; nothing for a villager who is away); empty-state resolution through the existing `ListEmptyState.resolve`.
- `…/villagers/FriendshipEditorModel.kt`: a port of `FriendshipEditorModel`: hearts stepper ("not set" = −1 clears), the dating toggle offered only for a dateable villager who is not the partner, and the "Gifts" row's target (that villager's detail). Edits only.
- JVM tests porting `FriendshipViewModelTests` case by case.

## Out of scope

- Screens (ASV-176). The day advance that clears talked-to (Sprint 2 ASV-121).

## Acceptance criteria

- [ ] `FriendshipListModelTest` ports `FriendshipViewModelTests` (names cited), including: decay warning for hearts 4, not talked, meter not full; none once talked; Kent in Year 1 is away (no box, no warning, hidden under Relevant now); Needs attention hides a villager talked to and gifted today; a spouse shows no "n/2".
- [ ] `FriendshipEditorModelTest`: dating offered for Abigail, not for Lewis and not once Abigail is spouse; toggling writes `friendshipDating/Abigail` = `on` then clears it (Room in-memory).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

