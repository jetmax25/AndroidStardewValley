package com.pickledgames.stardewvalleyguide.widgets

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The snapshot file (iOS `WidgetSnapshotStore.swift` at `034ccf35`): the app writes it, the widgets read it. Reads and
 * writes touch the disk: call them off the main thread.
 */
class WidgetSnapshotStore(val file: File) {

    private val atomicFile = AtomicFile(file)

    /** Replaces the file atomically, so a widget never reads half a snapshot, then publishes it on [lastWritten]. */
    fun write(snapshot: WidgetSnapshot) {
        val bytes = adapter.toJson(snapshot).toByteArray(Charsets.UTF_8)
        // AtomicFile does not order its own callers: a read during a write could delete the file being written.
        synchronized(lock) {
            file.parentFile?.mkdirs()
            val stream = atomicFile.startWrite()
            try {
                stream.write(bytes)
                atomicFile.finishWrite(stream)
            } catch (e: Exception) {
                atomicFile.failWrite(stream)
                throw e
            }
            written.value = snapshot
        }
    }

    /** The snapshot; null when there is none yet, it cannot be read, or it has another schema version. */
    fun read(): WidgetSnapshot? = try {
        val text = synchronized(lock) { String(atomicFile.readFully(), Charsets.UTF_8) }
        adapter.fromJson(text)?.takeIf { it.schemaVersion == WidgetSnapshot.CURRENT_SCHEMA_VERSION }?.also {
            // Moshi lets a null into a list; a widget must not meet one.
            it.birthdays.requireNoNulls()
            it.locator.villagers.requireNoNulls()
        }
    } catch (e: java.io.FileNotFoundException) {
        null
    } catch (e: Exception) {
        Log.w(TAG, "The widget snapshot could not be read", e)
        null
    }

    companion object {
        private const val TAG = "WidgetSnapshotStore"

        /** Persisted: never change it. */
        const val FILE_NAME = "widget-snapshot.json"

        private val lock = Any()
        private val written = MutableStateFlow<WidgetSnapshot?>(null)

        /** The last snapshot this process wrote; null before its first write (seed from [read]). */
        val lastWritten: StateFlow<WidgetSnapshot?> = written.asStateFlow()

        private val adapter by lazy {
            Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build().adapter(WidgetSnapshot::class.java)
        }

        /** The app's store. Not backed up: derived data, rebuilt on a restored device. */
        fun create(context: Context): WidgetSnapshotStore =
            WidgetSnapshotStore(File(context.applicationContext.noBackupFilesDir, FILE_NAME))
    }
}
