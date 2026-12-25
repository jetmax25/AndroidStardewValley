# ASV-700: Keep and report saved progress that cannot be loaded

| Status | Layer | Depends on |
|--------|-------|------------|
| done | data / ui | ASV-686 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model + migration (audit ASV-699 row G1; BACKLOG 19.1)
**iOS reference (at `034ccf35`):** `SceneDelegate.presentStorageFailure`, `StorageCoordinator.openStore`, `AppLaunchCoordinator.wireServices`

## Scope
- Establish by test what happens today with a corrupt database file, a failing 3→4 or 4→5 migration, a newer database version and a full disk.
- A database that cannot be opened or migrated is never deleted or overwritten, and no empty replacement is stored.
- iOS's alert (title, message, button; six languages through `tr`); behind it the app runs on a throwaway in-memory database.
- Widgets, reminders, the review prompt and the backup agent neither crash nor write over the data.
- The next process start tries the file again.
- **Files:** create `database/StoreHealth.kt`, `database/ProtectedOpenHelper.kt`, `database/SavedData.kt`, `ui/shell/LoadFailureAlert.kt`; edit `database/StardewDatabase.kt`, `dagger/DatabaseModule.kt`, `farm/FarmStore.kt`, `farm/ActivePlayerPreference.kt`, `ui/shell/ShellActivity.kt`, `widgets/WidgetRefresher.kt`, `reminders/ReminderRefresher.kt`, `review/PerfectionMilestones.kt`, `review/ReviewPrompter.kt`, `backup/StardewBackupAgent.kt`; tests.

## Out of scope
- A schema change; any upload; repairing (`REINDEX` included) or exporting a damaged file; crash reporting (G4).
- Moving the alert to the shared `StardewAlert` (ASV-687, merged while this ticket was in review).

