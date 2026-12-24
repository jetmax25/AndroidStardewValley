# ASV-620: Add the reminder and widget build and manifest entries, and set the Auto Backup rules

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#384) | infra | — |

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

- [x] `BackupRulesTest` parses both XML files and finds exactly the table's includes in every block and no `<exclude>`.
- [x] `BackupRulesTest.everyFileTheAppWritesIsDecided`: `StardewDatabase.DATABASE_NAME`, `StardewApp.PREFS`, `ListDisplayOptionsStore.PREFERENCES_NAME` and `TODAY_PREFERENCES` are included; the literal `"ads_settings"` and `<package>_preferences` are not; a scan of `getSharedPreferences(` call sites in `app/src/main` finds no name outside that set (so a new file must be decided). Fails if the backup rules drop farm data.
- [x] `RestoreScrubTest`: with `is_pro = true`, a `muted` and a `SELECTED_FARM_ID` value in `PREFS`, `scrub` removes only `is_pro`.
- [x] `NewAppSurfacesGateTest`: the main `bools.xml` value is `false`; every receiver this ticket adds has `android:enabled="@bool/new_app_surfaces_enabled"`; neither manifest names an exact-alarm permission.
- [x] `./gradlew assembleRelease lintDebug` succeeds (release is left unsigned without `keystore.properties`).
- [x] Manual, emulator (close-out, not blocking a JVM-only environment): `adb shell bmgr backupnow com.pickledgames.stardewvalleyguide.debug`, uninstall, reinstall: the farm and its ticks are back.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51403041006 passed on `34641812`, the head merged as #384 (ticked at the sprint close). It passed on its second attempt.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Android Auto Backup carries more than iCloud did (preferences as well as farms). | iOS's device backup already carries `UserDefaults`; D5 makes Auto Backup the only way to move data. |
| Include-only rules, not excludes. | Consent, ad and SDK files appear under names the app does not control; a whitelist excludes them by construction. |
| `is_pro` is not restored (scrubbed after restore). | The app never clears it (BACKLOG 17.3), so a restored flag would give Pro to a device whose Play account never bought it. |
| Release keeps the receivers but disables them by a bool. | D11: one value to flip at the cut-over; the release app gains no visible feature. |
| The backup rules apply to release builds now. | Protects the shipped app's data too; they narrow only files that hold no user progress. |
| Glance 1.2.0 (latest stable on Google Maven on 23 December 2026; 1.3.0 is alpha). | Builds and composes with Kotlin 2.4.21, the Compose BOM and compileSdk 37 (`PlaceholderWidgetTest`). |
| One `GlanceAppWidget` class per widget over a shared placeholder base. | Glance tells placed widgets apart by class. |
| Extra tests: the manifest's backup attributes, the agent calling the scrub, no other way of writing a backed-up file (`openFileOutput`, `filesDir`, default preferences, DataStore, a second database), and `widgets/PlaceholderWidgetTest.kt`. | The listed tests would pass with the agent never scrubbing or the manifest not naming the rules. |
| Edited outside Files: `app/src/test/resources/legacy_sprite_rule_cases.tsv` (one generated `ic_reminder` row). | `scripts/check_item_images.py`, part of the validate command, fails when a drawable is added without it. |
| `app/lint-baseline.xml`: only the fixed `DataExtractionRules` entry removed. | No new lint error. The new warnings (stub receiver's action check, unused `ic_reminder`, `targetCell*` below API 31, `commit()`) are expected. |
| The agent overrides `onRestoreFile` and deletes the live database before the first restored database file (review round 1). | Naming a `backupAgent` stops Android wiping app data before a full restore, so a live `-wal` or `-journal` would be replayed over the restored `STARDEW`. |
| Glance's `MyPackageReplacedReceiver` is gated by the same bool (`tools:node="merge"`). | Else every release update starts the process for widgets nobody can place. Debug keeps it enabled. |
| The preferences scan decides by store name; the scrub uses `ProEntitlement.KEY`. | Any file may use a decided store; one source for the key (ASV-600). |

## Close-out

Run on 23 December 2026 (machine heavily loaded):

- `testDebugUnitTest --tests '*.backup.*' '*.widgets.*' '*.ShellHubsTest' '*.AssetNamesTest'`: all passed (the widget test after its timeout was raised; it hit the 2 s default once under load).
- `assembleDebug assembleRelease lintDebug`: BUILD SUCCESSFUL. Release APK: `bool/new_app_surfaces_enabled` = false, no exact-alarm permission.
- The four Python checks: pass.
- The full local unit run (`testDebugUnitTest verifyRoborazziDebug performanceTest`) ran into its 16-minute task timeout under load and was not repeated: CI runs the full validate command on the PR (orchestrator's rule change).

Proven to fail: dropped the `STARDEW` include; scrub also removing `muted`; agent not calling the scrub; main switch `true`; one receiver without `android:enabled`; `fullBackupOnly` removed; `USE_EXACT_ALARM` added; `openFileOutput` named in a source; placeholder text changed (all ten tests of the first four classes failed); then an undecided `getSharedPreferences("surprise")` call failed `everyFileTheAppWritesIsDecided`.

Manual (emulator `Medium_Phone_API_35`, read-only, local backup transport): seeded `PREFS` with `is_pro`, `muted`, `reminders.enabled`, plus `ads_settings`, default preferences, `today` and `list_display_options`; `bmgr backupnow`, uninstall, reinstall. Restored: `STARDEW` (same farm row), `PREFS` without `is_pro`, `today.xml`, `list_display_options.xml`. Not restored: `ads_settings`, default preferences, AdMob and WebView files. So the agent does run `onRestoreFinished` on a full restore.

Left (first round; ticks since checked below): API 29 and 30 (`backup_rules.xml`) were not run on a device.

### Review round 1

- Merged `origin/master` (ASV-600, sprint 9 plan).
- New `RestoreDatabaseFilesTest` (3 tests). Proven to fail: deletion removed (stale side files and kept-wal tests), delete on every database file (kept-wal test), any file counted as the database (no-database test). `BackupRulesTest` scan failed on an undecided `getSharedPreferences("surprise")`; `NewAppSurfacesGateTest` failed with Glance's receiver ungated.
- `testDebugUnitTest` for `backup`, `widgets`, `pro`, `ShellHubsTest`, `AssetNamesTest`, then `assembleDebug lintDebug` and the Python checks: pass. No full local validate: CI runs it.
- Emulator, same setup as above, with two books ticked in the app before `bmgr backupnow`:
  - two more ticks left in the live `-wal`, then `bmgr restore` over the installed app: exactly the two backed-up ticks, none of the later ones;
  - uninstall and reinstall: the farm and both ticks are back (database rows and the Books screen, 2/26).
