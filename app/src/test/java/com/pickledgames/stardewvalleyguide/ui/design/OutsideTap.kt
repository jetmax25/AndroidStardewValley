package com.pickledgames.stardewvalleyguide.ui.design

import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import org.robolectric.shadows.ShadowDialog

/**
 * A tap outside everything the latest dialog draws, as Android delivers it to the dialog's window: a dialog that
 * dismisses on an outside tap closes. Call on the UI thread.
 */
internal fun tapOutsideTheDialog() {
    val dialog = checkNotNull(ShadowDialog.getLatestDialog()) { "no dialog" }
    check(dialog.isShowing) { "the dialog is not showing" }
    val now = SystemClock.uptimeMillis()
    for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
        val event = MotionEvent.obtain(now, now, action, -10f, -10f, 0)
        dialog.dispatchTouchEvent(event)
        event.recycle()
    }
}

/**
 * As on a phone being touched. Robolectric starts outside touch mode, where Android hands a new window's first
 * focusable view the focus by itself, so a test of a field's focus on open would pass without the app asking for it.
 */
internal fun useTouchMode() = InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
