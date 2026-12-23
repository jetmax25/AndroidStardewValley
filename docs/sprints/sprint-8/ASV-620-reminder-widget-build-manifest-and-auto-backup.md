# ASV-620: Add the reminder and widget build and manifest entries, and set the Auto Backup rules

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | — |

**Parity row:** `docs/parity/MATRIX.md` → Auto Backup (build groundwork for Reminders (notifications) and Widgets (Glance))
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/ICloudSyncPreference.swift`, `SwiftData/StorageCoordinator.swift:150-163` (what iCloud carried: only the SwiftData store of farms and progress, never `UserDefaults`); `Packages/WidgetSupport/Sources/WidgetSupport/WidgetTimelineLogic.swift` (`WidgetKind`, the free/Pro split); `StardewValleyGuide/StardewGuideWidgets/StardewGuideWidgets.swift` (widget names, descriptions, sizes).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

**This ticket makes every Gradle and manifest edit of the Reminders, Widgets and Backup work (ASV-620 to ASV-625).** No later ticket of this group edits `app/build.gradle`, `gradle/libs.versions.toml` or either manifest.

Dependencies:
- `gradle/libs.versions.toml`: `glance = "1.2.0"`; libraries `glance-appwidget` (`androidx.glance:glance-appwidget`), `glance-appwidget-testing` (`androidx.glance:glance-appwidget-testing`). Confirm 1.2.0 is still the latest stable on Google Maven; if the build cannot take it, record the version used.
- `app/build.gradle`: `implementation libs.glance.appwidget`, `testImplementation libs.glance.appwidget.testing`. No exact-alarm, no `lifecycle-process`, no new WorkManager (already at 2.12.0, which Glance uses).

The "new app surfaces" switch (D11):
- new `app/src/main/res/values/bools.xml`: `new_app_surfaces_enabled` = `false`; new `app/src/debug/res/values/bools.xml`: `true`.
- Every receiver below carries `android:enabled="@bool/new_app_surfaces_enabled"`, so a release build neither lists the widgets in the widget picker nor runs a reminder receiver. The Sprint 9 cut-over sets the main value to `true` (and deletes the debug file).

`app/src/main/AndroidManifest.xml`:
- permissions `android.permission.POST_NOTIFICATIONS`, `android.permission.RECEIVE_BOOT_COMPLETED`. Never `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM`.
- `<application>`: replace `android:fullBackupContent="true"` with `android:fullBackupContent="@xml/backup_rules"`; add `android:dataExtractionRules="@xml/data_extraction_rules"`, `android:backupAgent=".backup.StardewBackupAgent"`, `android:fullBackupOnly="true"`; keep `allowBackup="true"`.
- receivers: `.reminders.ReminderAlarmReceiver` (exported false), `.reminders.ReminderRescheduleReceiver` (exported false; actions `android.intent.action.BOOT_COMPLETED`, `android.intent.action.MY_PACKAGE_REPLACED`, `android.intent.action.TIMEZONE_CHANGED`, `android.intent.action.TIME_SET`), and three `GlanceAppWidgetReceiver`s `.widgets.BirthdaysWidgetReceiver`, `.widgets.LocatorWidgetReceiver`, `.widgets.PerfectionWidgetReceiver` (exported true, `android.appwidget.action.APPWIDGET_UPDATE`, provider meta-data, `android:label`).

`app/src/debug/AndroidManifest.xml`: on `ShellActivity` add a second intent filter: action `VIEW`, category `DEFAULT`, `<data android:scheme="stardewguide"/>`. No `BROWSABLE` (web pages cannot launch it). ASV-625 handles the intent.

Resources:
- `res/xml/widget_birthdays.xml`, `widget_locator.xml`, `widget_perfection.xml`: `updatePeriodMillis="0"`, `resizeMode="horizontal|vertical"`; Birthdays and Perfection 2×2 cells (min 110×110 dp), Locator 4×2 (min 250×110 dp); `android:description`.
- `res/values/strings.xml`: labels and descriptions, iOS words: "Today's Birthdays" / "Villagers with a birthday on your farm's day, and a gift they love."; "Villager Locator" / "Where your closest friends are, at the time last set in Today. Pro."; "Perfection" / "Your farm's Perfection percent. Pro."
- `res/drawable/ic_reminder.xml`: a one-colour (white) vector for the notification small icon, original art (a bell).

Stubs (later tickets fill them): the two reminder receivers with an empty `onReceive` (`…/reminders/`), and `…/widgets/WidgetReceivers.kt` with the three receivers and a placeholder widget each showing "Open SV Guide to set up this widget."

Auto Backup (include-only rules, so anything not listed, such as `ads_settings`, the UMP consent strings in the default preferences, Firebase and ads SDK files, Glance state, is excluded):

| Domain | Path | What it is |
|---|---|---|
| database | `STARDEW`, `STARDEW-wal`, `STARDEW-shm`, `STARDEW-journal` | Room (`StardewDatabase.DATABASE_NAME`): farms and all progress |
| sharedpref | `PREFS.xml` | selected farm, `muted`, `fontStyle`, `coop.activePlayerId.*`, `reminders.*`, old screens' choices, login counts |
| sharedpref | `list_display_options.xml` | list sort and filter choices |
| sharedpref | `today.xml` | `today.sliderTime` |

- `res/xml/backup_rules.xml` (`<full-backup-content>`, API 29–30) and `res/xml/data_extraction_rules.xml` (`<cloud-backup>` and `<device-transfer>`, API 31+), the same includes in all three blocks.
- The saved Pro flag `is_pro` is **not** restored. It lives in `PREFS.xml`, which file rules cannot split, so `…/backup/StardewBackupAgent.kt` (a `BackupAgent` with empty `onBackup`/`onRestore`) overrides `onRestoreFinished()` and calls `RestoreScrub.scrub(context)` (`…/backup/RestoreScrub.kt`): removes `is_pro` from `PREFS` with `commit()`. If ASV-600 has merged and stores an entitlement value in an included file, remove its keys too; if ASV-600 merges later, its own file is excluded by default and it must not put entitlement state in an included file without adding it here. Google Play's purchase query gives Pro back on the new device.
- Not backed up on purpose: the widget snapshot and the pending reminder plan (both written under `noBackupFilesDir` by ASV-622/624).

**Files:** edited `app/build.gradle`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/debug/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`; new `app/src/{main,debug}/res/values/bools.xml`, `app/src/main/res/xml/{backup_rules,data_extraction_rules,widget_birthdays,widget_locator,widget_perfection}.xml`, `app/src/main/res/drawable/ic_reminder.xml`, `…/backup/{StardewBackupAgent,RestoreScrub}.kt`, `…/reminders/{ReminderAlarmReceiver,ReminderRescheduleReceiver}.kt`, `…/widgets/WidgetReceivers.kt`, tests `test/…/backup/BackupRulesTest.kt`, `test/…/backup/RestoreScrubTest.kt`, `test/…/backup/NewAppSurfacesGateTest.kt`; `app/lint-baseline.xml` only if a new lint finding cannot be fixed (record it).

