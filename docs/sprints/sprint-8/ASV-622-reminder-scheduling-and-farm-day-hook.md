# ASV-622: Schedule the reminders as notifications and follow the farm day

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-620 (receiver entries and stubs, `ic_reminder`, permissions), ASV-621 (`ReminderPlanner`, `ReminderPreferences`), ASV-600 (the Pro entitlement `StateFlow<Boolean>`) |

**Parity row:** `docs/parity/MATRIX.md` → Reminders (notifications)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellReminders.swift` (whole file), `AppShellDayHook.swift` (whole file), `AppShellCoordinator.swift` (`// MARK: - Reminders (SVG-416)`: `scheduleReminderRefresh`, `refreshReminders`, `setRemindersEnabled`), `StardewValleyGuide/StardewValleyGuide/AppDelegate.swift:64-67` (shown while the app is open), `SceneDelegate.swift:43-44` (refresh at launch); tests `Packages/AppShell/Tests/AppShellTests/RemindersWiringTests.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

**Scheduler** (`…/reminders/ReminderScheduler.kt`):
- `replace(plan, delivery: LocalDateTime)`: always cancels the pending alarm and deletes the stored plan first; with a non-empty plan, stores `noBackupFilesDir/reminders/plan.json` (delivery as `yyyy-MM-ddTHH:mm`, the requests) and sets **one** `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, …)` alarm (immutable `PendingIntent` to `ReminderAlarmReceiver`) at that local time in the current zone. Never an exact alarm, never `repeat`.
- `rearm()`: re-sets the alarm from the stored plan; no plan, nothing. A delivery more than 24 h in the past: delete the plan; less: fire at once.

