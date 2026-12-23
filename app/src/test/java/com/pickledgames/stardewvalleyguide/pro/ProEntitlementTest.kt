package com.pickledgames.stardewvalleyguide.pro

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-600: the Pro entitlement over the shipped `is_pro` flag. iOS: `ProEntitlementTests.swift` (`034ccf35`);
 * `testEndingTheStreamRemovesItsObserver` does not apply (a `StateFlow` collector registers no observer).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ProEntitlementTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun theRuleIsThePurchaseAlone() {
        preferences.edit().putBoolean("is_pro", true).commit()
        assertTrue(ProEntitlement(preferences).isPro.value)
        preferences.edit().putBoolean("is_pro", false).commit()
        assertFalse(ProEntitlement(preferences).isPro.value)
    }

    @Test
    fun isProReadsThePurchasedFlagLive() {
        val entitlement = ProEntitlement(preferences)
        assertFalse(entitlement.isPro.value)
        preferences.edit().putBoolean("is_pro", true).commit()
        assertTrue("a purchase shows on the same value, with no rebuild", entitlement.isPro.value)
        preferences.edit().clear().commit()
        assertFalse("a cleared file is read again", entitlement.isPro.value)
    }

    @Test
    fun theFlowYieldsTheNewValueWhenTheFlagIsWritten() = runTest {
        val entitlement = ProEntitlement(preferences)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { entitlement.isPro.toList(seen) }
        preferences.edit().putBoolean("is_pro", true).commit()
        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun theFlowIsSilentUntilAWrite() = runTest {
        preferences.edit().putBoolean("is_pro", true).commit()
        val entitlement = ProEntitlement(preferences)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { entitlement.isPro.toList(seen) }
        preferences.edit().putBoolean("another_key", true).commit()
        assertEquals("only the current value", listOf(true), seen)
    }

    @Test
    fun aFlagWrittenByTheShippedAppReadsAsPro() {
        preferences.edit().putBoolean("is_pro", true).commit()
        assertTrue(ProEntitlement.get(context).isPro.value)
    }

    @Test
    fun theListenerSurvivesGarbageCollection() {
        val entitlement = ProEntitlement(preferences)
        System.gc()
        preferences.edit().putBoolean("is_pro", true).commit()
        assertTrue(entitlement.isPro.value)
    }

    /** The first read is held after it has seen `false`, while a grant on another thread notifies the listener. */
    @Test
    fun aGrantDuringTheFirstReadIsNotOverwritten() {
        val firstReadDone = CountDownLatch(1)
        val release = CountDownLatch(1)
        lateinit var listener: SharedPreferences.OnSharedPreferenceChangeListener
        var reads = 0
        val slow = object : SharedPreferences by preferences {
            override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) {
                listener = l
            }

            override fun getBoolean(key: String?, defValue: Boolean): Boolean {
                val value = preferences.getBoolean(key, defValue)
                if (reads++ == 0) {
                    firstReadDone.countDown()
                    release.await()
                }
                return value
            }
        }
        lateinit var entitlement: ProEntitlement
        val reader = thread { entitlement = ProEntitlement(slow) }
        firstReadDone.await()
        preferences.edit().putBoolean("is_pro", true).commit()
        val grant = thread { listener.onSharedPreferenceChanged(slow, "is_pro") }
        // Either the grant's read waits for the first one, or it has already finished.
        while (grant.state != Thread.State.BLOCKED && grant.state != Thread.State.TERMINATED) Thread.yield()
        release.countDown()
        reader.join()
        grant.join()
        assertTrue(entitlement.isPro.value)
    }

    @Test
    fun getKeepsOneInstancePerApplication() {
        val first = ProEntitlement.get(context)
        assertSame(first, ProEntitlement.get(ContextWrapper(context)))

        // Another application, as the next Robolectric test has: its own preferences, not the cached ones.
        preferences.edit().putBoolean("is_pro", true).commit()
        val next = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                context.getSharedPreferences("the next application's $name", mode)
        }
        val second = ProEntitlement.get(next)
        assertNotSame(first, second)
        assertFalse(second.isPro.value)
    }
}