## Out of scope

- Any reminder or widget behaviour (ASV-621 to 625). Cloud sync of any kind (D5: none). A "Back up" button or screen (Android's own settings own it). Key-value backup.

## Acceptance criteria

- [ ] `BackupRulesTest` parses both XML files and finds exactly the table's includes in every block and no `<exclude>`.
- [ ] `BackupRulesTest.everyFileTheAppWritesIsDecided`: `StardewDatabase.DATABASE_NAME`, `StardewApp.PREFS`, `ListDisplayOptionsStore.PREFERENCES_NAME` and `TODAY_PREFERENCES` are included; the literal `"ads_settings"` and `<package>_preferences` are not; a scan of `getSharedPreferences(` call sites in `app/src/main` finds no name outside that set (so a new file must be decided). Fails if the backup rules drop farm data.
- [ ] `RestoreScrubTest`: with `is_pro = true`, a `muted` and a `SELECTED_FARM_ID` value in `PREFS`, `scrub` removes only `is_pro`.
- [ ] `NewAppSurfacesGateTest`: the main `bools.xml` value is `false`; every receiver this ticket adds has `android:enabled="@bool/new_app_surfaces_enabled"`; neither manifest names an exact-alarm permission.
- [ ] `./gradlew assembleRelease lintDebug` succeeds (release is left unsigned without `keystore.properties`).
- [ ] Manual, emulator (close-out, not blocking a JVM-only environment): `adb shell bmgr backupnow com.pickledgames.stardewvalleyguide.debug`, uninstall, reinstall: the farm and its ticks are back.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Android Auto Backup carries more than iCloud did (preferences as well as farms). | iOS's device backup already carries `UserDefaults`; D5 makes Auto Backup the only way to move data. |
| Include-only rules, not excludes. | Consent, ad and SDK files appear under names the app does not control; a whitelist excludes them by construction. |
| `is_pro` is not restored (scrubbed after restore). | The app never clears it (BACKLOG 17.3), so a restored flag would give Pro to a device whose Play account never bought it. |
| Release keeps the receivers but disables them by a bool. | D11: one value to flip at the cut-over; the release app gains no visible feature. |
| The backup rules apply to release builds now. | Protects the shipped app's data too; they narrow only files that hold no user progress. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
