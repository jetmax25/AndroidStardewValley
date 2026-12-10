package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

/**
 * A coroutine scope for a model built in `remember(keys…)` (ASV-537, BACKLOG 13.4.1): a child of the composition's
 * scope ([rememberCoroutineScope]), cancelled when any of [keys] changes (the model built for the old keys stops
 * collecting at once) or when it leaves the composition.
 *
 * A co-op root builds its model on `rememberKeyedScope(source, deps)`, the keys of the model's own `remember` (the
 * Achievements list adds `tab`): a player switch hands the screen a new source, the root builds a new model, and the
 * old model's collectors end with its scope instead of running on the screen's scope until the root leaves. Writes still go through `launchEdit` on the screen's own `rememberCoroutineScope()` (DECISIONS A13),
 * so a switch never cancels a write.
 */
@Composable
fun rememberKeyedScope(vararg keys: Any?): CoroutineScope {
    val parent = rememberCoroutineScope()
    return remember(*keys) { KeyedScope(parent) }.scope
}

/** The remembered holder of one keys' scope: forgotten (keys changed, or the content left) or abandoned, it cancels it. */
private class KeyedScope(parent: CoroutineScope) : RememberObserver {
    val scope: CoroutineScope = CoroutineScope(parent.coroutineContext + Job(parent.coroutineContext[Job]))

    override fun onRemembered() = Unit

    override fun onForgotten() = scope.cancel()

    override fun onAbandoned() = scope.cancel()
}
