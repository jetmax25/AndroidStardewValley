package com.pickledgames.stardewvalleyguide.reminders

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReminderPreferencesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
    }

    @Test
    fun preferencesUseTheRemindersPrefixAndDefaultToOffAt1900WithEveryCategoryOn() {
        val store = ReminderPreferences.create(context)
        assertEquals(ReminderSettings(isEnabled = false, disabled = emptySet(), minutesAfterMidnight = 1140), store.load())

        store.save(ReminderSettings(isEnabled = true, disabled = setOf(ReminderCategory.FESTIVALS), minutesAfterMidnight = 8 * 60))
        assertEquals(
                ReminderSettings(isEnabled = true, disabled = setOf(ReminderCategory.FESTIVALS), minutesAfterMidnight = 480),
                store.load()
        )
        assertEquals(
                mapOf(
                        "reminders.enabled" to true, "reminders.time" to 480, "reminders.birthdays" to true,
                        "reminders.festivals" to false, "reminders.travelingCart" to true,
                        "reminders.queenOfSauce" to true, "reminders.todos" to true,
                ),
                preferences.all
        )
    }

    @Test
    fun minutesAreClampedToOneDay() {
        assertEquals(0, ReminderSettings(minutesAfterMidnight = -5).minutesAfterMidnight)
        assertEquals(1439, ReminderSettings(minutesAfterMidnight = 1440).minutesAfterMidnight)
        preferences.edit().putInt("reminders.time", 5000).commit()
        assertEquals(1439, ReminderPreferences(preferences).load().minutesAfterMidnight)
    }
}