**Receivers** (fill ASV-620's stubs):
- `ReminderAlarmReceiver`: posts one notification per request (tag = `reminder.<category>`, id 0, title, body, small icon `ic_reminder`, auto-cancel) on channel id `reminders`, name "Reminders", default importance (created before posting and by the scheduler), then deletes the plan. Without `POST_NOTIFICATIONS` (API 33+) or with notifications off, posts nothing and deletes the plan. The content intent is `ACTION_VIEW stardewguide://today`, `setPackage(packageName)`, `FLAG_ACTIVITY_NEW_TASK or CLEAR_TOP or SINGLE_TOP`.
- `ReminderRescheduleReceiver`: on boot, package replaced, time-zone change and time set, calls `rearm()`. It never recomputes the plan (so a delivered reminder is never scheduled again by a reboot).

**Refresh** (`…/reminders/ReminderRefresher.kt`): settings off or not Pro → `replace(empty)` without reading the database. Otherwise: a `GuideData(AssetGuideDataSource(assets))` of its own with the current farm's packs applied (`ui/shell/ContentPackApplier.applyCurrent()`), `loadTodayDay(store, guideData, farmDate.adding(1), viewedPlayer)` (`ui/today/TodayRoute.kt`), snapshot at `TodayAggregator.EARLIEST_TIME`, `ReminderPlanner.plan`, `deliveryTime(now)`, `replace`. Writes no farm or progress data. `now` and zone are injected.

**The farm day hook** (`…/day/FarmDayHook.kt`, one per process; widgets subscribe in ASV-624):
- reasons `LAUNCHED`, `FARM_CHANGED`, `BACKGROUNDED`, `PRO_CHANGED`, `WIDGET_ADDED`; `subscribe`, `fire`.
- Work runs in a process-wide scope off the main thread, one refresh at a time; one queued behind a newer one is skipped (iOS `reminderGeneration`).
- `…/day/FarmDayFollow.kt`: `FarmDayFollow.start(activityScope, store, coop, isPro, context)` collects `store.currentFarm()` (first = `LAUNCHED`, each later distinct value = `FARM_CHANGED`: day advance, date edit, switch), the farm's viewed player (`FARM_CHANGED`) and `isPro` (`drop(1)`, `PRO_CHANGED`); `FarmDayFollow.stopped(isChangingConfigurations)` fires `BACKGROUNDED` when false. The hook and its subscribers are built once per **process**; `LAUNCHED` fires once per process, never again on a rotation.
- Debug `ShellActivity` calls `start` in `onCreate` (after the store and co-op service exist) and `stopped` in `onStop`, through a companion test seam. A release activity (Sprint 9) makes the same two calls.
- When reminders are off the subscriber only cancels (no database read), so existing shell tests open nothing new.

**Files:** new `…/reminders/{ReminderScheduler,ReminderRefresher}.kt`, `…/day/{FarmDayHook,FarmDayFollow}.kt`; edited `…/reminders/{ReminderAlarmReceiver,ReminderRescheduleReceiver}.kt`, `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`; tests `test/…/reminders/{ReminderSchedulerTest,ReminderRefreshTest,ReminderReceiversTest}.kt`, `test/…/day/FarmDayHookTest.kt`. About 650 lines.

## Out of scope

- The settings screen and the permission dialog (ASV-623). Widgets (ASV-624). Routing the tap inside the shell (ASV-625). Goal reminders (no such category on iOS).

## Acceptance criteria

- [x] `ReminderRefreshTest` (Room via `RoomTestDb`, Robolectric `ShadowAlarmManager`, fixed zone `America/New_York`) ports: `advancingToFall12BuildsTheAbigailRequestAtTheChosenTime` (alarm 17 Nov 2026 19:00 after 20:00 on the 16th; time 20:01 → tonight), `advancingTheDayTwiceLeavesOneRequestPerCategory` (cart Spring 6→7, gone on Spring 8; one alarm only), `withoutProEveryReminderIsRemovedAndNoneAdded`, `remindersOffOrACategoryOffSchedulesNothingForIt`, `kentIsNeverRemindedOfInYear1`, `aNeverTickedRepeatingToDoWithNoDueDayIsDueTomorrow`, `schedulingWritesNoProgress` (iOS `testSchedulingFiresNoCheckOff`: the tracker rows and farm row are unchanged). Fails if the reminder for tomorrow is not scheduled.
- [x] `FarmDayHookTest.theHookFiresForADayAdvanceTheBackgroundAndProAndEverySubscriberHearsIt` and `backgroundingReschedules`; a configuration change fires nothing; launch refreshes once (iOS `testLaunchRefreshesTheReminders`).
- [x] `ReminderReceiversTest`: the alarm receiver posts title/body per request on channel `reminders` and clears the plan; with notifications off posts nothing; reschedule after a simulated reboot re-arms the same content; after delivery it arms nothing; a time-zone change moves the instant and keeps 19:00 local; a plan 25 h old is dropped.
- [x] No exact alarm: every scheduled alarm in the tests is inexact `allow while idle`. (Review ruling: from API 31; API 29–30 use exact, tested by `belowApi31TheAlarmIsExactAndFromItInexact`.)
- [x] Validate command green (`.claude/sprint-config.json`). (CI run 51435677977, ticked by ASV-623.)

## Decisions taken by agents

| Decision | Why |
|---|---|
| `AlarmManager.setAndAllowWhileIdle`, not WorkManager and not exact alarms (API 31 and later; see the row on API 29–30). | The player picks a time of day; a delay of an hour or so (up to 1 h on Android 12–15, longer in Doze) is accepted (iOS promises no more than the day's evening), so `SCHEDULE_EXACT_ALARM` is not justified; WorkManager's delays drift far further in Doze and ignore zone changes. |
| One alarm and a stored plan for all categories. | All reminders of a plan share iOS's one delivery date. |
| Reboot/update/zone change re-arm the stored plan only. | iOS's pending one-shot requests survive a reboot unchanged and never repeat. |
| Activity-driven hook, no `lifecycle-process`; refresh work in a process scope. | Farm data changes only in the app's own screens; no extra dependency or process observer in the release app. |
| Content packs apply to reminders. | iOS builds reminders from the same Today data as the screen. |
| If Android drops the alarm on force-stop, the next launch reschedules. | Platform behaviour. |
| In the hour the clocks repeat, the alarm takes the second occurrence when the first has passed; a delivery already past is set for now, never earlier. | `atZone` alone gives the first occurrence, which would fire at once. A skipped spring time moves forward by the gap. |
| The alarm receiver leaves a plan that is not yet due (its local time's first occurrence, or the second when the stored plan means that one). | A broadcast already on its way when the plan was replaced, or set in a zone east of the current one, would post tomorrow's plan early and delete it. |
| An unreadable stored plan is deleted. | It can never be posted. |
| Review ruling: below API 31 the alarm is `setExactAndAllowWhileIdle`; from 31 it stays `setAndAllowWhileIdle`, with no exact-alarm permission in the manifest. This replaces the ban on exact alarms for API 29–30 only. | Exact alarms need no permission there, and Android 10 may otherwise deliver many hours late. |
| A refresh (Pro, reminders on) posts a due, unposted plan before replacing it; off or not Pro drops it. | The alarm may be late; replacing the plan would lose today's reminder, which iOS never does. |
| The stored plan records whether its time means the second of a repeated hour. | So a plan set after the first 01:30 is not "due" (and posted twice) before the second. |
| `deliver` applies the same 24 h staleness rule as `rearm`, and arms a plan that is not yet due again. | One rule; no plan is left without an alarm. |
| The refresher has its own `CoopPlayers` on a process scope; `ReminderRefresher.create(context, store)`. | The process-wide follow must not keep the first activity (A22). |
| Refreshes are serialized by one process lock and read the settings inside it. | ASV-623's screen can refresh while a hook run is in flight; old settings must not re-arm after "off". |
| Notifications use `BigTextStyle`. | Long bodies show whole. |
| Files outside Scope: `test/…/testing/RoomTestDb.kt`. | The refresh lock joins `processLocks`. |
| What the follow last saw (farm, viewed player, Pro) is kept per process, so a re-created activity fires only for a real change; Pro is compared with the last value, not `drop(1)`. | Gives "launch once, rotation nothing", and a purchase made while no activity collected is not lost. |
| Files outside Scope: `test/…/reminders/ReminderPlannerTest.kt`. | Carried from the ASV-621 review: a to-do both due and overdue is left out; the first loved gift is named. |
| Files outside Scope: `…/backup/StardewBackupAgent.kt`, `test/…/backup/RestoreDatabaseFilesTest.kt`. | Carried from the ASV-620 review: `onRestoreFile` deletes a restored preferences file's `.bak`, with a test; the "Nothing has it open" comment is softened. |
| Files outside Scope: `app/src/testDebug/…/ui/shell/ShellFarmDayTest.kt`. | The only test of `ShellActivity`'s two calls through the companion seam. |

## Close-out

Run locally (23 December 2026, after merging `origin/master` with ASV-620):

- `testDebugUnitTest` for `reminders`, `day`, `backup`, the shell classes, plus `lintDebug`: `BUILD SUCCESSFUL`, 121 tests, 0 failures; lint: no new error.
- `assembleDebug`: passed (an earlier run of the same tree; that run then lost its daemon to a JDK 21.0.2 aarch64 crash, `assembler_aarch64.hpp:264 Field too big for insn`, during lint; the lint rerun passed).
- `assembleRelease` (carried from the ASV-620 review): `BUILD SUCCESSFUL in 5m 43s`.
- `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`: pass.
- The full validate command was not run locally (loaded machine); CI runs it.

Tests added: `ReminderSchedulerTest` (9), `ReminderRefreshTest` (8), `ReminderReceiversTest` (8), `FarmDayHookTest` (5), `ShellFarmDayTest` (1), two cases in `ReminderPlannerTest`, one in `RestoreDatabaseFilesTest`.

Each new test was seen to fail on a deliberate break (three runs, all restored):

- Scheduler: later-offset and never-past handling removed; the not-yet-due guard removed; stale limit 48 h; gift dropped from the stored facts; unreadable plan kept; offset always the later one, a minute added; alarm not cancelled; plan kept after delivery; `rearm` not arming.
- Receivers: permission check removed; `TIMEZONE_CHANGED` dropped; notification id changed; the action filter removed.
- Refresher and planner: Pro check removed; tomorrow replaced by today; a progress write added; overdue to-dos kept, or none due; last loved gift; category filter off.
- Hook and follow: no skip of an overtaken run; the follow rebuilt on each start; `isChangingConfigurations` ignored; no Pro or player-switch firing; `ShellActivity` not calling `stopped`.
- `StardewBackupAgent`: the `.bak` not deleted.

Review round 1 (items 1–9 of the review): after merging `origin/master`, `testDebugUnitTest` for `reminders`, `day`, `backup`, `testing` (`RoomTestDbTest`, `ProcessLockCoverageTest`) and the shell classes: 156 tests, 0 failures; `assembleDebug lintDebug` and the four Python checks pass. 12 new tests (`ReminderRefreshTest` +5, `ReminderSchedulerTest` +5, `FarmDayHookTest` +1) and the `BigTextStyle` assertion were each seen to fail on a deliberate break: the due delivery removed; "off" delivering; a lock per call; the created refresher not Pro, and with no co-op service; the activity's co-op service kept; the API threshold moved; no re-arm; no staleness check; recipe not stored; second occurrence ignored; no `BigTextStyle`.

CI on `2a96f412` failed one test (`FarmDayHookTest.theHookFires…`): it fired the next event while its second subscriber was still waiting for the last, which the hook then skipped as designed. The test now waits for both subscribers, and `backgroundingReschedules` waits for the reminder run's cancel; both were seen to fail with their firing removed, and the class passed three runs in a row.

Left: nothing posts to a real device in this ticket's tests; the sprint exit demo (step 7) covers delivery.
