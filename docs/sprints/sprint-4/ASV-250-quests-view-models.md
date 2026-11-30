# ASV-250: Port the quests list, board list and quest page models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-241, ASV-249 |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViewModels.swift:21-114` (`QuestsListViewModel`: list id 24, placeholder 25, planks 27-28, board rows 30-37, 73-77, `complete`/`remove` 98-108), 119-202 (`SpecialOrdersListViewModel`: list ids 122-127, placeholders 129-134), 208-359 (`QuestDetailViewModel`: facts 266-293, toggle/start/complete/remove 329-353); tests `QuestsScreenTests.swift` (model parts), `QuestsTodoTests.swift` (to-do parts out of scope).

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/quests/`:

- `QuestsListModel.kt`: list id `quests`, "Search quests", plank "Story quests"; rows; active cards (all boards); board rows "Town special orders" / "Qi special orders" with "<done> of <count> done"; `toggle`, `complete`, `remove`; menu via `trackerMenu` (ASV-241). State as a `StateFlow` re-read on farm/context change.
- `SpecialOrdersListModel.kt` (board): list ids `quests.townOrders` / `quests.qiOrders`, placeholders "Search special orders" / "Search Qi orders", plank = board list name, that board's active cards.
- `QuestDetailModel.kt`: quest or order by id (null when neither table holds it); box (`canToggleDone`), `canStart`, active card, facts (quest: summary, "From: …", "Starts: …"; order: summary, "From: …", board, "Time: …", "Offered: …", "Any one requirement is enough." for `any`, "Not posted yet on this farm." / "Not posted this season."), requirements (hidden while active), reward lines and rows; `start`, `complete`, `remove`, `toggleDone`.

## Out of scope

- "Add to to-do" (`addToTodo`, iOS 234-326): S6 Notes & To-dos; the model exposes no to-do button.

## Acceptance criteria

- [x] `QuestsListModelTest`: fresh farm: board rows "0 of 18 done" and "0 of 10 done"; ticking a relevant quest writes `quest`; `complete` on an active card removes it from `activeCards` and adds 1 to the board's done count; saved choices only under ids `quests`, `quests.townOrders`, `quests.qiOrders`.
- [x] `QuestDetailModelTest`: "A Curious Substance" on Summer 1, year 1 shows "Not posted yet on this farm." and no Start; on Fall 2 Start stores due 63 and the active card reads "Town board · 6 days left"; the `any`-mode orders (3 in `SpecialOrders.json`) carry "Any one requirement is enough."; unknown id → null.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A shared `QuestsSource` (in `QuestsListModel.kt`) feeds all three models: one `QuestsProgress` instance per farm (`shareIn`, replay 1), `catalogs()` for reads, `write {}` for writes under one `Mutex`, each write guarded by a fresh read of that same instance. | iOS builds one `QuestsCatalog` per model and calls `reload()`; the review asked that writes use the progress the model observes and re-read, so a fast double tap cannot re-tick a cleared tick. No new file beyond the ticket's three. |
| After every write a model bumps a read counter that restarts its catalog read (iOS `reload()` after each action). | "Re-read after each write" without waiting for Room's invalidation. |
| `complete` / `remove` write only while a fresh read has the order under way. | iOS only offers them on an active card; the guard makes a second tap on a gone card a no-op (pinned by `aSecondCompleteOnAGoneCardWritesNothing`). |
| `QuestDetailModel.of(id, source, scope)` returns null for an unknown id; the requirement/reward rows use a catalog over the tables and any context (names only). | iOS `init?`; names do not depend on the farm. |
| `QuestDetailState.showsRequirements` = requirements present and no active card. | iOS `QuestsViews.swift:235` hides the Requirements section while the card (which lists them) shows. |
| The words ("From: …", "Starts: …", "Time: …", "Offered: …", the three posting notes, "<done> of <count> done", titles) live as constants in the models' companions. | `QuestsStrings.kt` is outside the Files line; S9 moves all strings to resources (D9). |
| Out-of-ticket edit: `QuestsCatalogTest.kt` — `equalDaysOnOneBoardFallBackToInGameOrder` feeds the orders reversed so only the third sort key orders them; new `everyFarmTypeMapsToItsIosRawValue` pins all 8 `iosFarmType` values. | Asked for by the earlier ASV-249 review (orchestrator dispatch notes). |

## Close-out

- New: `quests/QuestsListModel.kt` (with `QuestsSource`, `QuestsBoardRow`, `QuestsListState`), `quests/SpecialOrdersListModel.kt`, `quests/QuestDetailModel.kt`; tests `QuestsListModelTest` (10), `QuestDetailModelTest` (8).
- iOS `QuestsRelevanceTests.swift:31,35` ("Relevant now shows it") ported at list level: `relevantNowHidesALetterNotYetSentAndShowsItOnceSent`.
- Countdown text only via `SpecialOrderCountdown.text` (through `QuestsCatalog.activeCards` / `orderRows`).
- `TrackerWayOut.apply` is called with named arguments (`apply(menu = menu, clearSearch = …)`), never as a scope function.
- Out of scope, untouched: "Add to to-do" (S6).

Files: `…/quests/{QuestsListModel,SpecialOrdersListModel,QuestDetailModel}.kt` (new); tests `app/src/test/…/quests/{QuestsListModelTest,QuestDetailModelTest}.kt`. About 500 lines.
