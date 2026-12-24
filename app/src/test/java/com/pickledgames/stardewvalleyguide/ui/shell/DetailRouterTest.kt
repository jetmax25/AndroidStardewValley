package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-671: ports of iOS `ShellDetailRoutingTests.swift` at `034ccf35` over [DetailRouter]. */
@RunWith(RobolectricTestRunner::class) // The routes encode their arguments with android.net.Uri.
@Config(application = android.app.Application::class, sdk = [35])
class DetailRouterTest {

    /** iOS `testTheRouterPutsOnlyVillagerItemAndBundleBesideTheListOnTheSplitShell`: all 32 combinations. */
    @Test
    fun onlyVillagerItemAndBundleGoBesideTheListOnTheSplitShell() {
        val columned = mutableListOf<ShellDetailKind>()
        var combinations = 0
        for (kind in ShellDetailKind.entries + null) {
            for (layout in ShellLayout.entries) {
                for (origin in ShellDetailOrigin.entries) {
                    for (available in listOf(true, false)) {
                        combinations++
                        val route = DetailRouter.route(kind, layout, origin, available)
                        val expected = kind != null && layout == ShellLayout.SPLIT &&
                            origin == ShellDetailOrigin.CONTENT && available
                        assertEquals(
                            "$kind $layout $origin $available",
                            if (expected) ShellDetailRoute.SHOW_IN_DETAIL_COLUMN else ShellDetailRoute.PUSH,
                            route,
                        )
                        if (expected) columned += kind!!
                    }
                }
            }
        }
        assertEquals(32, combinations)
        assertEquals(ShellDetailKind.entries, columned)
    }

    @Test
    fun theKindComesFromTheRoute() {
        for (tab in ShellTab.entries) {
            assertEquals(ShellDetailKind.ITEM, DetailRouter.kind(ShellRoutes.item(tab, "(O)24")))
            assertEquals(ShellDetailKind.VILLAGER, DetailRouter.kind(ShellRoutes.villager(tab, "Abigail")))
            assertEquals(ShellDetailKind.BUNDLE, DetailRouter.kind(CommunityCenterRoutes.bundle(tab, "Spring Crops Bundle")))
            assertEquals(ShellDetailKind.BUNDLE, DetailRouter.kind(CommunityCenterRoutes.standardBundle(tab, "A/B")))
            listOf(
                tab.rootRoute,
                ShellRoutes.villagerList(tab),
                ShellRoutes.villagerSchedule(tab, "Abigail"),
                ShellRoutes.villagerEvents(tab, "Abigail"),
                ShellRoutes.event(tab, "1"),
                ShellRoutes.children(tab),
                ShellRoutes.comingSoon(tab, "Locked"),
                CropsRoutes.fruitItem(tab, "628") + "/x",
                ProRoutes.pro(tab),
            ).forEach { assertNull(it, DetailRouter.kind(it)) }
        }
        assertNull(DetailRouter.kind("detail/empty"))
    }

    /** Two 320 dp columns beside the sidebar: a tablet has them, an unfolded foldable has not. */
    @Test
    fun theColumnNeedsTwoColumnsBesideTheSidebar() {
        fun width(qualifiers: String) = qualifiers.substringAfter('w').substringBefore("dp").toInt()
        assertTrue(DetailRouter.columnAvailable(width(WideWindows.TABLET)))
        assertFalse(DetailRouter.columnAvailable(width(WideWindows.FOLDABLE)))
        // The sidebar is 320 dp from 960 dp of window: 960 - 320 = 640.
        assertTrue(DetailRouter.columnAvailable(960))
        assertFalse(DetailRouter.columnAvailable(959 - 80))
        assertTrue("240 dp sidebar", DetailRouter.columnAvailable(880))
        assertFalse(DetailRouter.columnAvailable(879))
    }
}
