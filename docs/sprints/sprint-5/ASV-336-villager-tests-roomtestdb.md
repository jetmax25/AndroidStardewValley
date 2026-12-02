# ASV-336: Move the villager tests onto `RoomTestDb` and the heart event page onto `rememberToggleThenGoBack`

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-335 (`PROCESS.md`; file order only. Sprint 3 is merged; its close-out #153 edits docs only) |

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

- [x] `grep -n "close()" app/src/test/java/com/pickledgames/stardewvalleyguide/ui/villagers` finds no hand close of the database; each of the nine files uses the rule.
- [x] `HeartEventScreenTest`: a quick double tap on Mark Seen writes once and lands on the opener (with a root screen under the opener, so the check can fail).
- [x] Validate command green; every villager golden unchanged.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `HeartEventsTestRoom` (the shared harness in `HeartEventsScreenTest.kt`) now takes the test's `RoomTestDb` and keeps only the art wait and the screen disposal; both Heart Events classes declare the rule. | One harness serves `HeartEventsScreenTest` and `HeartEventScreenTest`; the rule must be a `@get:Rule` on the test class to run outermost (A15). |
| `HeartEventScreenTest.kt` is edited although the Scope's list of nine does not name it. | It uses the shared harness, and the second criterion is its double-tap test (now `root` → `opener` → event). |
| The two shell tests (`VillagerDetailNavTest`, `VillagersNavGraphTest`), whose `FarmStore` used the default `Dispatchers.IO`, now pass `room.io`; the other seven keep `Dispatchers.Unconfined`. | `RoomTestDb`'s KDoc: pass `io` so teardown waits for the store's writes too (a write on `Dispatchers.IO` could outlive the drain). The Unconfined stores write on the caller's thread, so they were kept, leaving those tests' timing unchanged. |
| Each test keeps its own `@After` for the art wait and the screen disposal (renamed `closeScreen`); only the drain and the close moved to the rule. | The art wait guards later screenshot tests (not a database matter), and some tests take the screen away mid-test with the same flag. |
| PROCESS "Known CI flakes" keeps its heading and intro with "None at present" in place of the emptied table. | The section's rule (re-run once on a listed signature) still applies to future rows. |

## Close-out

Done. Evidence:

- `grep -n "close()" app/src/test/java/com/pickledgames/stardewvalleyguide/ui/villagers` prints nothing; all nine Scope files (and `HeartEventScreenTest`) declare `@get:Rule(order = RoomTestDb.ORDER)`.
- `twoQuickTaps_storeOneRow_andLandOnTheOpener` passes; mutation checks (reverted): an unguarded toggle fails it at the write wait (the second tap unticks), and a write-once toggle that still goes back twice fails it at the route check (lands on `root`, not `opener`).
- `testDebugUnitTest --tests 'ui.villagers.*'`: 168 tests, 0 failures. Validate command: `BUILD SUCCESSFUL in 4m 31s`, then `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- No golden changed (no file under `app/src/test/screenshots/` in the diff; `verifyRoborazziDebug` green).

Files as planned: the nine tests, `…/ui/villagers/HeartEventScreen.kt`, `docs/parity/DECISIONS.md` (A12 and A15 lines), `docs/parity/PROCESS.md` (the `RoomTestDb` flake row removed). About 300 lines changed.
