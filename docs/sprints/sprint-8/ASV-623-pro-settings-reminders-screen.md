# ASV-623: Build the Pro settings screen with the Reminders rows and the notification permission

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-622 (`ReminderRefresher`, `FarmDayHook`), ASV-621 (`ReminderPreferences`), ASV-600 (Pro entitlement `StateFlow<Boolean>`), ASV-602 (`ShellNavigator.openPro()`) |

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

- [ ] `ProSettingsScreenTest` ports: `moreListsAProSectionWhoseRowPushesTheScreen` (with the shell's hook), `theScreenIsTitledProSettings`, `proFollowsTheEntitlementWithoutANewScreen`, `turningRemindersOnAsksAndADeclineLeavesThemOffWithTheNote`, `categoryAndTimeWritesGoToTheStore` (wrap both ways), `withoutProTheRemindersAreLockedAndUnlockProOpensThePaywall`, `withProAndRemindersOnTheScreenHoldsTheToggleTheTimeAndOneRowPerCategory` (each target ≥ 48 dp), `withRemindersOffTheCategoryRowsWait`, `permissionIsAskedOnlyWhenRemindersAreTurnedOn` (turning off and refreshes ask nothing), `theRowsWriteTheRemindersKeys`.
- [ ] Not ported, recorded: `testTurningICloudSyncOnWritesTheHostAndNothingElse`, `testTheICloudRowIsInsideProGateViewAndSaysRestartToApply`, `testProSettingsICloudRowReadsAndWritesTheSyncSetting` (no iCloud).
- [ ] A test on API 32 (`@Config(sdk=…)` only if that Robolectric jar is added; otherwise the permission check is injected and tested both ways) shows no dialog is launched below 33.
- [ ] `ProSettingsRouteTest`: Explore → More → "Pro settings" makes `ShellNavigator.currentRoute()` `tab/Explore/proSettings`, and one other tab.
- [ ] Goldens committed.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Screen is reached from More only, as on iOS. | Parity. |
| Restored-but-not-permitted keeps the stored "on". | Allowing notifications in system Settings then works without re-toggling. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
