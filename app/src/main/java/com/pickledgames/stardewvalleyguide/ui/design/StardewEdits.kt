package com.pickledgames.stardewvalleyguide.ui.design

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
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
 * How a page's own "go back" pops the stack it stands on, where asking the activity would answer for another one: the
 * shell sets it for the content column while a detail column is open (ASV-671). Null everywhere else.
 */
val LocalPageBack = staticCompositionLocalOf<(() -> Unit)?> { null }

/** A page's own "go back": [LocalPageBack] where set, else the activity's back dispatcher (the shell's NavHost). */
@Composable
fun rememberPageBack(): () -> Unit {
    val page = LocalPageBack.current
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(page, dispatcher) { page ?: { dispatcher?.onBackPressed(); Unit } }
}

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
 * the screen's lifecycle is below `RESUMED` does nothing, as `dropUnlessResumed` does: that covers a tap after Back
 * was pressed (the entry leaving) and also a tap during the page's own enter fade (the entry not yet resumed).
 * Navigation keeps a popped page composed and tappable through its exit fade, so without this a quick second tap
 * would undo the write and go back a second time, past the opener.
 *
 * "Once per visit" assumes [onDone] leaves the page: the flag lives as long as the composition, so a caller whose
 * [onDone] stays on the page gets one action for the rest of its life. A page reopened from its opener is a new
 * composition, a new visit, and acts again.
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

/**
 * A button's plain "go back" (iOS `popViewController` / `dismiss`), the go-back half of [rememberToggleThenGoBack]
 * (ASV-543, BACKLOG 13.1.3 and 14.2.1): the returned function calls [onBack] **once per visit**. A remembered flag drops
 * every call after the first, and a call while the screen's lifecycle is below `RESUMED` does nothing (the entry
 * leaving after Back, or its own enter fade). UIKit stops a popped controller's buttons at once; Navigation keeps a
 * popped page composed and tappable through its exit fade, so without this a quick second tap on Cancel or Done would
 * go back a second time, past the opener.
 *
 * Callers: the farm editor's Cancel (`ui/farm/FarmEditorScreen.kt`, through its Submit's helper so the two share one
 * visit) and Import from Save's Cancel and Done (`ui/saveimport/SaveImportRoutes.kt`, the model's `onFinished`). As
 * for [rememberToggleThenGoBack], [onBack] must leave the page, and a page reopened from its opener is a new visit.
 */
@Composable
fun rememberGoBackOnce(onBack: () -> Unit): () -> Unit {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val acted = remember { BooleanArray(1) }
    return remember(onBack, lifecycle) {
        {
            if (!acted[0] && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                acted[0] = true
                onBack()
            }
        }
    }
}
