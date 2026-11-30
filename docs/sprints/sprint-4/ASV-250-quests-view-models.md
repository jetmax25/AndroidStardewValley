# ASV-250: Port the quests list, board list and quest page models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-241, ASV-249 |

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

- [ ] `QuestsListModelTest`: fresh farm: board rows "0 of 18 done" and "0 of 10 done"; ticking a relevant quest writes `quest`; `complete` on an active card removes it from `activeCards` and adds 1 to the board's done count; saved choices only under ids `quests`, `quests.townOrders`, `quests.qiOrders`.
- [ ] `QuestDetailModelTest`: "A Curious Substance" on Summer 1, year 1 shows "Not posted yet on this farm." and no Start; on Fall 2 Start stores due 63 and the active card reads "Town board · 6 days left"; the `any`-mode orders (3 in `SpecialOrders.json`) carry "Any one requirement is enough."; unknown id → null.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/quests/{QuestsListModel,SpecialOrdersListModel,QuestDetailModel}.kt` (new); tests `app/src/test/…/quests/{QuestsListModelTest,QuestDetailModelTest}.kt`. About 500 lines.
