# ASV-700: Keep and report saved progress that cannot be loaded

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data / ui | ASV-686 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model + migration (audit ASV-699 row G1; BACKLOG 19.1)
**iOS reference (at `034ccf35`):** `SceneDelegate.presentStorageFailure`, `StorageCoordinator.openStore`, `AppLaunchCoordinator.wireServices`

## Scope
- Establish by test what happens today with a corrupt database file, a failing 3→4 or 4→5 migration, a newer database version and a full disk.
- A database that cannot be opened or migrated is never deleted or overwritten, and no empty replacement is stored.
- iOS's alert (title, message, button; six languages through `tr`); behind it the app runs on a throwaway in-memory database.
- Widgets, reminders, the review prompt and the backup agent neither crash nor write over the data.
- The next process start tries the file again.
- **Files:** create `database/StoreHealth.kt`, `database/ProtectedOpenHelper.kt`, `ui/shell/LoadFailureAlert.kt`; edit `database/StardewDatabase.kt`, `dagger/DatabaseModule.kt`, `farm/FarmStore.kt`, `farm/ActivePlayerPreference.kt`, `ui/shell/ShellActivity.kt`, `widgets/WidgetRefresher.kt`, `reminders/ReminderRefresher.kt`, `review/PerfectionMilestones.kt`, `review/ReviewPrompter.kt`, `backup/StardewBackupAgent.kt`; tests.

## Out of scope
- A schema change; any upload; repairing or exporting a damaged file; crash reporting (G4).
- Moving the alert to the shared `StardewAlert` of ASV-687, which is not merged yet.

