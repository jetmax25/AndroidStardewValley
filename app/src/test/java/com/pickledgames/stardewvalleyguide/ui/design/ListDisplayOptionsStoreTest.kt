package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-165: list display options persist per list id, in iOS's JSON form, keeping keys this build does not know. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ListDisplayOptionsStoreTest {

    private lateinit var context: Context
    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun villagersExtra_readBackByNewStore_friendshipUntouched() {
        val store = ListDisplayOptionsStore.create(context)
        val friendshipBefore = store.options("friendship")
        store.save(ListDisplayOptions().withExtra("romance", "romanceable"), "villagers")

        val reread = ListDisplayOptionsStore.create(context)
        assertEquals("romanceable", reread.options("villagers").extras["romance"])
        assertEquals(friendshipBefore, reread.options("friendship"))
        assertFalse(preferences.contains("friendship"))
        assertEquals(setOf("villagers"), preferences.all.keys)
    }

    @Test
    fun roundTrip_everyField() {
        val store = ListDisplayOptionsStore(preferences)
        val options = ListDisplayOptions(
            sort = ListSort.ALPHABETICAL,
            showCompleted = false,
            extras = mapOf(TrackerListState.RELEVANT_NOW_EXTRA to TrackerListState.RELEVANT_NOW_OFF, "needsAttention" to "on"),
        )
        store.save(options, "friendship")
        assertEquals(options, ListDisplayOptionsStore(preferences).options("friendship"))
    }

    @Test
    fun savedJson_isIosForm() {
        ListDisplayOptionsStore(preferences).save(ListDisplayOptions().withExtra("romance", "romanceable"), "villagers")
        val json = JSONObject(preferences.getString("villagers", null)!!)
        assertEquals("inGame", json.getString("sort"))
        assertTrue(json.getBoolean("showCompleted"))
        assertEquals("romanceable", json.getJSONObject("extras").getString("romance"))
    }

    @Test
    fun iosEncodedEntry_decodes() {
        preferences.edit()
            .putString("events", """{"sort":"alphabetical","showCompleted":false,"extras":{"relevantNow":"off"}}""")
            .commit()
        val options = ListDisplayOptionsStore(preferences).options("events")
        assertEquals(ListSort.ALPHABETICAL, options.sort)
        assertFalse(options.showCompleted)
        assertFalse(TrackerListState.relevantNow(options))
    }

    @Test
    fun unknownKeys_keptOnSave() {
        preferences.edit()
            .putString("gifts", """{"sort":"inGame","showCompleted":true,"extras":{"future":"x"},"newerField":42}""")
            .commit()
        val store = ListDisplayOptionsStore(preferences)
        val read = store.options("gifts")
        assertEquals("x", read.extras["future"])

        store.save(read.copy(sort = ListSort.ALPHABETICAL), "gifts")
        val json = JSONObject(preferences.getString("gifts", null)!!)
        assertEquals(42, json.getInt("newerField"))
        assertEquals("alphabetical", json.getString("sort"))
        assertEquals("x", json.getJSONObject("extras").getString("future"))
    }

    @Test
    fun brokenEntry_givesFallback() {
        val fallback = ListDisplayOptions(sort = ListSort.ALPHABETICAL)
        val store = ListDisplayOptionsStore(preferences)
        for (broken in listOf("not json", """{"sort":"byHearts","showCompleted":true,"extras":{}}""", """{"sort":"inGame"}""")) {
            preferences.edit().putString("events", broken).commit()
            assertEquals(broken, fallback, store.options("events", fallback))
        }
        assertEquals(fallback, store.options("never-saved", fallback))
    }

    @Test
    fun withExtra_nullRemovesKey() {
        val off = ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF)
        assertFalse(TrackerListState.relevantNow(off))
        val on = off.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, null)
        assertNull(on.extras[TrackerListState.RELEVANT_NOW_EXTRA])
        assertTrue(TrackerListState.relevantNow(on))
    }

    @Test
    fun observe_emitsOwnListOnly() = runTest(UnconfinedTestDispatcher()) {
        val store = ListDisplayOptionsStore(preferences)
        assertEquals(ListDisplayOptions(), store.observe("villagers").first())

        val seen = mutableListOf<ListDisplayOptions>()
        val job = launch { store.observe("villagers").take(2).toList(seen) }
        store.save(ListDisplayOptions(sort = ListSort.ALPHABETICAL), "birthdays")
        store.save(ListDisplayOptions().withExtra("romance", "romanceable"), "villagers")
        job.join()

        assertEquals(listOf(ListDisplayOptions(), ListDisplayOptions().withExtra("romance", "romanceable")), seen)
    }
}
