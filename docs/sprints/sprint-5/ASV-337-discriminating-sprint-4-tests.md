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

- [ ] Each strengthened test fails when the behaviour it pins is reverted (the close-out names the revert used for each).
- [x] New golden `cc_shopping_collapsed_light` committed.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The quest pop is pinned by a new `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` (a `DestroyableOwner` group entry, the page redrawn by two ticks of the Completed box), and the shell pop test stays as a smoke test with its KDoc corrected. | The shell test cannot force the fading page to redraw under Navigation's timing; the stand-in owner is how `BooksScreenTest`, `RaccoonScreenTest` and `FishPondsScreenTest` already pin the same fix, without timing. |
| The Raccoon box check is a new test with "Show all" saved before the list opens; the old test keeps its Relevant-now filter check and is renamed `…andRelevantNowKeepsRequest1Alone`. | Under Relevant now rows 2–5 are not drawn, so they cannot show whether they would draw a box; "Show all" draws them. |
| The + end: the + button is dimmed at the max (10 for Goby), and both the Increase action and a + tap leave 10 in the store. | Pins both guards: the card's `canIncrement` and the model's `step`. |
| Unknown kind: the bar title shows, and no search field, tracker row or empty note does. | The old check (no empty note) also passed with a full list drawn. |
| Special orders: Island Ingredients (town 1st) and A Curious Substance (town 17th), started in id order with the earlier due day on the later row. | The loader's order then differs from the store's (by id), the start order and the due-day order, so a revert to any of them fails. |
| The note header, the collapsed row and the golden `cc_shopping_collapsed_light` drive `ShoppingListContent` over the real Spring list with its in-season groups dropped. | No real new farm has nothing in season (The Vault is in season all year); this is the list such a farm would get, with real out-of-season lines (44). |
| Added a direct test of `ShoppingListMetric.sprite`'s money branch (`aMoneyLine_drawsTheGoldCoin`, with and without the graph). | Suggested by the ASV-338 review; in this ticket's shopping-list test file. |

## Close-out

Files: `QuestDetailScreenTest`, `RaccoonScreenTest`, `FishPondsScreenTest`, `FarmTodayDataSourceTest`, `ShoppingListScreenTest`, `ShoppingListScreenshotTest`, golden `app/src/test/screenshots/cc_shopping_collapsed_light.png`, `docs/sprints/sprint-4/ASV-261-fish-ponds-screens.md`. No production code. About 270 lines.

New or changed tests, and the revert each one is meant to catch:

| Test | Revert it is meant to fail on |
|---|---|
| `QuestDetailScreenTest.aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` | `rememberQuestsSource` back to the pre-#140 form: remember the owner, then `ViewModelProvider(owner.viewModelStore, …)` on every composition (the redraw reads the destroyed store and throws). |
| `RaccoonScreenTest.afterTheGiantStumpIsTicked_showAll_drawsEveryRequest_andOnlyRequest1HasABox` | `RaccoonCatalog.isToggleable` true for every request (rows 2–5 then read "Not done"). |
| `FishPondsScreenTest.anUnknownKindOrPond_showsTheBarAlone` | `PondListScreen` falling back to a list for an unknown kind (`destination ?: PondDestination.FISH`). |
| `FishPondsScreenTest.theCapacityStopsAtItsPlusEnd` | `canIncrement = index >= 0` in `FishPondScreen` (the + button stays enabled at 10). |
| `FarmTodayDataSourceTest.twoOrdersKeepTheLoadersOrder` | `activeSpecialOrders` iterating the stored due days instead of `specialOrderRows()`. |
| `FarmTodayDataSourceTest.aFailingStoreGivesNoOrders` | `activeSpecialOrders` without its `safely` wrapper (throws on the closed store). |
| `ShoppingListScreenTest.nothingLeftInSeason_showsTheNoteHeader_andTheCollapsedShowRow`, `everyBundleFilled_showsTheOtherNote_andNoShowRow` | The `Note` branch of `shoppingSection` drawing nothing. |
| `ShoppingListScreenTest.aMoneyLine_drawsTheGoldCoin` | The money branch of `ShoppingListMetric.sprite` removed. |

The reverts were not run: a temporary edit of production code in this tests-only ticket was refused by the session's permission check, so the first criterion stays unticked until they are run (see the PR). The table names the reverts to use.

- 9.2.7: the ASV-261 decision row now names `twoConcurrentStepsUpOnOneSourceMoveThreeToSeven` as the only lock test.
- Validate command green: `BUILD SUCCESSFUL in 6m 49s`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
