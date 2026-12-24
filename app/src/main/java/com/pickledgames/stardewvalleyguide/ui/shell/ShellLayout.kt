package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Activity
import android.os.Build
import kotlin.math.roundToInt

/**
 * Which root the shell shows: the wooden tab strip under the screens, or a sidebar beside them (ASV-670).
 * iOS: `ShellLayout`, `Packages/AppShell/Sources/AppShell/SplitShell.swift:10-12` at `034ccf35`.
 */
enum class ShellLayout { TABS, SPLIT }

/**
 * The one rule for the root, from the **window's** size in dp (never the screen's), so split screen, a fold and a
 * display-size setting are followed. iOS splits on a regular width; Android also asks for height, as a phone in
 * landscape is wide but too short for a sidebar beside the screens.
 */
object ShellLayoutChooser {
    const val MINIMUM_WIDTH_DP = 600
    const val MINIMUM_HEIGHT_DP = 480

    /** From this width the sidebar is [WIDE_SIDEBAR_DP] wide. */
    const val WIDE_WIDTH_DP = 960
    const val WIDE_SIDEBAR_DP = 320
    const val SIDEBAR_DP = 240

    fun layout(widthDp: Int, heightDp: Int): ShellLayout =
        if (widthDp >= MINIMUM_WIDTH_DP && heightDp >= MINIMUM_HEIGHT_DP) ShellLayout.SPLIT else ShellLayout.TABS

    /** The sidebar's width in a window [widthDp] wide, in the split layout. */
    fun sidebarWidthDp(widthDp: Int): Int = if (widthDp >= WIDE_WIDTH_DP) WIDE_SIDEBAR_DP else SIDEBAR_DP
}

/**
 * The width the shell's sidebar takes from this activity's window, 0 where the shell draws tabs: for what has to size
 * itself to the content area before it is composed (the ad banner).
 */
internal fun Activity.shellSidebarWidthDp(): Int {
    val (width, height) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.bounds.let { it.width() to it.height() }
    } else {
        resources.displayMetrics.let { it.widthPixels to it.heightPixels }
    }
    val density = resources.displayMetrics.density
    val widthDp = (width / density).roundToInt()
    return when (ShellLayoutChooser.layout(widthDp, (height / density).roundToInt())) {
        ShellLayout.TABS -> 0
        ShellLayout.SPLIT -> ShellLayoutChooser.sidebarWidthDp(widthDp)
    }
}
