package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.activities.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-683: the launcher entry, over the merged manifest. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LauncherTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val packages = context.packageManager

    /** The old launcher's name: a shortcut pinned by version 6.1.2 names it. */
    private val alias = "com.pickledgames.stardewvalleyguide.activities.SplashActivity"

    private fun component(name: String) = ComponentName(context.packageName, name)

    @Test
    fun theLaunchIntentResolvesToTheOldName_andStartsTheShell() {
        val launch = checkNotNull(packages.getLaunchIntentForPackage(context.packageName)) { "no launcher entry" }
        assertEquals(alias, launch.component?.className)

        val info = packages.getActivityInfo(component(alias), 0)
        assertEquals(ShellActivity::class.java.name, info.targetActivity)
        assertTrue("the launcher starts it", info.exported)
    }

    @Test
    fun thereIsExactlyOneLauncherEntry() {
        val launchers = packages.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
            0,
        )
        assertEquals(listOf(alias), launchers.map { it.activityInfo.name })
    }

    /**
     * singleTop: a second start of the shell on top reuses it (its `onNewIntent`), so there are never two started
     * shells, and unlike singleTask a tap on the icon leaves Play's purchase sheet or the file picker standing.
     * adjustResize: the keyboard's height reaches the shell as an inset.
     */
    @Test
    fun theShellIsSingleTop_andResizesForTheKeyboard() {
        val shell = packages.getActivityInfo(ComponentName(context, ShellActivity::class.java), 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, shell.launchMode)
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            shell.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )
        assertEquals("the launch look", R.style.Theme_StardewShell, shell.themeResource)
    }

    @Test
    fun theOldScreensCannotBeStartedFromOutside() {
        val main = packages.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        assertFalse(main.exported)
        val viewers = packages.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).setPackage(context.packageName),
            PackageManager.MATCH_ALL,
        )
        assertFalse(viewers.any { it.activityInfo.name == MainActivity::class.java.name })
    }
}
