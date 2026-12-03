# ASV-431: Add "Add to to-do" to the bundle and quest pages

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-426, ASV-443, ASV-444 (lane CK4 order: `BundleScreen.kt`, the sprint-4 tests) |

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

- [ ] `BundleTodoTest` (`RoomTestDb`) ports the five `CommunityCenterTodoTests` above by name and `testABundlesAddToTodoAddsOneTodoTitledWithTheBundleAndReadsAdded` (Spring Crops: one `todo` linked `bundle:Spring Crops`, titled with the bundle name as the screen shows it).
- [ ] `QuestDetailModelTest` ports the eight `QuestsTodoTests` by name; `QuestDetailScreenTest` ports `testTheRenderedPageDrawsAddToTodoWhichActs`, `testAnActiveSpecialOrdersTodoIsDueOnItsLastDay` and `testAStoryQuestsTodoHasNoDueDay`.
- [ ] Re-recorded goldens listed in the PR; no other golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The bundle link uses the bundle's name as the bundle page holds it (iOS `bundle.name`); the implementer pins the exact string against iOS `todoEntityID` and records it. | Persisted text: LANES rule 10. |

## Close-out

(Implementer fills.)
