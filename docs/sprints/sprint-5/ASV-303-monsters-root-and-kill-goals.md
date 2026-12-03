# ASV-303: Build the Monsters root and the Kill goals list

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-300, ASV-302 |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonstersFeature.swift:68-76, 112-131` (root "Monsters": rows **Kill goals**, **Monster list**), 168-173 (reload); `MonstersViews.swift:19-38` (root), 103-120 (goal row: box "Reward claimed", name, members, bar, status), 130-155 (row is one accessibility stop; ±1 adjustable; "Mark done"/"Mark not done"), 156-168 ("Set kills" alert: "Kills" field prefilled, **Set** / **Cancel**), 180-202 (chips −10, −1, +1, +10, **Set kills**; reward chip); tests `MonstersScreenTests.swift` (root rows push, rendered goals act, one-stop row, controls are buttons).

## Scope

- `ui/monsters/MonstersRootScreen.kt`: bar "Monsters" + farm line, two rows pushing `monsters/goals` and `monsters/list`.
- `ui/monsters/KillGoalsScreen.kt`: `StardewListScreen` with the saved sort menu and search; a goal card per row: "Reward claimed" box, name, "Monsters: …", progress bar, status text, a chip row (−10, −1, +1, +10, Set kills) and the reward chip (opens `deps.openItem`) or reward text; the Set kills dialog (number field prefilled with the kills, **Set**, **Cancel**). Every action stays on the screen (no `rememberToggleThenGoBack`); writes through `launchEdit` (A13); search text `rememberSaveable`; loads keyed on farm id.
- `ui/monsters/MonstersRoutes.kt` (ASV-300's): `monsters` and `monsters/goals` render these; the group's `MonstersSourceHolder` ViewModel lives in a nested graph entry and is remembered once per screen (`rememberMonstersSource`, as `rememberQuestsSource`, A14). Accessibility: the row is one semantic node with custom actions "Mark done"/"Mark not done" and the chips' actions.

## Out of scope

- Monster list and page (ASV-304, same route file, after this). A shared chip-row component in `ui/design` (feature-local here, README decisions).

## Acceptance criteria

- [x] `KillGoalsScreenTest` (`RoomTestDb`, waits on the screen): root rows push `monsters/goals` / `monsters/list` (`currentRoute()`); +10 twice then Set kills `1000` on Slimes shows "1000 / 1000 · Reward ready at the Guild"; ticking "Reward claimed" then Hide completed hides the row; Back from `monsters/list` keeps the goals' search text; a double tap on +1 under load stores exactly 2 (A14 source lock).
- [x] Goldens `monsters_root_light`, `monsters_goals_{light,dark}`, `monsters_set_kills_light`; render the same on Mac and Linux CI (no smoothed sprite scaling).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The Set kills prompt is drawn in the screen's own window (an opaque `surfaceOnArt` card on a 32% black scrim, **Cancel** / **Set** in the tint, a tap on the scrim or Back cancels; the list under it is cleared from TalkBack while it is open), not a Compose `AlertDialog`. | A text field inside an `AlertDialog` window never let Robolectric's Compose test go idle (`AppNotIdleException` after 60 s, with or without focus; a plain `Text` in its place passed), so neither `KillGoalsScreenTest` nor the `monsters_set_kills_light` golden could open it. The in-window prompt keeps iOS's alert content and modality and makes the golden a plain `onRoot` capture. |
| The prompt's field is not focused on open (iOS's alert focuses it). | Keeps the golden free of a blinking cursor; one tap opens the number keyboard. Alpha-first: a polish item. |
| The card is one TalkBack stop via `semantics(mergeDescendants = true)` with its texts cleared, and the drawn box and chips are `hideFromAccessibility()` (as `StardewHeartsStepper`'s buttons), not `clearAndSetSemantics` on the card. | Same TalkBack result as iOS R2 (one stop; "Mark done"/"Mark not done", then each chip's named action), while the drawn controls stay in the semantics tree, so the tests tap them by touch. |
| No TalkBack adjustable (swipe up/down = ±1) on the card. | Android has no adjustable trait outside a range (`setProgress`); a goal's kills have no top end. "Add 1" / "Subtract 1" are custom actions instead. **Superseded (sprint-5 close):** ASV-304's amendment (c) gave the card the `StardewStepperCard` adjustable pattern (ASV-304 Decisions). |
| Set kills above `Int.MAX_VALUE` clamps to `Int.MAX_VALUE` (`KillGoalsModel.parseKills`); past the 64-bit range is still "not a number". **Carry-over from the ASV-302 review (#168).** Out-of-Files edit: `…/monsters/KillGoalsModel.kt` and its test case in `KillGoalsModelTest`. | iOS stores any 64-bit `Int`; the Android slot is 32-bit, so the nearest faithful value is the maximum. iOS's `Int(text)` is nil past 64 bits, so that stays rejected. |
| The ASV-302 review's other carry-over (`MonstersSource.kt:79-86, 109-111`: the reach updates apart from kills and claims, one mixed frame on a farm switch) is **left for ASV-304**. | This ticket does not touch the source, and the Kill goals list never reads the reach (only the monster list and page do, ASV-304's screens). |
| The group's nested graph is `tab/Checklists/monstersGroup` (a sibling of `monsters`, as Fish Ponds' `fishPondsGroup`); the monster page `monster/{id}` stays outside it on every tab. | No `{id}` pattern can match the group route; the root and both lists are Checklists-only, so nothing here pushes a Checklists-only route from an every-tab page (ASV-300 routing rule). |
| The step chips are feature-local `MonstersChip` (`internal`, reusable by ASV-304), the `.stardew` button's look sized to their words in a `FlowRow`. | Ticket Out of scope: no shared chip in `ui/design`. |
| "Back from `monsters/list`" is tested by pushing `monsters/list` over the goals with `ShellNavigator.push`, then Back. | The goals screen has no control that opens the list; the push stands in for any page over it (the reward chip's item page is tested separately). |

## Close-out

Done. `KillGoalsScreenTest` 9/9: `theRootsRows_pushTheGoalsAndTheMonsterList`, `plusTenTwice_thenSetKills1000_showsTheRewardReady` (card label "1000 / 1000 kills", value "Reward ready at the Guild", 1000 stored), `setKills_cancelWritesNothing_andJunkWritesNothing`, `tickingRewardClaimed_thenHideCompleted_hidesTheRow`, `theCardIsOneStop_whoseActionsTickAndStep` (custom actions; Back closes the prompt, not the screen), `theRewardChip_opensTheItemOnTheChecklistsTab` (`tab/Checklists/item/(O)520`), `backFromTheMonsterList_keepsTheGoalsSearchText`, `aDoubleTapOnPlusOne_underLoad_storesExactlyTwo`, `aScrolledGoal_isReachable`. Lock check: with `lock.withLock` in `EradicationProgress.step` replaced by `run`, the double-tap test failed (stuck at "1 / 1000"); restored, it passes. `MonstersScreenshotTest` 4/4 (goldens `monsters_root_light`, `monsters_goals_{light,dark}`, `monsters_set_kills_light`; no sprite scaled, the box art only; each shot waits for the rows and the bar's farm line). `KillGoalsModelTest` 11/11 with the clamp case.

Files: `…/ui/monsters/{MonstersRootScreen,KillGoalsScreen}.kt` (new), `…/ui/monsters/MonstersRoutes.kt` (group, `MonstersSourceHolder`, `rememberMonstersSource`, strings); out of the Files line: `…/monsters/KillGoalsModel.kt` (`parseKills` clamp) and `test/…/monsters/KillGoalsModelTest.kt` (carry-over); tests `test/…/ui/monsters/{KillGoalsScreenTest,MonstersScreenshotTest}.kt`, four goldens. About 900 lines with tests.
