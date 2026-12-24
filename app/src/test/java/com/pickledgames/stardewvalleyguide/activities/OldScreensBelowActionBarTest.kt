package com.pickledgames.stardewvalleyguide.activities

import android.graphics.Insets
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import androidx.recyclerview.widget.RecyclerView
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.fragments.EditFarmDialogFragment
import com.pickledgames.stardewvalleyguide.fragments.EditFarmsFragment
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * ASV-341: since `targetSdkVersion 35` the old screens draw edge to edge. AppCompat's decor action bar then pads
 * itself below the status bar but leaves the old content at the top of the window, under the bar: the Checklists
 * section tabs sat behind it, and on Edit Farms the first farm row was hidden and a tap on it hit the bar.
 *
 * Robolectric hands a window no system-bar insets, so this test injects a status bar and a navigation bar the way an
 * API 35 phone does. Without them the old layout already looks right and the test proves nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = OldScreensBelowActionBarTest.NoAdsStardewApp::class, sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class OldScreensBelowActionBarTest {

    /** The real app, minus the Mobile Ads SDK start (the activity's banner stays unloaded either way). */
    class NoAdsStardewApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        override fun initializeAds() = Unit

        override fun adSdk(): AdSdk = NoAdSdk
    }

    private lateinit var controller: ActivityController<MainActivity>
    private val activity: MainActivity get() = controller.get()

    @Before
    fun launch() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        injectSystemBars()
    }

    @After
    fun close() {
        controller.pause().stop().destroy()
        idle()
    }

    @Test
    fun checklistsHeader_isBelowTheActionBar() {
        activity.changeTab(MainActivity.CHECKLISTS)
        idle()

        assertTopBelowActionBar(R.id.checklists_tab_layout, "Checklists section tabs")
    }

    @Test
    fun friendshipsSubTabs_areBelowTheActionBar() {
        // Friendships is the first tab, open at launch.
        assertTopBelowActionBar(R.id.friendships_tab_layout, "Friendships Villagers / Gifts / Birthdays tabs")
    }

    private fun assertTopBelowActionBar(id: Int, what: String) {
        val view = activity.findViewById<View>(id)
        assertTrue("the $what are on screen", view.isShown)
        val barBottom = actionBarBottom()
        val top = screenRect(view).top
        assertTrue("$what top $top must be at or below the action bar bottom $barBottom", top >= barBottom)
    }

    @Test
    fun editFarms_firstRowIsBelowTheActionBar_andATapOnItOpensTheEditDialog() {
        activity.changeTab(MainActivity.CHECKLISTS)
        idle()
        activity.pushFragment(EditFarmsFragment.newInstance())
        val firstRow = awaitFirstFarmRow()

        val barBottom = actionBarBottom()
        val row = screenRect(firstRow)
        assertTrue("first farm row top ${row.top} must be at or below the action bar bottom $barBottom",
                row.top >= barBottom)

        // A finger on the row's centre, sent through the window as a real tap would be: under the bar, the
        // action bar container takes the touch and the row never hears it.
        tapWindowAt(row.centerX(), row.centerY())
        idle()
        assertNotNull("a tap on the first farm row opens the Edit Farm dialog",
                activity.supportFragmentManager.findFragmentByTag(EditFarmDialogFragment.TAG))
    }

    /** A status bar and a gesture navigation bar, sized as on a 411x891dp xxhdpi phone (24dp, 48dp). */
    private fun injectSystemBars() {
        val insets = WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, STATUS_BAR_PX, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, NAVIGATION_BAR_PX))
                .setVisible(WindowInsets.Type.statusBars(), true)
                .setVisible(WindowInsets.Type.navigationBars(), true)
                .build()
        val decor = activity.window.decorView
        // Every later layout pass re-dispatches the window's (zero) insets, so the decor swaps in the phone's
        // insets on each dispatch instead of receiving them once.
        decor.setOnApplyWindowInsetsListener { view, _ -> view.onApplyWindowInsets(insets) }
        decor.requestApplyInsets()
        idle()
    }

    private fun actionBarBottom(): Int {
        val bar = activity.findViewById<View>(androidx.appcompat.R.id.action_bar_container)
        assertTrue("the action bar is shown", bar.isShown && bar.height > 0)
        return screenRect(bar).bottom
    }

    private fun awaitFirstFarmRow(): View {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            idle()
            val list = activity.findViewById<RecyclerView>(R.id.edit_farms_recycler_view)
            val row = list?.takeIf { it.isShown }?.findViewHolderForAdapterPosition(0)?.itemView
            if (row != null && row.height > 0) return row
            Thread.sleep(20)
        }
        throw AssertionError("Edit Farms never listed a farm")
    }

    private fun tapWindowAt(x: Int, y: Int) {
        val decor = activity.window.decorView
        val window = IntArray(2).also { decor.getLocationOnScreen(it) }
        val now = SystemClock.uptimeMillis()
        val localX = (x - window[0]).toFloat()
        val localY = (y - window[1]).toFloat()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, localX, localY, 0)
        val up = MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, localX, localY, 0)
        decor.dispatchTouchEvent(down)
        decor.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }

    private fun screenRect(view: View): Rect {
        val at = IntArray(2).also { view.getLocationOnScreen(it) }
        return Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private companion object {
        const val STATUS_BAR_PX = 72
        const val NAVIGATION_BAR_PX = 144
    }
}
