# ASV-623: Build the Pro settings screen with the Reminders rows and the notification permission

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#401) | ui | ASV-622 (`ReminderRefresher`, `FarmDayHook`), ASV-621 (`ReminderPreferences`), ASV-600 (Pro entitlement `StateFlow<Boolean>`), ASV-602 (`ShellNavigator.openPro()`) |

**Parity row:** `docs/parity/MATRIX.md` → Reminders (notifications)
**iOS reference (at `034ccf35`):** `Packages/MoreFeature/Sources/MoreFeature/ProSettingsView.swift` (whole file; the iCloud section is not ported), `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` (`setRemindersEnabled`, `reminderRows`, `makeProSettingsScreen`); tests `Packages/MoreFeature/Tests/MoreFeatureTests/ProSettingsViewTests.swift`, `Packages/AppShell/Tests/AppShellTests/RemindersWiringTests.swift` (permission and settings cases).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/reminders/ProSettingsModel.kt` and `…/ui/reminders/ProSettingsScreen.kt` (Compose shell only, D11): bar "Pro settings"; plank "Reminders"; `StardewProGate(isPro, "Reminders", onShowPaywall)` (`ui/design/StardewProGate.kt:182`) around:
  - switch row "Reminders" (`StardewSwitch`);
  - the note "Notifications are off: allow them in Settings" after a refused permission;
  - when on: a card "Time: 7:00 PM" (device's short time format) with a −/+ stepper named "Reminder time", step 15 minutes, wrapping past midnight (23:45 + 15 → 0:00; 0:00 − 15 → 23:45), then five switches "Birthdays", "Festivals", "Traveling Cart", "Queen of Sauce", "To-dos due".
- Every write saves through `ReminderPreferences` and runs the refresher. `isPro` is collected live (a purchase unlocks the open screen).
- Permission: asked **only** when the switch is turned on. API 33+: `rememberLauncherForActivityResult(RequestPermission)` for `POST_NOTIFICATIONS`. Below 33, or already granted: allowed iff `NotificationManagerCompat.areNotificationsEnabled()` and the `reminders` channel is not blocked. Refused: the switch stays off, `reminders.enabled` false, the note shows. A refresh never asks.
- On open and resume, a stored `enabled = true` without permission (restored backup, revoked in Settings) shows the switch on with the same note; the stored value is not changed.
- Entry: `ui/more/MoreRoutes.kt` passes `proSettings` to `MoreModel` (today `null`) and registers `tab/<key>/proSettings` beside `more` in `moreDestinations`; More then lists "Pro" → "Pro settings" (`MoreModel.kt` already has the section and words). "Unlock Pro" calls `ShellNavigator.openPro()`.

**Files:** new `…/reminders/ProSettingsModel.kt`, `…/ui/reminders/ProSettingsScreen.kt`; edited `…/ui/more/MoreRoutes.kt` (also edited by the privacy-options ticket of the ads group: never in parallel); tests `test/…/ui/reminders/{ProSettingsScreenTest,ProSettingsScreenshotTest,ProSettingsRouteTest}.kt`; goldens `app/src/test/screenshots/pro_settings_{locked,on}_{light,dark}.png`; existing More tests that assert no Pro section on the shell route (edit and name in the PR). About 450 lines.

## Out of scope

- iOS's "iCloud sync" section (replaced by Auto Backup, D5; no row). The Pro offer page and purchase. Release screens (D11).

## Acceptance criteria

- [x] `ProSettingsScreenTest` ports: `moreListsAProSectionWhoseRowPushesTheScreen` (with the shell's hook), `theScreenIsTitledProSettings`, `proFollowsTheEntitlementWithoutANewScreen`, `turningRemindersOnAsksAndADeclineLeavesThemOffWithTheNote`, `categoryAndTimeWritesGoToTheStore` (wrap both ways), `withoutProTheRemindersAreLockedAndUnlockProOpensThePaywall`, `withProAndRemindersOnTheScreenHoldsTheToggleTheTimeAndOneRowPerCategory` (each target ≥ 48 dp), `withRemindersOffTheCategoryRowsWait`, `permissionIsAskedOnlyWhenRemindersAreTurnedOn` (turning off and refreshes ask nothing), `theRowsWriteTheRemindersKeys`.
- [x] Not ported, recorded: `testTurningICloudSyncOnWritesTheHostAndNothingElse`, `testTheICloudRowIsInsideProGateViewAndSaysRestartToApply`, `testProSettingsICloudRowReadsAndWritesTheSyncSetting` (no iCloud).
- [x] A test on API 32 (`@Config(sdk=…)` only if that Robolectric jar is added; otherwise the permission check is injected and tested both ways) shows no dialog is launched below 33.
- [x] `ProSettingsRouteTest`: Explore → More → "Pro settings" makes `ShellNavigator.currentRoute()` `tab/Explore/proSettings`, and one other tab.
- [x] Goldens committed.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51464877202 passed on `1b83c837`, the head merged as #401 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Screen is reached from More only, as on iOS. | Parity. |
| Restored-but-not-permitted keeps the stored "on". | Allowing notifications in system Settings then works without re-toggling. |
| The note shows while notifications are not allowed and the reminders are saved on or the player was just refused; it goes on resume once they are allowed. | The note must not say "off" after the player turned them on in Settings. |
| The API 32 case is an injected SDK level (`SystemNotificationAccess(context, sdk)`). | Only the SDK 35 Robolectric jar is on the build. |
| Screen refreshes run on `ReminderRefreshes`' process scope, with one refresher per process. | On the screen's scope Back could cancel a queued refresh and leave "off" unapplied. |
| The model is held on the back-stack entry (A22). | A refusal outlives a tab switch or rotation. |
| The time card is one TalkBack stop that steps 15 minutes; its semantic range runs one step past each end. | So both ends wrap under TalkBack, as iOS's adjustable card. |
| Carry (a): `theCreatedRefresherSchedulesForAProFarm` stores a due plan and asserts the notification. | ASV-622 review. |
| Carry (b): the refresher takes its day loader (`loadDay`, default `loadTodayDay`); `theViewedPlayersDayIsRead` and `theFarmsContentPacksApply` pin the two arguments. | No reminder reads a per-player row today, so the viewed player changes no plan: only the call can be observed. |
| Carry (c): `ReminderScheduler.deliverThenReplace` holds one lock over both, with a test seam between. | An alarm between them could post the old plan, then the new one. |
| Carries (d) and (e): the refresher schedules today while today's instant is ahead, else tomorrow (`ReminderPlanner.deliveryTime(Instant, ZoneId, Int)`): a skipped time is due later by the gap, a repeated one at its first occurrence only. | A local-time comparison replaced a skipped 02:30 with tomorrow's at 03:10, and scheduled 01:30 again in the repeated hour. A reminder first turned on in the repeated hour now starts tomorrow. |
| Review round 1: the scheduler's second-occurrence flag and the `LocalDateTime` overload of `deliveryTime` are removed; `deliverThenReplace` reads the clock inside its lock; the refresher no longer takes a clock or zone. | Nothing reached the old code; a clock read before the lock let an alarm post twice. A stored `secondOccurrence` key is ignored. |
| Review round 1: the screen's refreshes skip one that a newer tap has overtaken (`LatestOnly`). | As iOS `reminderGeneration` and `FarmDayHook`. |
| Files outside Scope: `…/reminders/{ReminderRefresher,ReminderScheduler,ReminderPlanner}.kt`, `test/…/reminders/{ReminderRefreshTest,ReminderSchedulerTest,ReminderPlannerTest,LatestOnlyTest}.kt`, `docs/sprints/sprint-8/ASV-622-reminder-scheduling-and-farm-day-hook.md`. | The carries (a)–(f). |
| Files outside Scope: `…/ui/explore/ExploreNavGraph.kt`. | `ExploreDependencies.openPro`: the route's only way to `ShellNavigator.openPro()`. |
| No existing More test asserted an absent Pro section on the shell route, so none changed. | |

## Close-out

Run locally (with `origin/master` at `48bec0d7`, ASV-602 and ASV-622 in):

- `recordRoborazziDebug` for the `reminders`, `more`, `ui.more`, `ui.explore` and `ui.shell` tests: `BUILD SUCCESSFUL in 4m 35s` (it recorded no change to an existing golden).
- `assembleDebug lintDebug verifyRoborazziDebug` (reminders tests): `BUILD SUCCESSFUL in 8m`.
- `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`: pass.
- The full validate command was not run locally (loaded machine); CI runs it, so its box is left for CI.

Tests added: `ProSettingsScreenTest` (16), `ProSettingsRouteTest` (3), `ProSettingsScreenshotTest` (4; goldens `pro_settings_{locked,on}_{light,dark}.png`), five in `ReminderRefreshTest` (`theCreatedRefresherSchedulesForAProFarm` extended), one in `ReminderSchedulerTest`.

Each was seen to fail on a deliberate break, then restored:

- One run, 28 failures: title text; Pro read once; paywall callback empty; 40 dp step buttons; category rows shown while off; turning off asks; a refusal not remembered; the grant taken without `allowed()`; time clamped, not wrapped; no re-read on resume; category write inverted; the injected SDK and the channel ignored; Pro settings pushed on the wrong tab; `openPro` empty; `post` empty; `applyCurrent` removed; viewed player not passed; local-time delivery; two locks in `deliverThenReplace`.
- `turningRemindersOffAndLeavingAtOnceLeavesNothingScheduled`: fails (timeout) with the refresh launched on the screen's scope.

Review round 1 (with `origin/master` at `eadd5c63`, ASV-613 in): `assembleDebug lintDebug verifyRoborazziDebug` for the `reminders`, `day`, `ui.shell`, `ui.explore`, `more` and `ui.more` tests: `BUILD SUCCESSFUL`. New: `switchingOnAndOffEachRunTheRefresher`, `theClockIsReadInsideTheStep`, `LatestOnlyTest`; `turningRemindersOffAndLeavingAtOnce…` now starts on Spring 4, so the refresh has something to schedule; `aPlanForTheSecondOccurrenceIsNotDueAtThePassedFirst` is removed with that behaviour. Seen to fail: "off" without its refresh (both); "on" without its refresh; the clock read outside the lock; no skip; delivery "at the time" counting as today; local-time delivery.

Left: nothing was tried on a device or emulator; the sprint exit demo (step 7) covers the permission dialog and delivery.
