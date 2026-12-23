# ASV-633: Pin that the Friendship and Heart events lists write the player viewed at tap time, and require the read player (BACKLOG 15.12, 15.13)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-603 (edits `villagers/FriendshipProgress.kt`) |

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

- [ ] `CoopVillagersTest.theFriendshipListsBox_writesThePlayerViewedAtTapTime` fails when the list's writer uses the player it was built with (recorded, then reverted).
- [ ] `CoopVillagersTest.theHeartEventsListsBox_writesThePlayerViewedAtTapTime` fails under the same mutation of that list (recorded, then reverted).
- [ ] `readOnly` has no default player; the project compiles and tests pass.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
