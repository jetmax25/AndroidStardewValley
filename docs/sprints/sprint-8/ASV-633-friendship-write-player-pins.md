# ASV-633: Pin that the Friendship and Heart events lists write the player viewed at tap time, and require the read player (BACKLOG 15.12, 15.13)

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#392) | logic | ASV-603 (edits `villagers/FriendshipProgress.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Villagers
**iOS reference (at `034ccf35`):** `SDTrackerProgressService.swift:174-193, 233-250` (`farmhandID()` read at write time; DECISIONS A20)

`…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`, `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `test/…/ui/villagers/CoopVillagersTest.kt`: two cases. With the Friendship list open, switch the viewed player (`coop.setViewedPlayer`, the same open screen), tap a talked-to box: only the newly viewed player's `friendshipTalked` row is written. The same for a heart event's box on the Heart events list. The write must be tapped before the screen rebuilds for the switch (gate the rebuild, or drive the list's model as built for the old player): a case that only taps the rebuilt screen does not kill the mutation.
- `…/villagers/FriendshipProgress.kt`: drop the `playerId = ProgressScope.HOST` default of `readOnly`. Every caller in `app/src/main` already passes one. Pass `ProgressScope.HOST` explicitly in the tests that relied on the default (`SaveImportApplierTest`, `VillagerRelationshipModelTest`, `FriendshipRulesTest`, `FriendshipProgressTest`): an authorised mechanical edit.

## Out of scope

- BACKLOG 15.22 (`setSpouse` has no production caller).

**Files:** edited `…/villagers/FriendshipProgress.kt`, `test/…/ui/villagers/CoopVillagersTest.kt`, `test/…/saveimport/SaveImportApplierTest.kt`, `test/…/villagers/{VillagerRelationshipModelTest,FriendshipRulesTest,FriendshipProgressTest}.kt`. About 90 lines.

## Acceptance criteria

- [x] `CoopVillagersTest.theFriendshipListsBox_writesThePlayerViewedAtTapTime` fails when the list's writer uses the player it was built with (recorded, then reverted).
- [x] `CoopVillagersTest.theHeartEventsListsBox_writesThePlayerViewedAtTapTime` fails under the same mutation of that list (recorded, then reverted).
- [x] `readOnly` has no default player; the project compiles and tests pass.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51419925247 passed on `95fce924`, the head merged as #392 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Both cases go through the real screen: the compose clock is stopped, the viewed player switched, and the box tapped with `down` and `up` (no `click`, whose move lets a frame pass and rebuild the list first: with `click` both cases passed under the mutation). | The old-built list is what writes, and the case covers the screen's wiring, not only the model's. |
| `HeartEventProgress.readOnly` keeps its host default. | Out of the ticket's Scope (BACKLOG 15.13 names `FriendshipProgress`); a follow-up. |
| The full validate command was not run locally (dispatch notes: the Mac is overloaded); CI runs it, and its box stays unticked until then. | |

## Close-out

- Mutation (recorded, then reverted): `writePlayer = { key.playerId }` in `FriendshipScreen` and `HeartEventsScreen` (the list's writer uses the player it was built with). `theFriendshipListsBox_writesThePlayerViewedAtTapTime` failed: expected Sam's `(player-…, Abigail)`, was the host's `("", Abigail)`. `theHeartEventsListsBox_writesThePlayerViewedAtTapTime` failed: expected `("", 134), (player-…, 133)`, was `("", 133), ("", 134)`.
- `FriendshipProgress.readOnly` has no default player. `ProgressScope.HOST` is passed in the five test calls that relied on it (`SaveImportApplierTest`, `VillagerRelationshipModelTest` twice, `FriendshipRulesTest`, `FriendshipProgressTest`).
- Local: the ticket's test classes, `FriendshipScreenTest`, `HeartEventsScreenTest`, `assembleDebug`, `lintDebug` and the four Python checks. The full validate command runs in CI.
