package com.pickledgames.stardewvalleyguide.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import android.os.ParcelFileDescriptor
import com.pickledgames.stardewvalleyguide.database.ProtectedOpenHelperFactory
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import java.io.File
import java.io.IOException

/**
 * Auto Backup only (`fullBackupOnly`, ASV-620): which files travel is set by `res/xml/backup_rules.xml` and
 * `data_extraction_rules.xml`, so the key-value callbacks do nothing. The agent exists for the two restore callbacks.
 *
 * Naming an agent in the manifest stops Android wiping the app's data before a full restore (AOSP
 * `FullRestoreEngine` clears only when there is no agent), so the agent removes the live database itself: a `-wal` or
 * `-journal` the backup lacks would otherwise be replayed over the restored `STARDEW`.
 *
 * Android may run it in restricted mode, where the app's own `Application` class is not created: use only `this` as
 * the context here.
 */
open class StardewBackupAgent : BackupAgent() {

    /** One agent instance serves one restore of this app, so this clears once per restore. */
    private var liveDatabaseCleared = false

    /**
     * ASV-700: for a damaged database this throws before the framework hands over any file, so the damaged one is not
     * sent. Android still ends the stream and reports the call complete; whether a transport then keeps its earlier copy
     * is not proven. The damage is marked for the next start to report, which is what gets backups going again. A
     * database the app cannot migrate, or one from a newer app, is whole and is backed up as it is.
     */
    override fun onFullBackup(data: FullBackupDataOutput) = sendUnlessDamaged { super.onFullBackup(data) }

    /** [send] is the framework's own backup of the files the XML rules name. */
    internal fun sendUnlessDamaged(send: () -> Unit) {
        val marker = ProtectedOpenHelperFactory.corruptMarker(this, StardewDatabase.DATABASE_NAME)
        if (isDamaged(getDatabasePath(StardewDatabase.DATABASE_NAME), marker.exists())) {
            runCatching { marker.createNewFile() }
            throw IOException("damaged")
        }
        send()
    }

    /** [reported]: SQLite has called this file corrupt before, so it gets the whole check, as the app's next open does. */
    private fun isDamaged(database: File, reported: Boolean): Boolean = database.exists() && try {
        // Its own error handler: the framework's default one deletes a corrupt file.
        SQLiteDatabase.openDatabase(database.path, null, SQLiteDatabase.OPEN_READONLY) {}.use { db ->
            val check = if (reported) "PRAGMA integrity_check" else "PRAGMA quick_check"
            db.rawQuery(check, null).use { !it.moveToFirst() || it.getString(0) != "ok" }
        }
    } catch (e: SQLiteDatabaseCorruptException) {
        true
    } catch (e: SQLiteException) {
        false
    }

    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onRestoreFile(
        data: ParcelFileDescriptor,
        size: Long,
        destination: File,
        type: Int,
        mode: Long,
        mtime: Long,
    ) {
        // Before the first database file only: a restored -wal must survive the main file that follows it.
        if (!liveDatabaseCleared && isDatabaseFile(destination)) {
            // The main file, -wal, -shm and -journal. The app's own code is not expected to have it open during a
            // restore (restricted mode, above), though nothing guarantees it.
            deleteDatabase(StardewDatabase.DATABASE_NAME)
            liveDatabaseCleared = true
        }
        // Android keeps `<name>.xml.bak` from an interrupted write and, on the next load, moves it over the file: it
        // would bring the old preferences back over the restored ones (ASV-622).
        if (isPreferencesFile(destination)) File(destination.path + ".bak").delete()
        writeRestoredFile(data, size, destination, type, mode, mtime)
    }

    /** The framework's own write. A seam: Robolectric's version writes nothing, so tests replace it. */
    protected open fun writeRestoredFile(
        data: ParcelFileDescriptor,
        size: Long,
        destination: File,
        type: Int,
        mode: Long,
        mtime: Long,
    ) = super.onRestoreFile(data, size, destination, type, mode, mtime)

    private fun isDatabaseFile(file: File): Boolean {
        val database = getDatabasePath(StardewDatabase.DATABASE_NAME)
        val names = listOf("", "-wal", "-shm", "-journal").map { database.name + it }
        return file.name in names && file.parentFile?.canonicalFile == database.parentFile?.canonicalFile
    }

    private fun isPreferencesFile(file: File): Boolean =
        file.extension == "xml" && file.parentFile?.canonicalFile == File(dataDir, "shared_prefs").canonicalFile

    override fun onRestoreFinished() {
        super.onRestoreFinished()
        RestoreScrub.scrub(this)
    }
}
