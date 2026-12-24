package com.pickledgames.stardewvalleyguide.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The layout rule (ASV-670): ports `SplitShellTests.testTheChooserGivesRegularTheSplitAndEverythingElseTheTabs` and the
 * chooser half of `SplitShellHostTests.testTheCompactHostIsTheTabLayout` (`034ccf35`), by window size instead of size
 * class.
 */
class ShellLayoutTest {

    private fun layout(width: Int, height: Int) = ShellLayoutChooser.layout(width, height)

    @Test
    fun theThreeTestWindows() {
        assertEquals(ShellLayout.SPLIT, layout(1194, 834))
        assertEquals(ShellLayout.SPLIT, layout(673, 841))
        assertEquals("a phone in landscape is too short", ShellLayout.TABS, layout(915, 411))
    }

    @Test
    fun theEdges() {
        assertEquals("one dp too narrow", ShellLayout.TABS, layout(599, 900))
        assertEquals("the smallest split", ShellLayout.SPLIT, layout(600, 480))
        assertEquals("one dp too short", ShellLayout.TABS, layout(600, 479))
    }

    @Test
    fun theSidebarWidensAt960() {
        assertEquals(240, ShellLayoutChooser.sidebarWidthDp(673))
        assertEquals(240, ShellLayoutChooser.sidebarWidthDp(959))
        assertEquals(320, ShellLayoutChooser.sidebarWidthDp(960))
        assertEquals(320, ShellLayoutChooser.sidebarWidthDp(1194))
    }
}
