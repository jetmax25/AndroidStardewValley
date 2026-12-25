package com.pickledgames.stardewvalleyguide.ui.shell

import android.graphics.BitmapFactory
import org.robolectric.annotation.GraphicsMode
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.StardewApp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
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

    /**
     * The second shell Android adds when the icon is tapped over a task a link started, with the file picker up: it
     * finishes before it builds anything. A launch at the task's root, or one with no `NEW_TASK`, builds the shell.
     */
    @Test
    fun aLauncherStartOverARunningShell_finishesAtOnce() {
        var built = 0
        ShellActivity.farmStoreProvider = { built++; error("the shell was built") }
        try {
            val launch = checkNotNull(packages.getLaunchIntentForPackage(context.packageName))
                .setClass(context, ShellActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val duplicate = Robolectric.buildActivity(ShellActivity::class.java, launch)
            shadowOf(duplicate.get()).setIsTaskRoot(false)
            duplicate.create()
            assertTrue(duplicate.get().isFinishing)
            assertEquals(0, built)
            duplicate.destroy()

            val inAnotherTask = Intent(launch).apply { flags = 0 }
            listOf(launch to true, inAnotherTask to false).forEach { (intent, root) ->
                val first = Robolectric.buildActivity(ShellActivity::class.java, intent)
                shadowOf(first.get()).setIsTaskRoot(root)
                assertThrows(IllegalStateException::class.java) { first.create() }
            }
            assertEquals(2, built)
        } finally {
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
        }
    }

    /**
     * A `stardewguide` link sent with `NEW_TASK` to a shell that is not the task's root (a launcher duplicate is the
     * only start that leaves at once): it builds the shell, or the link would be lost.
     */
    @Test
    fun aLinkStartOverARunningShell_isNotSwallowed() {
        var built = 0
        ShellActivity.farmStoreProvider = { built++; error("the shell was built") }
        try {
            val link = Intent(Intent.ACTION_VIEW, Uri.parse("stardewguide://today"))
                .setClass(context, ShellActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val second = Robolectric.buildActivity(ShellActivity::class.java, link)
            shadowOf(second.get()).setIsTaskRoot(false)
            assertThrows(IllegalStateException::class.java) { second.create() }
            assertEquals(1, built)
            assertFalse(second.get().isFinishing)
        } finally {
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
        }
    }
    /**
     * ASV-702: the manifest names the icon, and the shipped art (the release's, which a debug build overlays with its
     * own) is there at each of the five densities, at 48 dp, and is not one flat colour.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theShippedLauncherIcon_isDrawnAtEveryDensity() {
        assertEquals(R.mipmap.ic_launcher, packages.getApplicationInfo(context.packageName, 0).icon)
        for ((density, side) in listOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)) {
            val file = File("src/main/res/mipmap-$density/ic_launcher.png")
            val art = checkNotNull(BitmapFactory.decodeFile(file.path)) { "no art at $file" }
            assertEquals(density, side to side, art.width to art.height)
            val colours = (0 until side step 4).flatMap { x -> (0 until side step 4).map { y -> art.getPixel(x, y) } }
            assertTrue("$density is flat", colours.distinct().size > 8)
        }
    }
}
