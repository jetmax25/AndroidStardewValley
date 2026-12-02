# ASV-336: Move the villager tests onto `RoomTestDb` and the heart event page onto `rememberToggleThenGoBack`

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-335 (`PROCESS.md`; file order only. Sprint 3 is merged; its close-out #153 edits docs only) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.2.2, 9.2.3, 10.3.2, 10.3.3 (= 9.2.2) (deleted from the backlog by the sprint-5 plan). `ui/villagers/**` is free: sprint 3 closed (#153 merged).
**Parity row:** — (test infrastructure; DECISIONS A12, A15)
**iOS reference (at `034ccf35`):** `Packages/EventsFeature/Sources/EventsFeature/` event page: Mark Seen then pop (grep `popViewController`), which A12's helper ports.

## Scope

- 9.2.2: the nine sprint-3 villager tests onto `testing/RoomTestDb.kt` (A15): `test/…/ui/villagers/{HeartEventsScreenTest,ScheduleScreenTest,VillagerDetailScreenTest,VillagerRelationshipCardTest}` (drain Room's thread by hand today) and `{BirthdaysScreenTest:99,VillagerDetailNavTest:95,ChildrenScreenTest:80,VillagerDetailScreenshotTest:122,VillagersNavGraphTest:135}` (close without draining). No test closes the database by hand.
- 9.2.3: `ui/villagers/HeartEventScreen.kt:110-112`: replace the page's own once-per-visit guard with `rememberToggleThenGoBack` (`ui/design/StardewEdits.kt:40`); A12's list of callers gains the heart event page (as iOS pops after Mark Seen).
- `docs/parity/DECISIONS.md`: A15's "Left out on purpose" drops "the sprint-3 villager tests"; A12's caller list ("Only those three S4 screens call the helper") adds the heart event page. `docs/parity/PROCESS.md`: this ticket is the fix of the `RoomTestDb` known-flake row (BACKLOG 9.2.2), so it removes that row.

## Out of scope

- Other villager test gaps (10.3.1, 10.3.4: ASV-350).

## Acceptance criteria

- [ ] `grep -n "close()" app/src/test/java/com/pickledgames/stardewvalleyguide/ui/villagers` finds no hand close of the database; each of the nine files uses the rule.
- [ ] `HeartEventScreenTest`: a quick double tap on Mark Seen writes once and lands on the opener (with a root screen under the opener, so the check can fail).
- [ ] Validate command green; every villager golden unchanged.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the nine tests, `…/ui/villagers/HeartEventScreen.kt`, `docs/parity/DECISIONS.md` (A12 and A15 lines), `docs/parity/PROCESS.md` (the `RoomTestDb` flake row removed). About 300 lines changed.
