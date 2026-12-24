# ASV-610: Port the goal planner engine and the goal store

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#382) | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Goal planner

**iOS reference (at `034ccf35`):**
- `Packages/GoalPlannerFeature/Sources/GoalPlannerFeature/GoalModels.swift` (all 206 lines): `GoalKind` (8-33: raw values, titles, deadline defaults), `GoalDeadline` (35-52), `Goal`, `GoalRequirement` (70-109), `GoalMilestone` (111-126), `SeasonBucket`, `AtRiskRequirement`, `GoalPlan`, `GoalText` (183-206).
- `.../GoalPlanner.swift` (86 lines): `plan` 23-63, `todayItems` 65-68, `window` 70-76, `reason` 82-86. `.../GoalDataSource.swift` (32 lines).
- `Packages/FarmStorage/Sources/FarmStorage/Goals.swift` (148 lines): `GoalStore` 42-148.
- Tests: `Packages/GoalPlannerFeature/Tests/GoalPlannerFeatureTests/GoalPlannerTests.swift`, `Packages/FarmStorage/Tests/FarmStorageTests/GoalStoreTests.swift`, `StardewValleyGuide/StardewValleyGuideTests/GoalStoreTests.swift`.

## Scope

In `…/goals/` (`…` = `app/src/main/java/com/pickledgames/stardewvalleyguide`):

- **Models** as iOS. `GoalKind` raw values are persisted: `communityCenter`, `perfection`, `walnutRoom`; titles "Community Center", "Perfection", "Qi's Walnut Room". Only `communityCenter` has a default deadline: Winter 28, Year 1 (`takesDeadline`). `GoalDeadline(season, year)` clamps year to ≥ 1; its day is always 28; text "{Season} 28, Year {y}".
- **Planner** (pure, no I/O): `plan(goal, today: FarmDate, requirements, milestones)` and `todayItems(plan, date)`, rule for rule as `GoalPlanner.swift`. Window: the seasons from today's through the deadline's, inclusive; no deadline = 4 seasons from today; passed deadline = empty. Per requirement, in this order: complete → dropped; `lockedReason` → Locked; no seasons → No known source; first window slot whose season it has → that bucket; else At risk. Empty buckets are omitted and source order is kept. `todayItems` = the bucket of the date's season and year. No weekday rule.
- **Texts** (`GoalText`): "Spring", "Spring and Summer", "Spring, Summer and Fall"; "Only in {seasons}; deadline is {deadline}."; "The deadline, {deadline}, has passed."; "Only in {seasons}." (no deadline). `GoalRequirement.groupText` = "{group} · {groupNote}" or `group`.
- **`GoalStore(store: FarmStore, farmId)`**, iOS bytes: domain `goal` (already shared, `farm/ProgressScope.kt`). One entity per goal, id = upper-case UUID, text = JSON with sorted keys `created` (ISO-8601, whole seconds, UTC), `kind`, `targetSeason` (`spring`/`summer`/`fall`/`winter`), `targetYear`; absent values are omitted. The id `index` holds the JSON array of ids, oldest first (`notes/TrackerDomainIndex`). Write through `IosJsonObject.write` / `IosJson.quote` (no new escaper). Rules: a blank kind adds nothing; `add` for an existing kind returns it; a deadline needs both season and year ≥ 1; `update` changes only the deadline; `remove` writes the index first, then clears the text. Never a completion flag. An unknown kind or undecodable text is skipped by readers and never deleted.
- One lock per farm (`GoalStore.lockFor(farmId)`, as `TodoStore.lockFor`), added to `RoomTestDb.processLocks`.

## Out of scope

- Requirements and milestones from the trackers, check-offs, screens (ASV-611, ASV-612, ASV-613).

**Files:** new `…/goals/GoalModels.kt`, `…/goals/GoalPlanner.kt`, `…/goals/GoalStore.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/goals/{GoalPlannerTest,GoalStoreTest}.kt`; edit `app/src/test/java/com/pickledgames/stardewvalleyguide/testing/RoomTestDb.kt` (one lock line).

## Acceptance criteria

- [x] `GoalPlannerTest` ports all 15 cases of `GoalPlannerTests.swift`, same names without the `test` prefix, same expected values (including `aSpringOnlyCropOnFall1IsAtRiskNamingSpring`, which fails if the window rule breaks).
- [x] `GoalStoreTest` ports every case of both iOS `GoalStoreTests` files (package and app: persist per farm across a reopen; deleting a farm deletes only its goal rows) and `storesIosBytes` pins the exact text of one goal and of `index`.
- [x] `GoalStoreTest.twoThreadsAddingDifferentKinds_keepBothIds` on real threads fails without the lock.
- [x] `./gradlew testDebugUnitTest --tests '*goals*'` green; each iOS case not ported is listed in Close-out with the reason.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| New package `goals/`. | No existing Android package owns it. |
| Save import writes no goals. | iOS goals are app data, not save data. |
| `GoalStore` readers skip a goal of an unknown kind, and `add` of an unknown kind adds nothing (null). The row and its index entry stay. iOS's `GoalStore` lists unknown kinds and its host skips them (`storedGoals()`, `AppShellGoalPlanner.swift:35-36`). | The ticket's rule "skipped by readers and never deleted"; no caller adds a kind outside `GoalKind`. |
| `GoalStore` has its own ISO-8601 read pattern, the same as `NotesStore`'s private one. | `NotesStore.kt` is not in this ticket's Files line. |
| `GoalDataSource.swift` is not ported; `plan` takes the date, requirements and milestones. | The ticket's signature; ASV-611 builds the reader. |

## Close-out

- Tests: `GoalPlannerTest` 15, `GoalStoreTest` 11 (FarmStorage's 7, the app's 2, plus `anUnknownKindIsSkippedAndKept` and `twoThreadsAddingDifferentKinds_keepBothIds`). `testAGoalIsStoredAsJSONWithAnIndex` is ported as `storesIosBytes`.
- iOS cases not ported: none.
- Validate: CI run 51366257872 passed on `0e2a68be`. The local full run hit the unit-test task timeout on a loaded machine; `assembleDebug`, the `goals`, `notes` and `testing` tests, `lintDebug` and the four Python checks passed locally.
- Commit: `dffedc15`.
- Proven to fail (broken on purpose, then restored): `add` without the lock → `twoThreadsAddingDifferentKinds_keepBothIds`; the window ignoring the deadline → `aSpringOnlyCropOnFall1IsAtRiskNamingSpring` (and two more deadline cases); `targetSeason` written as the enum name → `storesIosBytes`.
- Follow-ups: the two ISO-8601 date helpers (`NotesStore`, `GoalStore`) could be one.
