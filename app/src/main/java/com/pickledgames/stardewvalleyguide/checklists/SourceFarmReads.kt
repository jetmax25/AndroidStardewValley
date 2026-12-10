package com.pickledgames.stardewvalleyguide.checklists

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge

/**
 * The value a checklist source's shared flow (its current farm, `shareIn(scope, Eagerly, replay = 1)`) holds for a
 * write (ASV-537, BACKLOG 13.4.2): the value it replays now; with none yet, its first emission, waited for **only while
 * [scope] (the source's) is active**. Null when the scope is cancelled, before or during the wait, as with no farm.
 *
 * A source whose scope was cancelled before its first emission (a co-op player switch, which cancels the old player's
 * source scope, or a pop just after the tap) never replays, so `first()` alone suspended the write for ever; in
 * Perfection the caller held `PerfectionListModels.toggleLock`, which then blocked every later tick. A live source not
 * yet emitted (a write made just after the source was built) still waits for its farm, so that write lands.
 */
internal suspend fun <T : Any> SharedFlow<T?>.currentWhileActive(scope: CoroutineScope): T? {
    val replayed = replayCache
    if (replayed.isNotEmpty()) return replayed.last()
    val job = scope.coroutineContext[Job] ?: return first()
    if (!job.isActive) return null
    return merge(this, flow { job.join(); emit(null) }).first()
}
