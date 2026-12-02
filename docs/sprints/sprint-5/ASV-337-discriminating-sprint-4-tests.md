# ASV-337: Make the sprint-4 tests discriminate and pin the missing order and empty paths

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-334 (Community Center screen and its tests; file order only) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.2.4, 9.2.5, 9.2.7 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (tests on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/TodayFeature/Sources/TodayFeature/` special orders section (order); `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/` shopping list (note header, "Show N…" row).

## Scope

- 9.2.4: `test/…/ui/quests/QuestDetailScreenTest.kt:218-239` (popping a group must fail on the pre-fix code); `test/…/ui/extras/RaccoonScreenTest.kt:183-184` ("only Request 1 has a box" must check the others have none); `test/…/ui/extras/FishPondsScreenTest.kt:294` (unknown kind) and the stepper's + end.
- 9.2.5: `test/…/today/FarmTodayDataSourceTest.kt`: special orders across two rows keep their order; a failing store gives no orders; `ShoppingListScreenTest` / `ShoppingListScreenshotTest`: the note header and the collapsed "Show N…" row (test + golden).
- 9.2.7: `docs/sprints/sprint-4/ASV-261-fish-ponds-screens.md`: the record names `twoConcurrentStepsUpOnOneSourceMoveThreeToSeven` as the only lock test (`aDoubleTapActsOnAFreshRead`'s races are idempotent).

## Out of scope

- Production code (a test that finds a bug records it and the orchestrator files a ticket).

## Acceptance criteria

- [x] Each strengthened test fails when the behaviour it pins is reverted (the close-out names the revert used for each). All 8 reverts run by the reviewer, each test failing: mutation table in the [review of #181](https://github.com/jetmax25/AndroidStardewValley/pull/181#issuecomment-7353387068).
- [x] New golden `cc_shopping_collapsed_light` committed.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The quest pop is pinned by a new `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` (a `DestroyableOwner` group entry, the page redrawn by two ticks of the Completed box), and the shell pop test stays as a smoke test with its KDoc corrected. | The shell test cannot force the fading page to redraw under Navigation's timing; the stand-in owner is how `BooksScreenTest`, `RaccoonScreenTest` and `FishPondsScreenTest` already pin the same fix, without timing. |
| The Raccoon box check is a new test with "Show all" saved before the list opens; the old test keeps its Relevant-now filter check and is renamed `…andRelevantNowKeepsRequest1Alone`. | Under Relevant now rows 2–5 are not drawn, so they cannot show whether they would draw a box; "Show all" draws them. |
| The + end: the + button is dimmed at the max (10 for Goby), and both the Increase action and a + tap leave 10 in the store. | Pins the card's `canIncrement`: while it holds, neither the action nor the tap reaches the model. The model's own end is pinned by `FishPondModelsTest.gobyAddsAtThreeStepsThroughItsCapacitiesAndStopsAtTen` (the review removed it and only that test failed). |
| Unknown kind: the bar title shows, and no search field, tracker row or empty note does. | The old check (no empty note) also passed with a full list drawn. |
| Special orders: Island Ingredients (town 1st) and A Curious Substance (town 17th), started in id order with the earlier due day on the later row. | The loader's order then differs from the store's (by id), the start order and the due-day order, so a revert to any of them fails. |
| The note header, the collapsed row and the golden `cc_shopping_collapsed_light` drive `ShoppingListContent` over the real Spring list with its in-season groups dropped. | No real new farm has nothing in season (The Vault is in season all year). `sections()` reads only the two lists, so the screen draws exactly what it would for a farm in that state; the lines are the real Spring list's out-of-season lines. |
| Added a direct test of `ShoppingListMetric.sprite`'s money branch (`aMoneyLine_drawsTheGoldCoin`, with and without the graph). | Suggested by the ASV-338 review; in this ticket's shopping-list test file. |
| The quest test waits on the Completed box as drawn ("Done" / "Not done"), not on the store. | PROCESS screen rules; as the Books, Raccoon and Fish Ponds versions (review of #181). |
| 9.2.7 not applied: the ASV-261 record stands. Its premise (`aDoubleTapActsOnAFreshRead`'s races are idempotent) was tested by removing the pond write lock and found false ([review of #181](https://github.com/jetmax25/AndroidStardewValley/pull/181#issuecomment-7353387068)): the test failed 4 of 4 runs with a UNIQUE `SQLiteConstraintException` from the two concurrent adds. The first commit's edit to the ASV-261 row was undone: the row again says both tests fail without the lock, and now says how each fails. | A lock record must say which tests fail without it (A14); the check disproved the backlog row. |

## Close-out

Files: `QuestDetailScreenTest`, `RaccoonScreenTest`, `FishPondsScreenTest`, `FarmTodayDataSourceTest`, `ShoppingListScreenTest`, `ShoppingListScreenshotTest`, golden `app/src/test/screenshots/cc_shopping_collapsed_light.png`. No production code. `docs/sprints/sprint-4/ASV-261-fish-ponds-screens.md`: its lock row keeps "both fail without the lock" and adds how each fails (see Decisions, 9.2.7). About 270 lines.

New or changed tests, and the revert each one fails on:

| Test | Revert it fails on |
|---|---|
| `QuestDetailScreenTest.aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` | `rememberQuestsSource` back to the pre-#140 form: remember the owner, then `ViewModelProvider(owner.viewModelStore, …)` on every composition. It fails at the read count before the destroy (`expected:<1> but was:<3>`); with that check removed, the redraw after the destroy throws. |
| `RaccoonScreenTest.afterTheGiantStumpIsTicked_showAll_drawsEveryRequest_andOnlyRequest1HasABox` | `RaccoonCatalog.isToggleable` true for every request (rows 2–5 then read "Not done"). |
| `FishPondsScreenTest.anUnknownKindOrPond_showsTheBarAlone` | `PondListScreen` falling back to a list for an unknown kind (`destination ?: PondDestination.FISH`). |
| `FishPondsScreenTest.theCapacityStopsAtItsPlusEnd` | `canIncrement = index >= 0` in `FishPondScreen` (the + button stays enabled at 10). |
| `FarmTodayDataSourceTest.twoOrdersKeepTheLoadersOrder` | `activeSpecialOrders` iterating the stored due days instead of `specialOrderRows()`. |
| `FarmTodayDataSourceTest.aFailingStoreGivesNoOrders` | `activeSpecialOrders` without its `safely` wrapper (throws on the closed store). |
| `ShoppingListScreenTest.nothingLeftInSeason_showsTheNoteHeader_andTheCollapsedShowRow`, `everyBundleFilled_showsTheOtherNote_andNoShowRow` | The `Note` branch of `shoppingSection` drawing nothing. |
| `ShoppingListScreenTest.aMoneyLine_drawsTheGoldCoin` | The money branch of `ShoppingListMetric.sprite` removed. |

The implementer could not run the reverts (the session's permission check refused a temporary production edit in this tests-only ticket). The reviewer ran all 8 in a throwaway worktree, and each test failed; results in the [review of #181](https://github.com/jetmax25/AndroidStardewValley/pull/181#issuecomment-7353387068).

- 9.2.7: premise disproved by test (Decisions); the ASV-261 record says both tests fail without the lock.
- Validate command green: `BUILD SUCCESSFUL in 6m 49s`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
