package com.pickledgames.stardewvalleyguide.ads

import android.app.Activity
import android.app.Application
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** ASV-605: UMP's privacy options behind More's Privacy row (iOS `UMPPrivacyOptions`, `034ccf35`). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class UmpPrivacyOptionsTest {

    private val sdk = FakeAdSdk()
    private val presenter = UmpPrivacyOptions(sdk)
    private val activity: Activity = Robolectric.buildActivity(Activity::class.java).get()
    private val results = mutableListOf<Throwable?>()

    private fun present() = presenter.present(activity) { results += it }

    @Test
    fun itIsRequiredOnlyWhenUmpSaysSo() {
        assertFalse(presenter.isRequired)

        sdk.privacyOptionsRequired = true

        assertTrue(presenter.isRequired)
    }

    @Test
    fun aDoubleTapShowsOneForm_andItCanBeOpenedAgainOnceClosed() {
        present()
        present()
        assertEquals(1, sdk.privacyForms.size)
        assertEquals(emptyList<Throwable?>(), results)

        sdk.privacyForms.single()(null)
        present()

        assertEquals(listOf<Throwable?>(null), results)
        assertEquals(2, sdk.privacyForms.size)
    }

    @Test
    fun aFormErrorReachesTheCaller() {
        val error = IllegalStateException("UMP 1")
        present()

        sdk.privacyForms.single()(error)

        assertSame(error, results.single())
    }

    @Test
    fun aBrokenSdkReportsAnErrorAndDoesNotStickShut() {
        sdk.broken = true
        present()
        assertNotNull(results.single())

        sdk.broken = false
        present()

        assertEquals(1, sdk.privacyForms.size)
    }

    @Test
    fun aCallOffTheMainThreadPresentsOnIt() {
        Thread { present() }.apply { start(); join() }
        assertEquals("not yet", 0, sdk.privacyForms.size)

        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(listOf(Looper.getMainLooper().thread), sdk.privacyThreads)
        assertNull(results.firstOrNull())
    }
}
