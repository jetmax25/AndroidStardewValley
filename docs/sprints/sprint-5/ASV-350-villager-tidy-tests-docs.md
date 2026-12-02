# ASV-350: Remove the villager dead code, close the villager test gaps and list the sprint-3 goldens

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-349 (`ANDROID.md`; `ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.2.7, 10.3.1, 10.3.4, 10.4.1 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (tidy and tests on ticked Villagers rows)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/` `StardewButton` (icon variant).

## Scope

- 10.2.7: remove `ShellStrings.SCHEDULE` (`ui/shell/StardewShell.kt:92`; only a test reads it) and `VillagerRelationshipModel.onChange` (unused); add `StardewButton(icon = …)` (`ui/design/StardewButton.kt`) so the Schedule button stops drawing its own look (`ui/villagers/VillagerDetailScreen.kt`).
- 10.3.1: `test/…/ui/villagers/VillagerDetailScreenshotTest.kt:204` measures gift tiles by `spriteKey`, not by name.
- 10.3.4: the "disabled on every tile" test covers every taste, not Loves only (#92); `FriendshipEditorScreenTest`'s partner case is on screen (#145); a test runs "Next day" while the Friendship list is open (ASV-176); `VillagersNavGraphTest`'s heading check uses `waitUntil` (#90).
- 10.4.1: `docs/design-system/ANDROID.md`'s screenshot-test list names the sprint-3 goldens (`villagers_grid*`, villager detail and relationship card, `gifts_list_*`, `birthdays_*`, `heart_event*`, `schedule_*`, `friendship*`).

## Out of scope

- `ShellStrings` other than `SCHEDULE`; the shell's behaviour (a one-constant removal from `StardewShell.kt`, claimed at dispatch: no other S5 ticket edits it).

## Acceptance criteria

- [ ] `grep -rn "ShellStrings.SCHEDULE\|fun onChange" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell app/src/main/java/com/pickledgames/stardewvalleyguide/villagers/VillagerRelationshipModel.kt` finds nothing.
- [ ] Each strengthened test fails when its behaviour is reverted (the close-out names the revert).
- [ ] Villager detail goldens unchanged by the button change, or listed.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/shell/StardewShell.kt` (one constant), `…/villagers/VillagerRelationshipModel.kt`, `…/ui/design/StardewButton.kt`, `…/ui/villagers/VillagerDetailScreen.kt`, the villager tests named above, `docs/design-system/ANDROID.md`. About 250 lines.
