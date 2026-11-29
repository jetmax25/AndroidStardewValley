# ASV-176: Build the Friendship tracker and its villager page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-166, ASV-167, ASV-169, ASV-175, ASV-177, S2 ASV-127 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker
**iOS reference (at `034ccf35`):** `Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViews.swift`, `FriendshipFeature.swift`; tests `FriendshipScreenTests.swift`

## Scope

- `…/ui/villagers/FriendshipScreen.kt` at route `friendship`: List header ("Search villagers", Sort & filter; Relevant now and Needs attention as iOS places them), rows with face, name, heart meter, tags (gifts this week, Gifted today, birthday badge, decay warning; ASV-166 tags row) and the talked-to box; a villager who is away shows why and no box.
- `…/ui/villagers/FriendshipEditorScreen.kt` at `friendship/{name}`: hearts stepper, the dating switch (Sprint 2 ASV-127 `StardewSwitch`), and a "Gifts" row to `villager/{name}`.
- `VillagersNavGraph.kt`: `friendship` and `friendship/{name}` render these screens.

## Out of scope

- Save import (Sprint 6); reminders (Sprint 8).

## Acceptance criteria

- [ ] `FriendshipScreenTest` ports `FriendshipScreenTests` cases (names cited): tapping the box writes `friendshipTalked/<id>` completed; the editor's dating switch writes `friendshipDating/<id>` = `on`; extras survive recreating the screen; "Gifts" routes to the villager detail.
- [ ] Goldens: `friendship_{light,dark}`, `friendship_editor_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

