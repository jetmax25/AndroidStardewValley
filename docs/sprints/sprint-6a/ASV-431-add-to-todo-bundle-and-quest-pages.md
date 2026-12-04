# ASV-431: Add "Add to to-do" to the bundle and quest pages

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-426, ASV-443, ASV-444 (lane CK4 order: `BundleScreen.kt`, the sprint-4 tests) |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos ("Add to to-do" deferred on every S4 screen: iOS has it on the bundle and quest pages only, README decision 12)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:47-112` (a footer button, identifier `bundle_add_to_todo` :49; link `bundle:<bundle name>`, title the bundle name; hidden when the host gives no link or the bundle is complete :98; `addToTodo` :104), `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViewModels.swift:234-326` (`addToTodoTitle` :235; link `quest:<id>` :247, :295; `todoDueDay` :300-301 = the active card's `dueDay − 1`; `reloadTodo` :307-317: hidden once done, shown only when doable — a quest whose box shows, an order under way with a day left, or one that can be started), `QuestsViews.swift:227-229`; `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1372-1379` (`todoLink(entityId:)`), used for quests and bundles; tests `CommunityCenterFeatureTests/CommunityCenterTodoTests.swift` (`testATapAddsATodoTitledWithTheBundleThenReadsAddedAndAddsNoSecond`, `testAReopenedBundleReadsAdded`, `testNoHostLinkShowsNoButton`, `testACompleteBundleShowsNoButton`, `testTickingTheBundleCompleteHidesTheButton`), `QuestsFeatureTests/QuestsTodoTests.swift` (`testAnActiveOrdersTodoIsDueOnItsLastDay`, `testAnOrderTheBoardCouldPostAddsATodoWithNoDate`, `testAStoryQuestAddsATodoWithNoDate`, `testAnOrderNotPostedYetHasNoButton`, `testAnExpiredOrderHasNoButton`, `testADoneQuestOrOrderHasNoButton`, `testAQuestWhoseLetterHasNotComeHasNoButton`, `testNoHostLinkHasNoButton`), `QuestsScreenTests.swift` (`testTheRenderedPageDrawsAddToTodoWhichActs`), `AppShellTests/TodoLinkWiringTests.swift` (`testABundlesAddToTodoAddsOneTodoTitledWithTheBundleAndReadsAdded`, `testAnActiveSpecialOrdersTodoIsDueOnItsLastDay`, `testAStoryQuestsTodoHasNoDueDay`).

## Scope

- `ui/checklists/communitycenter/BundleScreen.kt` (`BundleContent`'s footer, `item(key = "cc.bundle.footer")`): the "Add to to-do" / "Added" button for an incomplete bundle, linked `bundle:<bundle name>`; it hides as soon as the bundle completes. State from `TodoLink` (ASV-426), re-read with the bundle's progress.
- `quests/QuestDetailModel.kt` and `ui/quests/QuestDetailScreen.kt`: the button with iOS's doable rule and `todoDueDay`, linked `quest:<id>`; the KDoc deferral notes at `QuestDetailModel.kt:33-34` and `quests/QuestsListModel.kt:36` ("Add to to-do … is S6's") are replaced by a pointer to this ticket.
- Taps through `launchEdit`; the store's lock and dedupe decide (no decision from the drawn title). The pages stay open (A12).

## Out of scope

- Any other checklist screen (iOS has none, README decision 12). The co-op switcher (ASV-412, after this in lane CK4).

**Files:** `ui/checklists/communitycenter/BundleScreen.kt`, `quests/QuestDetailModel.kt`, `ui/quests/QuestDetailScreen.kt`, `quests/QuestsListModel.kt` (KDoc only); tests `test/…/ui/checklists/communitycenter/BundleTodoTest.kt` (new), `test/…/quests/QuestDetailModelTest.kt`, `test/…/ui/quests/QuestDetailScreenTest.kt` (added cases), the `cc_bundle_*` and quest-page goldens that gain the button (re-recorded, listed in the PR). About 450 lines.

## Acceptance criteria

- [x] `BundleTodoTest` (`RoomTestDb`) ports the five `CommunityCenterTodoTests` above by name and `testABundlesAddToTodoAddsOneTodoTitledWithTheBundleAndReadsAdded` (Spring Crops: one `todo` linked `bundle:Spring Crops`, titled with the bundle name as the screen shows it). Shipped data: "Spring Crops Bundle", linked `bundle:Spring Crops Bundle` (see Decisions).
- [x] `QuestDetailModelTest` ports the eight `QuestsTodoTests` by name; `QuestDetailScreenTest` ports `testTheRenderedPageDrawsAddToTodoWhichActs`, `testAnActiveSpecialOrdersTodoIsDueOnItsLastDay` and `testAStoryQuestsTodoHasNoDueDay`.
- [x] Re-recorded goldens listed in the PR; no other golden changes.
- [x] Validate command green. (Locally: `testDebugUnitTest verifyRoborazziDebug lintDebug` with a 4 GB heap; the rest runs on CI.)

## Decisions taken by agents

| Decision | Why |
|---|---|
| The bundle link uses the bundle's name as the bundle page holds it (iOS `bundle.name`); the implementer pins the exact string against iOS `todoEntityID` and records it. | Persisted text: LANES rule 10. |
| Pinned: `bundle:<CcBundle.name>`, the `Bundles.json` row name the bar shows, e.g. `bundle:Spring Crops Bundle` (`BundleScreenMetric.todoEntityId`). The AC's "Spring Crops" is iOS's stub fixture; iOS's own wiring test (`TodoLinkWiringTests`) stores `bundle:Spring Crops Bundle` from the shipped data, and `BundleTodoTest` pins that. | iOS `todoEntityID` = `"bundle:\(bundle.name)"`; the farm's bundles carry the `Bundles.json` names on both apps. |
| The quest link is `QuestsSearchProvider.ID_PREFIX + id` (`quest:<id>`). | iOS `QuestsSearchProvider.idPrefix + id`. |
| Both pages take the item page's `ItemDetailViewModel.currentFarmTodoLink(farmStore, entityId)` (ASV-430) for their link, rather than a second copy. | One per-farm-id `TodoStore` keyed on `currentFarm().map { id }.distinctUntilChanged()` (A14), already shipped; moving it to `notes/` would touch files outside this ticket. The quest model takes a `Flow<TodoLink?>` (default none), so `quests/` does not depend on `itemdetail/`. |
| With no farm the button is hidden on both pages. | As ASV-430: to-dos live per farm id; iOS's "no host link" case. |
| "Add to to-do" on the bundle page sits centred at its own width under the rows and the pick note, `StardewSpace.l` round; on the quest page it is full width after Start / the order card, as Start. | iOS `installTodoFooter` (a table footer, centred) and `QuestsViews.swift:227-229` (`QuestsButton` after Start). iOS's `pairedWithTodo` is the item page's only. |
| The quest add decides "doable" and the due day from a fresh read of the farm's progress and date, not the drawn state; the bundle add is offered only while the drawn bundle is incomplete (its button exists only then). Every tap reaches `TodoStore.add`, which dedupes under its lock. | LANES rule 2; iOS guards `addToTodoTitle != nil`. |
| "Added" is re-read on every link emission (farm switch, any to-do change), every progress/date read and after each add; the bundle page keeps the last read while a re-read runs, so the button does not blink. | ASV-430's pattern; iOS `reloadTodo` / `retitleTodo`. |

## Close-out

Files: `…/ui/checklists/communitycenter/BundleScreen.kt`, `…/quests/QuestDetailModel.kt`, `…/ui/quests/QuestDetailScreen.kt`, `…/quests/QuestsListModel.kt` (KDoc: the S6 deferral note now points at `QuestDetailModel`, ASV-431; `QuestDetailModel`'s own note replaced by the feature); tests `test/…/ui/checklists/communitycenter/BundleTodoTest.kt` (new), `test/…/quests/QuestDetailModelTest.kt`, `test/…/ui/quests/QuestDetailScreenTest.kt`. No out-of-ticket edits.

Goldens re-recorded (each gains "Add to to-do"): `cc_bundle_light`, `cc_bundle_dark`, `cc_bundle_remixed_pick_note_light`, `quest_detail_active_light`. Unchanged: `quest_detail_light`, `quest_detail_dark` ("A Dark Reagent" on Spring 1: its letter has not come, so not doable, no button).

Tests:
- `BundleTodoTest` (6, `RoomTestDb`, the page's `FarmStore` on `Dispatchers.IO`, LANES rule 2): the five `CommunityCenterTodoTests` by name plus `testABundlesAddToTodoAddsOneTodoTitledWithTheBundleAndReadsAdded` (through the shell route; reopened, reads "Added"). Two taps in one frame store one to-do.
- `QuestDetailModelTest` (+8): the eight `QuestsTodoTests` by name, over a recording link as iOS's fake. iOS's fixtures map to the shipped tables: `F.curious` = `a-curious-substance` (Fall 8 start, due day 70, to-do due 69); `F.omelet` (done order) = `a-curious-substance` ticked; `summer-letter` (letter not come) = `a-dark-reagent` on Spring 1.
- `QuestDetailScreenTest` (+3, shell wiring, IO store): `testTheRenderedPageDrawsAddToTodoWhichActs`, `testAnActiveSpecialOrdersTodoIsDueOnItsLastDay` (stored `dueDay` 69), `testAStoryQuestsTodoHasNoDueDay` (`getting-started`). The `doneState` helper is unchanged (null-safe).
- Lock check: with `TodoStore`'s lock removed (`private val writes: Mutex get() = Mutex()`), the five two-tap tests failed on the duplicate check (two to-dos stored); restored, they pass.
- Every add is waited on until the to-do lock is free and the to-do is stored, and every `runBlocking` is under `withTimeout`, so no add outlives its test holding farm 1's lock (PR #227 review). Run in one JVM with `ItemDetailScreenTest` (`NotesScreenTest` is not on master yet).