## Acceptance criteria
- [x] Today's behaviour is established by test (table below).
- [x] No failure kind deletes, replaces or writes over the saved data: `LoadFailureDatabaseTest`.
- [x] The alert shows with iOS's words and closes by its button: `LoadFailureShellTest`.
- [x] Background work writes nothing and does not crash: `LoadFailureBackgroundTest`.
- [x] A database with a table or index that cannot be read is not sent to a backup: `BackupOfADamagedDatabaseTest`, `PageDamageTest`. Damage outside those is sent (table below). True from API 29 for what SQLite reports: on 3.22 to 3.32 one damaged long value can read wrong without an error, and is sent; and on 3.28 (Android 11) damaged `CREATE` text in page 1 reads as a plain error, so the alert shows but the file is still sent ("Older Android", below).
- [x] `UpgradeFrom612Test` and `Migration4To5Test` stay green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` on the head of [PR 446](https://github.com/jetmax25/AndroidStardewValley/pull/446/checks).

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
| **Ruling (review rounds 2 and 3): progress is served when everything the app itself reads can be read: every table, and every index. A pragma never decides.** "Cannot be read" is what SQLite reports when reading; the versions differ for long values ("Older Android", below). | An orphaned page, a wrong freelist count or a stale index entry fail `quick_check` or `integrity_check` while the data reads; deciding on them would shut the player out at every start. iOS runs no check |
| One judgement, `SavedData.readEveryRow`, used by the open of a marked file and by the backup agent: every table `sqlite_master` lists (Room's, Android's and SQLite's own too), through the table and through each index | The same read, so they say the same of the same file (`PageDamageTest` checks it page by page, on SDK 35's SQLite). The open pays for it only after corruption was seen; the agent on every backup |
| The index walk is `SELECT *`, not only the indexed columns | It follows each entry to its row, as the app's queries do: an entry for a missing row fails them while the indexed columns alone would read. A stale entry whose row exists still reads |
| Every index walk has `ORDER BY` on the index's first column | SQLite before 3.33 (Android 10 to 13) answers "no query solution" to `INDEXED BY` with neither `WHERE` nor `ORDER BY`, on a healthy file (`everyIndexWalkIsOrdered`) |
| Only damage counts against a marked file (`SavedData.isDamage`): `SQLiteDatabaseCorruptException`, and `SQLiteFullException` | Any other failure of the check serves the file and keeps the marker. SQLite 3.22 to 3.32 reports a page number far past the end of the file as "database or disk is full"; the check only reads |
| Partial and expression indexes are not walked | A query without a `WHERE` cannot name them; the schema has neither (`everyIndexOfTheSchemaIsWalked`) |
| The agent holds a file back and marks it only on damage (`SavedData.isDamage`) from that read | Sending an unreadable file would replace a good earlier copy; the mark makes the next start report it |
| The alert's "closed" lasts one process, on `StoreHealth` | Saved instance state outlives the process, which hid the alert over an empty farm |
| The farmhand picked on the throwaway is kept in memory on `FarmStore` | As the chosen farm is |
| The next try is the next process start | As iOS's next launch; singletons hold the throwaway until then |
| A marker makes the next start read every row after corruption was seen; it is cleared when they all read | An ordinary start stays at one read of the Farm table |
| `BackupRulesTest`: the ban on `SQLiteOpenHelper` skips the two wrapper type names in `ProtectedOpenHelper.kt` only | That file wraps Room's own helper; it opens no other database |

## Close-out

**Local (`--no-daemon`):** `testDebugUnitTest` over the new classes, `Migration4To5Test`, `UpgradeFrom612Test`, `backup`, `FarmStore*`, `Coop*`, `WidgetRefresh*`, `Reminder*`, `Review*`, `Perfection*`, `LauncherTest`, `L10n*`, `assembleDebug lintDebug`: BUILD SUCCESSFUL. `check_sprites.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check`: pass. Full validate: CI only.

**Each new test fails with its behaviour removed** (one mutation at a time, then restored):

| Removed | Fails |
|---|---|
| The open helper factory | 11 database tests, 4 background, the corrupt-file shell test |
| The no-delete `onCorruption` (stock one runs) | the corrupt, truncated, later-query and damaged-Farm tests, background, shell |
| The Farm read at the open | `aDamagedFarmTableIsReportedAtTheOpen` |
| Clearing the marker | the marker test |
| `probe` in `canUseSaved` | the no-screen tests |
| `isSaved` in widgets, reminders, milestones (each) | `LoadFailureBackgroundTest` |
| The review filter; the viewed-player guard | their own tests |
| The unsaved farm selection | background and shell tests |
| The alert | the corrupt-file shell test |
| The backup agent's read | the corrupt-file, framework-callback and damaged-table backup tests |
| The walk of the indexes | the damaged-index and dangling-entry tests, the damaged-table-or-index backup test, both `PageDamageTest` cases |
| The list from `sqlite_master` (three names instead) | the added-table and sequence-table tests, the backup test, both `PageDamageTest` cases |
| `NOT INDEXED` | `theTableItselfIsReadWhereTheIndexWouldDo` |
| The walk following entries to rows | `anIndexEntryForAMissingRowIsReported` |
| Leaving out partial and expression indexes | `aTableAddedLaterIsReadWithoutBeingNamed` |
| The `onFullBackup` override | `theFrameworksCallbackIsGuarded` |
| The mark the agent writes | `aCorruptDatabaseIsNotSentAndIsKeptAndMarked` |
| The acknowledgement kept in the process (saved state instead) | `aClosedAlertShowsAgainInANewProcess` |
| The re-check of `failed` in the background probe | `onceAScreenHasFallenBack_theFileOpeningAgainDoesNotCountAsSaved` |
| Reading every row at a marked open (the Farm read only) | `corruptionMetByALaterQueryKeepsTheFile_andTheNextStartReportsIt` |
| `integrity_check` deciding again, at the open | `aFileThatFailsACheckButReadsIsServed`, `aFileThatFailsACheckButReadsIsSentAndStillOpens` |
| `integrity_check` deciding again, in the agent | `aFileThatFailsACheckButReadsIsSentAndStillOpens` |
| Any failure of the agent's check counting as damage (by reading; this mutation's run is not recorded) | `aCheckThatFailsForAnotherReasonSendsTheFile` |
| The alert surviving a link (made to close on one) | `aLinkArrivingUnderTheAlert_opensItsPageAndTheAlertStays` |
| The shell's farmhand wiring | `aFarmhandCanStillBeViewed_andTheChoiceIsNotStored` |
| Controls: alert always up, an untranslated button, backup always refused | `anOrdinaryStartShowsNoAlert`, `theAlertIsInTheDevicesLanguage`, `aHealthyOneANewerOneAndNoneAreSent` |

**Every page damaged in turn** (`PageDamageTest`, two small databases, with and without auto-vacuum; each page overwritten with `0x5A`, the app's own DAO reads and writes; it asserts the outcome for each kind of page and prints the table, which is in the PR body). **On SDK 35's SQLite:** every page in a table or index the app reads ends in the alert by the second start and is held back from backup. Served and sent: free pages, the last page of a long value's overflow chain (the value, and the columns stored after it, read wrong with no error), and, with writes failing at every start, the free-list trunk and the pointer map.

**Older Android (review round 4).** SQLite 3.22.0, 3.28.0, 3.32.2 and 3.39.2, shells built on the Mac from the upstream amalgamations (not Android's own builds), replaying the statements of `SavedData.readEveryRow` and the Farm read: the table list, `NOT INDEXED`, `PRAGMA index_list` (`name`, `partial`), `PRAGMA index_info`, `INDEXED BY … ORDER BY`.

- Without `ORDER BY`, 3.22 to 3.32 refuse the walk of a healthy file. With it, all four serve the healthy and stale-index files, and report the dangling-entry file and each damaged table and index.
- All 81 pages of `PageDamageTest`'s two databases: the same held-back or sent verdict on all four.
- On 3.22 to 3.32 the damaged pages of a long value report "database or disk is full", not corruption. The open and the agent count it (above). Android does not mark the file for it: in a Farm row the open's Farm read still shows the alert at once; in a tick the app's query fails at each start until a backup run finds it and marks the file (with backup off, no run comes).
- On 3.28 damaged `CREATE` text in page 1 reports a plain error, not corruption: the open fails and shows the alert, but the agent does not count it, so the file is sent. 3.22, 3.32 and 3.39 report corruption.
- On 3.22 to 3.32 a wrong next-page number on some middle pages of such a chain is not noticed: it reads wrong, is served and is sent.
- Writes on the older versions were not exercised.

**Emulator** (`Medium_Phone_API_35`, read-only, airplane mode, under the lock; A4 exception as A23), debug APK, database overwritten with 8 KB of random bytes: the alert shows over the app on a throwaway farm; the file's md5 is the same after two starts; no `FATAL EXCEPTION`; with the good file put back the next start shows the farm again.

**Emulator again after review round 2** (same AVD and conditions): a corrupted database shows the alert; "Keep My Data" closes it; after `am kill` the return from Recents starts a new process and the alert is there again; the file's md5 is unchanged; with the good file back the farm returns; no `FATAL EXCEPTION`.

**Backup, local transport only:** a good database backs up and restores. With the damaged one the agent throws before any file is handed over and the local transport rejects the package (Android 15's `BackupAgent` still writes end-of-data and reports the call complete, read from its bytecode); the file on the device is unchanged. The local transport then restores nothing: it deletes its own earlier archive when a backup is cancelled. Whether Google's transport keeps the earlier cloud copy is **not proven**.

**Not proven:** anything on a device or emulator below API 35 (the older SQLite check is on host builds); a `SQLiteFullException` raised through the open or the agent (the tests' SQLite says corrupt; `corruptionAndAFullDiskFromARead_areDamage_andNothingElseIs` covers the rule alone); Google's backup transport (above); a real full disk; a zero-length file (SQLite reads it as a new database, so nothing is left to keep); corruption met while running still fails that query, which can end the app before the next start reports it, and more than once for damage outside every table and index (free-list trunk, pointer map), where writes keep failing; SQLite itself discards a side file that is not valid. A file with a stale index entry is served, and a write to that row fails each time until it is repaired (no repair here).
