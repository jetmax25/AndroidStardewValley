package com.pickledgames.stardewvalleyguide.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.os.ParcelFileDescriptor
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import java.io.File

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
            // The main file, -wal, -shm and -journal. Nothing has it open: see the class comment on restricted mode.
            deleteDatabase(StardewDatabase.DATABASE_NAME)
            liveDatabaseCleared = true
        }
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

    override fun onRestoreFinished() {
        super.onRestoreFinished()
        RestoreScrub.scrub(this)
    }
}
