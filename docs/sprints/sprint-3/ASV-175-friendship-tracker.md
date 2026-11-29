# ASV-175: Build the Friendship tracker and its villager editor

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-161, ASV-165, ASV-166, ASV-167 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker
**iOS reference (at `034ccf35`):** `Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViewModel.swift`, `FriendshipRows.swift`, `FriendshipViews.swift`, `FriendshipEditorModel.swift`, `FriendshipFeature.swift`; tests `FriendshipViewModelTests.swift`, `FriendshipScreenTests.swift`

## Scope

- `…/ui/villagers/FriendshipModel.kt`: a port of `FriendshipViewModel` (rows per villager on today's absolute day: hearts, cap, meter full, partner, gifts this week n/2 (not for the partner), gifted today, can gift today, talked today, available, birthday badge "×8" ("Birthday" alone for the partner), decay warning; sort in-game/A–Z; hide-completed = meter full; extras `relevantNow` (absent = on, `off`) and `needsAttention` (`on`); empty-state resolution) and of `FriendshipEditorModel` (hearts stepper, dating toggle offered for dateable non-partners, gift log).
- `…/ui/villagers/FriendshipScreen.kt` (list id `friendship`, "Search villagers") and `FriendshipEditorScreen.kt` at `friendship/{name}`; the talked-to box is the list's one check-off; a villager who is away shows why and no box.
- `VillagersNavGraph.kt`: `friendship` and `friendship/{name}` render these screens.

## Out of scope

- The day advance that clears talked-to (Sprint 2 Today); save import (Sprint 6); reminders (Sprint 8).

## Acceptance criteria

- [ ] `FriendshipModelTest` ports `FriendshipViewModelTests` cases (names cited), including: decay warning for hearts 4, not talked, not full; none once talked; Kent away in Year 1 shows no box and no warning; Needs attention hides a villager talked to and gifted today.
- [ ] `FriendshipScreenTest`: tapping the box writes `friendshipTalked/<id>` completed; the editor's dating toggle writes `friendshipDating/<id>` = `on`; extras survive recreating the screen.
- [ ] Goldens: `friendship_{light,dark}`, `friendship_editor_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

