package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.StardewApp
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
     * ASV-702: the manifest names the icon, and the files the release ships (a debug build overlays its own) are the
     * art compared with iOS's `AppIcon`, at 48 dp in each of the five densities. A new icon changes these hashes.
     * Reads files and the manifest; no screen.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theShippedLauncherIcon_isTheKnownArtAtEveryDensity() {
        assertEquals(R.mipmap.ic_launcher, packages.getApplicationInfo(context.packageName, 0).icon)
        val shipped = listOf(
            Triple("mdpi", 48,
                "2503e2c65a79ae0eabafc47f80cfc9d39d61869cec69cfedb0dac7fba1f993f4"),
            Triple("hdpi", 72,
                "e88255afd80dc8d427b991434a9a1535b74bd93d67f1b0e6ffa578e1d0584d6e"),
            Triple("xhdpi", 96,
                "064e9035a90a1b28d5cf3a2ef9294af8659a679e69e8d6fce87e1f7acf3a3e35"),
            Triple("xxhdpi", 144,
                "b3ced12b5f336ff72e083988e3535b3045fcd5aa5539e2d3b11deeab5c9dd1bf"),
            Triple("xxxhdpi", 192,
                "2efe98f456d4d78cf6451f5ff260457badf2b5c5eb6a1a85893cd0b9a1bd6b45"),
        )
        for ((density, side, sha256) in shipped) {
            val file = File("src/main/res/mipmap-$density/ic_launcher.png")
            val art = checkNotNull(BitmapFactory.decodeFile(file.path)) { "no art at $file" }
            assertEquals(density, side to side, art.width to art.height)
            val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            assertEquals(density, sha256, digest.joinToString("") { "%02x".format(it) })
        }
    }
}
