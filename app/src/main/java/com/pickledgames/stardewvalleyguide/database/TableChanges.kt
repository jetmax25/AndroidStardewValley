package com.pickledgames.stardewvalleyguide.database

import androidx.room.InvalidationTracker
import androidx.room.RoomDatabase
import io.reactivex.Observable

/** The tables that hold a farm and its checklist progress: what the old screens' `FarmRepository` caches (ASV-104). */
val FARM_TABLES = arrayOf("Farm", "tracker_progress", "legacy_unmapped")

/**
 * Emits once each time Room reports a committed write to any of [tables] (Room's `InvalidationTracker`, on its own
 * thread; several writes close together may arrive as one emission). The observer is added on subscribe, on the
 * subscribing thread, and removed on dispose. Never errors or completes.
 */
fun RoomDatabase.tableChanges(vararg tables: String = FARM_TABLES): Observable<Unit> = Observable.create { emitter ->
    val observer = object : InvalidationTracker.Observer(arrayOf(*tables)) {
        override fun onInvalidated(tables: Set<String>) {
            if (!emitter.isDisposed) emitter.onNext(Unit)
        }
    }
    invalidationTracker.addObserver(observer)
    emitter.setCancellable { invalidationTracker.removeObserver(observer) }
}