## Acceptance criteria
- [x] Today's behaviour is established by test (table below).
- [x] No failure kind deletes, replaces or writes over the saved data: `LoadFailureDatabaseTest`.
- [x] The alert shows with iOS's words and closes by its button: `LoadFailureShellTest`.
- [x] Background work writes nothing and does not crash: `LoadFailureBackgroundTest`.
- [x] A damaged database is not sent to a backup: `BackupOfADamagedDatabaseTest`.
- [x] `UpgradeFrom612Test` and `Migration4To5Test` stay green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on `a26f16cb`, [run 51795684772](https://github.com/jetmax25/AndroidStardewValley/actions/runs/51795684772).

## What happened before

A temporary test opened each case with the code at `051c7fe4`.

| Case | Before |
|---|---|
| Garbage file (8 KB) | **Silently deleted**, an empty database made in its place |
| File cut to 1 KB | **Silently deleted**, an empty database made |
| Failing 4→5 (column already there) | `SQLiteException` at every open; rolled back |
| Failing 3→4 (column missing) | `SQLiteException` at every open; rolled back |
| `user_version` 9 | `IllegalStateException` (no migration path) at every open |
| Full disk in 4→5 | Not run on the old code; a thrown `SQLiteFullException` inside the migration is rolled back now |

## Decisions taken by agents

| Decision | Why |
|---|---|
| The fallback lives in Room's open helper | Every user of the database gets it, the open stays lazy and off the main thread, and `onCorruption` (which deletes the file) is replaced at the same place |
| Behind the alert: an in-memory database | iOS's `StorageCoordinator` does the same |
| The chosen farm and viewed farmhand are not stored while on it | Its ids are not the player's (iOS uses no farm memory then) |
| Background work asks `FarmStore.isSaved()`, which never starts the throwaway | A process started by a widget must leave the retry to the screen opened later |
| No copy of the unreadable file | The file itself is left in place; a full disk would fail the copy; Android already keeps a backup |
| A damaged database is not sent to a backup, and is marked | Sending it would replace a good earlier copy for certain; the mark makes the next start report it, or backups would stop with nothing said |
| The alert's "closed" lasts one process, on `StoreHealth` | Saved instance state outlives the process, which hid the alert over an empty farm |
| The farmhand picked on the throwaway is kept in memory on `FarmStore` | As the chosen farm is |
| A marked file gets `integrity_check`, not `quick_check` | `quick_check` passes an index that disagrees with its table |
| The next try is the next process start | As iOS's next launch; singletons hold the throwaway until then |
| A marker makes the next start check the whole file after corruption met by a query | An ordinary start stays at one read of the Farm table |
| `BackupRulesTest`: the ban on `SQLiteOpenHelper` skips the two wrapper type names in `ProtectedOpenHelper.kt` only | That file wraps Room's own helper; it opens no other database |
| Outside `shell`: one line in `i18n/allow/pro.txt` | `PRAGMA quick_check` in the backup package is SQL |

## Close-out

**Local (`--no-daemon`):** `testDebugUnitTest` over the new classes, `Migration4To5Test`, `UpgradeFrom612Test`, `backup`, `FarmStore*`, `Coop*`, `WidgetRefresh*`, `Reminder*`, `Review*`, `Perfection*`, `LauncherTest`, `L10n*`, `assembleDebug lintDebug`: BUILD SUCCESSFUL. `check_sprites.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check`: pass. Full validate: CI only.

**Each new test fails with its behaviour removed** (one mutation at a time, then restored):

| Removed | Fails |
|---|---|
| The open helper factory | 11 database tests, 4 background, the corrupt-file shell test |
| The no-delete `onCorruption` (stock one runs) | the corrupt, truncated, later-query and damaged-Farm tests, background, shell |
| The Farm read at the open | `aDamagedFarmTableIsReportedAtTheOpen` |
| `quick_check`; clearing the marker | the later-query and marker tests; the marker test |
| `probe` in `canUseSaved` | the no-screen tests |
| `isSaved` in widgets, reminders, milestones (each) | `LoadFailureBackgroundTest` |
| The review filter; the viewed-player guard | their own tests |
| The unsaved farm selection | background and shell tests |
| The alert | the corrupt-file shell test |
| The backup check | `aCorruptDatabaseIsNotSentAndIsKeptAndMarked` |
| The `onFullBackup` override | `theFrameworksCallbackIsGuarded` |
| The check's answer row; the mark the agent writes; the whole check on a marked file | `aCheckThatAnswersWithAProblemHoldsTheBackup`, the corrupt-file backup test, `aMarkedDatabaseGetsTheWholeCheck` |
| The acknowledgement kept in the process (saved state instead) | `aClosedAlertShowsAgainInANewProcess` |
| The re-check of `failed` in the background probe | `onceAScreenHasFallenBack_theFileOpeningAgainDoesNotCountAsSaved` |
| `integrity_check` at the open (`quick_check` instead) | `anIndexThatDisagreesWithItsTableIsReportedOnceCorruptionWasSeen` |
| The shell's farmhand wiring | `aFarmhandCanStillBeViewed_andTheChoiceIsNotStored` |
| Controls: alert always up, an untranslated button, backup always refused | `anOrdinaryStartShowsNoAlert`, `theAlertIsInTheDevicesLanguage`, `aHealthyOneANewerOneAndNoneAreSent` |

**Emulator** (`Medium_Phone_API_35`, read-only, airplane mode, under the lock; A4 exception as A23), debug APK, database overwritten with 8 KB of random bytes: the alert shows over the app on a throwaway farm; the file's md5 is the same after two starts; no `FATAL EXCEPTION`; with the good file put back the next start shows the farm again.

**Backup, local transport only:** a good database backs up and restores. With the damaged one the agent throws before any file is handed over and the local transport rejects the package (Android 15's `BackupAgent` still writes end-of-data and reports the call complete, read from its bytecode); the file on the device is unchanged. The local transport then restores nothing: it deletes its own earlier archive when a backup is cancelled. Whether Google's transport keeps the earlier cloud copy is **not proven**.

**Not proven:** Google's backup transport (above); a real full disk; a zero-length file (SQLite reads it as a new database, so nothing is left to keep); corruption met while running still fails that query, which can end the app once before the next start reports it; SQLite itself discards a side file that is not valid.
