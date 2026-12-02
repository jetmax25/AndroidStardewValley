# ASV-176: Build the Friendship tracker and its villager page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-166, ASV-167, ASV-169, ASV-175, ASV-177, S2 ASV-127 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker
**iOS reference (at `034ccf35`):** `Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViews.swift`, `FriendshipFeature.swift`; tests `FriendshipScreenTests.swift`

## Scope

- `…/ui/villagers/FriendshipScreen.kt` at route `friendship`: List header ("Search villagers", Sort & filter; Relevant now and Needs attention as iOS places them), rows with face, name, heart meter, tags (gifts this week, Gifted today, birthday badge, decay warning; ASV-166 tags row) and the talked-to box; a villager who is away shows why and no box.
- `…/ui/villagers/FriendshipEditorScreen.kt` at `friendship/{name}`: hearts stepper, the dating switch (Sprint 2 ASV-127 `StardewSwitch`), and a "Gifts" row to `villager/{name}`.
- `VillagersNavGraph.kt`: `friendship` and `friendship/{name}` render these screens.

## Out of scope

- Save import (Sprint 6); reminders (Sprint 8).

## Acceptance criteria

- [x] `FriendshipScreenTest` ports `FriendshipScreenTests` cases (names cited): tapping the box writes `friendshipTalked/<id>` completed; the editor's dating switch writes `friendshipDating/<id>` = `on`; extras survive recreating the screen; "Gifts" routes to the villager detail.
- [x] Goldens: `friendship_{light,dark}`, `friendship_editor_{light,dark}`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The list's rows draw the heart as the first tag ("♥ 6/10"), not a separate `StardewHeartMeter`. | iOS `FriendshipRowView.tags` draws the meter as the heart tag of the `tags` row; the Scope's "heart meter" is that tag. |
| No inline pill rows: Sort, Completed, Relevant now and Needs attention are all in the sheet. | iOS `FriendshipListView` hands `StardewListScreen` no `pills` (its default is `[]`). |
| With no farm the list shows its bar and header and no rows; the page shows only the **Gifts** row. | A model over no villagers answers at once, so nothing waits on `forFarm` for a farm that is not there (review note 2); a control that writes nowhere is not drawn, as on the villager detail. Same as Heart Events and Cooking. |
| The editor's criteria (dating switch, **Gifts**) are tested in `FriendshipEditorScreenTest`, the list's in `FriendshipScreenTest`; the goldens are in `FriendshipGoldenScreenTest`. | One class per screen; every name stays inside the claimed `Friendship*ScreenTest.kt`. |
| Talked-to taps are serialised with a FIFO `Mutex` (`FriendshipTalkedToggles`); two quick taps are two toggles. | `toggleTalked` reads then writes; iOS writes synchronously, so two taps there are two toggles (review note 1). |
| The stepper and switch draw the last tap's value and write in tap order (`FriendshipEditorEdits`), one per model, ignoring taps until the store has answered. A step is the difference the card reports against the value it was drawn with. | Review notes 3 and 4: no stale value after a farm switch; two taps on + are two steps, as iOS's `Stepper`. |
| Spring 14 golden window is 740 dp tall at xxxhdpi, so only Kent to Gus are composed. | Those faces are tie-free at 192 px; Maru (the next) has a tied column. Goldens compare exactly, no tolerance. |
| `VillagersStrings` (the placeholder's one word) removed from `VillagersNavGraph.kt`. | Its only use was the Coming soon placeholder this ticket replaces; the bar title is `FriendshipStrings.TITLE`. |

## Close-out


- `ui/villagers/FriendshipScreen.kt` (new): `FriendshipScreen(deps, onOpenVillager)` over ASV-175's `FriendshipListModel.forFarm` for the current farm, and `FriendshipList(...)`. Bar "Friendship" over the farm line, then one `LazyColumn` (`StardewListScreen`): "Search villagers", Sort & filter on list `friendship` (no pill rows, as iOS; Sort, Completed, Relevant now, Needs attention in `StardewFilterSheet`), then a `StardewRow` per villager with the face, the name, the `tags` line (heart "6/10", gift "1/2", "Gifted today", cake "×8", "Loses points tonight") and the talked-to box; an away villager reads "Away until Year 2" / "Needs Ginger Island" and has no box. The empty state's way out is `FriendshipListModel.resolve`. No farm: a model over no villagers, so the header shows at once with no rows.
- `ui/villagers/FriendshipEditorScreen.kt` (new): `FriendshipEditorScreen(name, deps, onOpenVillager)` over `FriendshipEditorModel` and `FriendshipEditor(...)`. Bar = villager over the farm line; one `LazyColumn`: `StardewHeartsStepper` ("6 of 10 hearts", TalkBack "Hearts with Abigail"), the `StardewSwitch` "Dating" when offered, the "Gifts" row (`.opens`) to `villager/{name}`. No farm: the Gifts row alone; an unknown name: the not-found message.
- `ui/villagers/FriendshipEdits.kt` (new): `FriendshipTalkedToggles` (FIFO `Mutex` around `toggleTalked`) and `FriendshipEditorEdits` (draws the last tap's hearts/dating, writes in tap order, ignores taps until the store has answered; one per model, so a farm switch starts unloaded). All writes via `launchEdit` from `ui.design`.
- `VillagersNavGraph.kt`: the Friendship hub row and `friendship/{name}` render these screens; the unused `VillagersStrings` placeholder word removed.
- Tests:
  - `FriendshipScreenTest` (7): iOS `testTheRootIsTitledFriendshipAndARowPushesTheVillagersPage`, `testTheRenderedListComposesEveryPartAndItsControlsAct` (labels, "Not done", Kent no box, activate opens, Mark done ticks); tapping the box writes `friendshipTalked/Lewis true`; a fast double tap toggles twice (2 writes, ends unticked); extras survive recreating the screen; no farm shows the header and no rows; search.
  - `FriendshipEditorScreenTest` (8): iOS `testTheRenderedPageComposesTheStepperDatingAndGiftsAndTheyAct` and `testTheHeartsStepperAndDatingToggleWriteTheStoreAndNeverACheckOff` (offers dating); dating writes `friendshipDating/Abigail on`, again clears it; Gifts opens "Abigail"; two quick taps on + store 1; taps before load write nothing; after a farm switch − steps 8 → 7 on the new farm, the old keeps 2; no farm; unknown name.
  - `FriendshipGoldenScreenTest` (5): the four goldens and `everySprite_isDrawnAtATieFreeSize`.
  - `VillagersNavGraphTest`: a new Friendship hub-row test (tracker → Lewis's page → Gifts → `villager/Lewis`, back twice); the Coming soon asserts for `friendship` and `friendship/{name}` replaced.
- Goldens (exact, no tolerance; xxxhdpi, faces 192 px, Kent to Gus only, all tie-free): `friendship_{light,dark}.png` 1568 × 2960, `friendship_editor_{light,dark}.png` 1568 × 2960.
- Repeats: `--tests '*.ui.villagers.Friendship*' '*VillagersNavGraphTest' --rerun`, 10 runs one after another: 10 × (31 tests, 0 failures, 0 errors).
- Validate command, after merging `origin/master` (ASV-213, ASV-253, ASV-255): `BUILD SUCCESSFUL in 3m 4s` (1675 unit tests, 0 failed), then "Reference data ok. 830 image names checked, 38 use the placeholder…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date"; exit 0. No `SearchKeystrokePerformanceTest` timing failure this time.

## Follow-ups

- iOS keeps an assistant-bubble clearance under the list's last row (`bubbleClearance`); Android has no assistant bubble yet (Sprint 9).
- iOS re-reads the list on a farm-context change posted from another tab (`FriendshipFarmObserver`); here the Room flows follow the store, so nothing is needed, but no test covers "Next day" while the list is open.
- `docs/design-system/ANDROID.md`'s screenshot list does not name the `friendship*` goldens; that file is not claimed by this ticket.
