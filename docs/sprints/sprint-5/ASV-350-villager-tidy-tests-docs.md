# ASV-350: Remove the villager dead code, close the villager test gaps and list the sprint-3 goldens

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-349 (`ANDROID.md`; `ui/villagers` lane order) |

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

- [x] `grep -rn "ShellStrings.SCHEDULE\|fun onChange" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell app/src/main/java/com/pickledgames/stardewvalleyguide/villagers/VillagerRelationshipModel.kt` finds nothing.
- [x] Each strengthened test fails when its behaviour is reverted (the close-out names the revert).
- [x] Villager detail goldens unchanged by the button change, or listed.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `StardewButton` takes `icon: (@Composable () -> Unit)? = null`, a slot, not an asset name. | The caller sizes the icon (the calendar scales with `rowTitle`, iOS `calendar()`); a slot keeps the button free of art rules. |
| With an icon the button is as wide as its content, with `space.s` all round and a 4 dp gap; the 44 dp minimum still applies. | iOS sets these on the button itself (`imagePlacement = .top`, `imagePadding = 4`, `contentInsets` `StardewSpace.s`); the old Schedule button drew exactly this, so the goldens hold. |
| The icon form keeps one TalkBack stop named by the title (`clearAndSetSemantics`), as the old Schedule button did. | The icon is art only; the tests find the button by that name. |
| `VillagersNavGraphTest` keeps its "no Coming soon: Schedule" check, now spelled with `VillagerDetailStrings.SCHEDULE`. | The placeholder string is gone; the words still name what must not appear. |
| The Next-day test calls `DailyDomainRegistrations.registerAll()` itself. | The Robolectric test application is not `StardewApp`, which registers the daily domains at start. |
| The disabled-tile test first checks that every taste's tiles offer the gift before it is logged. | So "no tile offers it" after the gift cannot pass on an empty screen. |
| `test/…/villagers/VillagerRelationshipModelTest.kt` (outside the Files line): drops the `onChange` change count. | The removed property's only reader; needed for the removal to compile. Also in the PR body under "Out-of-ticket edits". |
| Carry-over from the ASV-345 review: `everySmallSprite_isDrawnAtATieFreeSize` asserts the "Can be married" heart (30 × 30 art at 32 dp: 64 px, 32/15, tie-free). | Recorded as asked; the test already changes for 10.3.1. |

## Close-out

- 10.2.7: `ShellStrings.SCHEDULE` and `VillagerRelationshipModel.onChange` removed (its one test reader, `VillagerRelationshipModelTest.theStepperAndTheSelectorNeverCheckOff`, drops the change count). `StardewButton(icon = …)` draws the icon over the title; the villager page's Schedule button is now `StardewButton(SCHEDULE, onClick) { calendar }`, and its private look (press dimming, fill, padding) is gone with `VillagerDetailMetric.calendarGap` and `PRESSED_OPACITY`.
- 10.3.1: `VillagerDetailScreenshotTest` measures each gift tile by `GiftsListSections.sprite(graph, id, name)`, the art the tile draws. Nine of Abigail's checked tiles have a key other than their name (e.g. `Prismatic Shard` → `Prismatic_Shard`); the badge assert is added there too.
- 10.3.4, each with its revert (all four failed against the revert, run together; restored after):
  - `gaveAsGiftToday_writesTodaysStamp_thenIsDisabledOnEveryTileThatDay` now walks every taste's pill after the gift. Revert: tiles enabled for every taste but Loves (`giftEnabled || shown != Reaction.LOVE`): it fails (the old Loves-only test passed it).
  - `FriendshipEditorScreenTest.theDatingSwitch_isNotOfferedToTheFarmsPartner` (Abigail, the spouse, on screen; the switch appears once the spouse is cleared). Revert: `offersDating(false)` in `FriendshipEditorModel.state`: it fails.
  - `FriendshipScreenTest.nextDay_whileTheListIsOpen_clearsTheTalkedBoxes`. Revert: `FRIENDSHIP_TALKED` out of `DailyDomainRegistrations.DOMAINS`: it fails.
  - `VillagersNavGraphTest`: the Villagers and Birthdays heading checks wait (`waitForHeading`) before `assertIsDisplayed`. A missing heading still fails them, after the wait.
- 10.4.1: `ANDROID.md`'s screenshot list names every sprint-3 villager golden with its test, ticket and threshold; the Button row names the icon form.
- Goldens: none re-recorded; `verifyRoborazziDebug` passes on every villager detail golden with the new button.

Files: `…/ui/shell/StardewShell.kt` (one constant), `…/villagers/VillagerRelationshipModel.kt`, `…/ui/design/StardewButton.kt`, `…/ui/villagers/VillagerDetailScreen.kt`, the villager tests named above, `docs/design-system/ANDROID.md`. About 250 lines.
