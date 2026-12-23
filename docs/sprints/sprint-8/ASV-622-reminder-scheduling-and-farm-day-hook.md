# ASV-622: Schedule the reminders as notifications and follow the farm day

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-620 (receiver entries and stubs, `ic_reminder`, permissions), ASV-621 (`ReminderPlanner`, `ReminderPreferences`), ASV-600 (the Pro entitlement `StateFlow<Boolean>`) |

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

- [ ] `ReminderRefreshTest` (Room via `RoomTestDb`, Robolectric `ShadowAlarmManager`, fixed zone `America/New_York`) ports: `advancingToFall12BuildsTheAbigailRequestAtTheChosenTime` (alarm 17 Nov 2026 19:00 after 20:00 on the 16th; time 20:01 → tonight), `advancingTheDayTwiceLeavesOneRequestPerCategory` (cart Spring 6→7, gone on Spring 8; one alarm only), `withoutProEveryReminderIsRemovedAndNoneAdded`, `remindersOffOrACategoryOffSchedulesNothingForIt`, `kentIsNeverRemindedOfInYear1`, `aNeverTickedRepeatingToDoWithNoDueDayIsDueTomorrow`, `schedulingWritesNoProgress` (iOS `testSchedulingFiresNoCheckOff`: the tracker rows and farm row are unchanged). Fails if the reminder for tomorrow is not scheduled.
- [ ] `FarmDayHookTest.theHookFiresForADayAdvanceTheBackgroundAndProAndEverySubscriberHearsIt` and `backgroundingReschedules`; a configuration change fires nothing; launch refreshes once (iOS `testLaunchRefreshesTheReminders`).
- [ ] `ReminderReceiversTest`: the alarm receiver posts title/body per request on channel `reminders` and clears the plan; with notifications off posts nothing; reschedule after a simulated reboot re-arms the same content; after delivery it arms nothing; a time-zone change moves the instant and keeps 19:00 local; a plan 25 h old is dropped.
- [ ] No exact alarm: every scheduled alarm in the tests is inexact `allow while idle`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `AlarmManager.setAndAllowWhileIdle`, not WorkManager and not exact alarms. | The player picks a time of day; a delay of minutes is fine (iOS promises no more than the day's evening), so `SCHEDULE_EXACT_ALARM` is not justified; WorkManager's delays drift far further in Doze and ignore zone changes. |
| One alarm and a stored plan for all categories. | All reminders of a plan share iOS's one delivery date. |
| Reboot/update/zone change re-arm the stored plan only. | iOS's pending one-shot requests survive a reboot unchanged and never repeat. |
| Activity-driven hook, no `lifecycle-process`; refresh work in a process scope. | Farm data changes only in the app's own screens; no extra dependency or process observer in the release app. |
| Content packs apply to reminders. | iOS builds reminders from the same Today data as the screen. |
| If Android drops the alarm on force-stop, the next launch reschedules. | Platform behaviour. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
