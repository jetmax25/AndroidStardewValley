package com.pickledgames.stardewvalleyguide.testing

import android.app.Activity
import androidx.test.core.app.ActivityScenario
import org.robolectric.RuntimeEnvironment

/**
 * The wide-window test setup (ASV-670; ASV-671 and ASV-672 use it too): Robolectric qualifiers for the window shapes
 * the shell's layouts differ on, and a way to change a running activity's window.
 */
object WideWindows {
    /** An 11-inch tablet in landscape: the split layout, with the wide sidebar. */
    const val TABLET = "w1194dp-h834dp-xhdpi"

    /** An unfolded foldable: the split layout, with the narrow sidebar. */
    const val FOLDABLE = "w673dp-h841dp-xhdpi"

    /** A phone in landscape: wide, but too short to split, so tabs. */
    const val PHONE_LANDSCAPE = "w915dp-h411dp-xhdpi"
}

/**
 * Gives the window the shape [qualifiers] name and re-creates the activity from its saved state, as a rotation, a fold
 * or a resized split screen does to an activity that does not handle configuration changes.
 */
fun <A : Activity> ActivityScenario<A>.resizeWindow(qualifiers: String) {
    RuntimeEnvironment.setQualifiers(qualifiers)
    recreate()
}
