package com.pickledgames.stardewvalleyguide.database

import android.content.Context
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File

/**
 * Room's open helper with the player's file protected (ASV-700):
 *
 * - **Nothing deletes it.** The stock `onCorruption`, which Room keeps, deletes a database SQLite calls corrupt and
 *   opens an empty one in its place.
 * - A file that cannot be opened or migrated (corrupt, a failing migration, made by a newer app, a full disk) is left as
 *   it was, a migration rolled back, and an in-memory database stands in for it ([StoreHealth.failed]).
 * - Corruption first met by a later query leaves a marker, so that the next open reads every row ([SavedData]). A file
 *   whose rows all read is served, whatever else is wrong with it.
 *
 * An ordinary open costs one read of the Farm table and one look for the marker.
 */
internal class ProtectedOpenHelperFactory(
    private val context: Context,
    private val health: StoreHealth,
) : SupportSQLiteOpenHelper.Factory {
    private val framework = FrameworkSQLiteOpenHelperFactory()

    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val marker = corruptMarker(context, checkNotNull(configuration.name))
        fun helper(name: String?, marker: File?) = framework.create(
            SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
                .name(name)
                .callback(KeepTheFile(configuration.callback, marker))
                .build(),
        )
        return ProtectedOpenHelper(helper(configuration.name, marker), lazy { helper(null, null) }, marker, health)
    }

    companion object {
        /** Present after SQLite reported [name] corrupt. Not backed up: it is about this file on this device. */
        fun corruptMarker(context: Context, name: String): File = File(context.noBackupFilesDir, "$name.corrupt")
    }
}

/** [real], except that a corrupt database is noted in [marker] and kept. */
private class KeepTheFile(
    private val real: SupportSQLiteOpenHelper.Callback,
    private val marker: File?,
) : SupportSQLiteOpenHelper.Callback(real.version) {
    override fun onConfigure(db: SupportSQLiteDatabase) = real.onConfigure(db)

    override fun onCreate(db: SupportSQLiteDatabase) = real.onCreate(db)

    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
        real.onUpgrade(db, oldVersion, newVersion)

    override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
        real.onDowngrade(db, oldVersion, newVersion)

    override fun onOpen(db: SupportSQLiteDatabase) = real.onOpen(db)

    /** Never `super`, which deletes the file. SQLite's error still reaches the caller. */
    override fun onCorruption(db: SupportSQLiteDatabase) {
        Log.e(TAG, "SQLite reports the database corrupt; the file is kept")
        runCatching { marker?.createNewFile() }
    }
}

private class ProtectedOpenHelper(
    private val saved: SupportSQLiteOpenHelper,
    private val throwaway: Lazy<SupportSQLiteOpenHelper>,
    private val marker: File,
    private val health: StoreHealth,
) : SupportSQLiteOpenHelper {
    /** The saved database has been opened and read once. */
    private var checked = false

    init {
        health.probe = ::opensSaved
    }

    override val databaseName: String? get() = saved.databaseName

    override fun setWriteAheadLoggingEnabled(enabled: Boolean) = saved.setWriteAheadLoggingEnabled(enabled)

    override val writableDatabase: SupportSQLiteDatabase get() = serve()

    override val readableDatabase: SupportSQLiteDatabase get() = serve()

    @Synchronized
    private fun serve(): SupportSQLiteDatabase {
        if (!health.failed.value) {
            try {
                return openSaved()
            } catch (e: Exception) {
                Log.e(TAG, "The saved database could not be opened; this run saves nothing", e)
                health.fellBack()
            }
        }
        return throwaway.value.writableDatabase
    }

    @Synchronized
    private fun opensSaved(): Boolean = try {
        // Read again under the lock: a screen may have fallen back while this waited for it, and from then on
        // everything read is the throwaway's, even if the file would open now.
        !health.failed.value && openSaved().isOpen
    } catch (e: Exception) {
        Log.e(TAG, "The saved database could not be opened", e)
        false
    }

    private fun openSaved(): SupportSQLiteDatabase {
        val database = saved.writableDatabase
        if (checked) return database
        try {
            if (marker.exists()) readMarked(database)
            // Every start reads these rows anyway; a damaged table is better met here than by a screen.
            database.query("SELECT * FROM Farm").use { while (it.moveToNext()) Unit }
        } catch (e: Exception) {
            saved.close()
            throw e
        }
        checked = true
        return database
    }

    /**
     * Reads everything of a file SQLite has called corrupt, and clears the marker if it all reads. **Only damage counts
     * against the file** ([SavedData.isDamage]): any other failure of the check itself leaves the file served as an ordinary start serves it, and marked for the next start to check.
     */
    private fun readMarked(database: SupportSQLiteDatabase) {
        try {
            SavedData.readEveryRow { database.query(it) }
            marker.delete()
        } catch (e: Exception) {
            if (SavedData.isDamage(e)) throw e
            Log.w(TAG, "The saved database could not be checked; it is used, and checked at the next start", e)
        }
    }

    override fun close() {
        saved.close()
        checked = false
        if (throwaway.isInitialized()) throwaway.value.close()
    }
}

private const val TAG = "StardewDatabase"
