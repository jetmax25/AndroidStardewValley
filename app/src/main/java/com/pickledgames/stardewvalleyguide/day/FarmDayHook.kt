package com.pickledgames.stardewvalleyguide.day

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one "farm day changed / app backgrounded" hook (iOS `AppShellDayHook.swift` at `034ccf35`). Whatever must follow
 * the farm's day off screen subscribes here: reminders, and the widget snapshot (ASV-624). One per process ([get]).
 *
 * Each subscriber's work runs in [scope], off the main thread, one run at a time; a run queued behind a newer one is
 * skipped, since the newer one reads the later state (iOS `reminderGeneration`).
 */
class FarmDayHook(private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)) {

    enum class Reason { LAUNCHED, FARM_CHANGED, BACKGROUNDED, PRO_CHANGED, WIDGET_ADDED }

    private class Subscriber(val run: suspend (Reason) -> Unit) {
        val lock = Mutex()
        val newest = AtomicInteger()
    }

    private val subscribers = CopyOnWriteArrayList<Subscriber>()

    /** Adds [subscriber]; it hears every later firing that no newer one overtakes. */
    fun subscribe(subscriber: suspend (Reason) -> Unit) {
        subscribers += Subscriber(subscriber)
    }

    /** Queues every subscriber for [reason]. */
    fun fire(reason: Reason) {
        for (subscriber in subscribers) {
            val generation = subscriber.newest.incrementAndGet()
            scope.launch {
                subscriber.lock.withLock {
                    if (generation != subscriber.newest.get()) return@withLock
                    try {
                        subscriber.run(reason)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "A subscriber failed for $reason", e)
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "FarmDayHook"

        private var cached: Pair<Context, FarmDayHook>? = null

        /** Seam for tests: how a process's hook is made. */
        @VisibleForTesting
        var create: () -> FarmDayHook = { FarmDayHook() }

        /**
         * The process's hook. Keyed on the application instance, of which a process has one, so a Robolectric test (a
         * new application each) gets its own.
         */
        @Synchronized
        fun get(context: Context): FarmDayHook {
            val application = context.applicationContext
            cached?.let { (owner, hook) -> if (owner === application) return hook }
            return create().also { cached = application to it }
        }
    }
}
