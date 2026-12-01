package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Runs [edit] so that leaving the page cannot cancel it half-way: it starts at once (undispatched, so a Back press
 * queued behind the tap cannot cancel it before it starts) and runs [NonCancellable], so the composition's scope
 * being cancelled while the store writes does not drop the write. The screen's `rememberCoroutineScope` is only the
 * launcher. iOS writes synchronously on the main thread, so a tap's write always lands there.
 *
 * Moved here from `ui/villagers/VillagerRelationshipCards.kt` (ASV-170) by ASV-216, so [rememberToggleThenGoBack]
 * and every screen can share it.
 */
internal fun CoroutineScope.launchEdit(edit: suspend () -> Unit): Job =
    launch(start = CoroutineStart.UNDISPATCHED) { withContext(NonCancellable) { edit() } }

/**
 * A detail's "mark and go back" button action (iOS `onToggle(item)` then `popViewController`, as the Museum, Fish,
 * Cooking and Event details do at `034ccf35`): the returned function runs its write with [launchEdit] on [scope], then
 * calls [onDone] (go back). It acts **once per visit**: a remembered flag drops every later call, and a call while
 * the screen's lifecycle is below `RESUMED` (Back already pressed, the entry leaving) does nothing. Navigation keeps
 * a popped page composed and tappable through its exit fade, so without this a quick second tap would undo the
 * write and go back a second time, past the opener.
 *
 * The flag lives as long as the composition: a page reopened from its opener is a new visit and acts again.
 */
@Composable
fun rememberToggleThenGoBack(scope: CoroutineScope, onDone: () -> Unit): (edit: suspend () -> Unit) -> Unit {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val acted = remember { BooleanArray(1) }
    return remember(scope, onDone, lifecycle) {
        { edit ->
            if (!acted[0] && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                acted[0] = true
                scope.launchEdit(edit)
                onDone()
            }
        }
    }
}
