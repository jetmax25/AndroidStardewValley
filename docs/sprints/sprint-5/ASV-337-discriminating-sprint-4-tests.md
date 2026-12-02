# ASV-337: Make the sprint-4 tests discriminate and pin the missing order and empty paths

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | ASV-334 (Community Center screen and its tests; file order only) |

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
- [ ] New golden `cc_shopping_collapsed_light` committed.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the tests above, one golden, `docs/sprints/sprint-4/ASV-261-fish-ponds-screens.md`. About 250 lines.
