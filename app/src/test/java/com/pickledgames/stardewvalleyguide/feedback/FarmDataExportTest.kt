package com.pickledgames.stardewvalleyguide.feedback

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.LegacyUnmappedEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import kotlin.random.Random

/** ASV-711: every farm, as the iPhone export writes it, within the inbox's limit. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmDataExportTest {
    @get:Rule
    val room = RoomTestDb()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("farm-export-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

    /** As the reading tool does it: raw DEFLATE, then JSON. */
    @Suppress("UNCHECKED_CAST")
    private fun read(bytes: ByteArray): Map<String, Any?> {
        val text = InflaterInputStream(bytes.inputStream(), Inflater(true)).readBytes()
        return JsonReader.of(Buffer().write(text)).readJsonValue() as Map<String, Any?>
    }

    @Test
    fun holdsEveryFarmWithItsProgress() = runBlocking {
        val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        val beach = room.db.getFarmDao().insertFarm(Farm("Beach 🦑", FarmType.Beach))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, beach).commit()
        store.updateContext(beach) { it.copy(day = 12, year = 3) }
        store.setCompleted(beach, "fish", "(O)151", true)
        store.setText(beach, "crafting", "n1", "sell squid", playerId = "77")

        val export = store.exportFarmData()
        assertEquals(beach, export.currentFarmId)
        assertEquals(false, export.isUnsaved)
        val data = read(export.compressed()!!)

        assertEquals(1.0, data["version"])
        assertEquals(beach.toString(), data["currentFarmID"])
        assertEquals(emptyList<String>(), data["omittedFarmIDs"])
        val farms = data["farms"] as List<*>
        assertEquals(listOf(home.toString(), beach.toString()), farms.map { (it as Map<*, *>)["id"] })
        val farm = farms[1] as Map<*, *>
        assertEquals("Beach 🦑", farm["name"])
        val saved = farm["context"] as Map<*, *>
        assertEquals(listOf(12.0, 3.0), listOf(saved["day"], saved["year"]))
        assertEquals(
            setOf(
                mapOf("domain" to "fish", "id" to "(O)151", "completed" to true),
                mapOf("domain" to "crafting", "id" to "n1", "playerID" to "77", "completed" to false, "text" to "sell squid"),
            ),
            (farm["entries"] as List<*>).toSet(),
        )
    }

    @Test
    fun withNoFarmItIsStillReadable() = runBlocking {
        val data = read(store.exportFarmData().compressed()!!)
        assertEquals("", data["currentFarmID"])
        assertEquals(emptyList<Any>(), data["farms"])
    }

    @Test
    fun tooLargeLeavesOutOtherFarmsAndNeverTheCurrentOne() {
        fun record(id: Long, letters: Int) = FarmDataExport.FarmRecord(
            // Random letters, so compression cannot hide the size.
            Farm(String(CharArray(letters) { 'a' + Random(it + id * 99_991).nextInt(26) }), FarmType.Standard, id = id),
            emptyList(),
            listOf(LegacyUnmappedEntry(1, id, "fishes", "Old Fish")),
        )
        val export = FarmDataExport(2, listOf(record(1, 100), record(2, 4_000), record(3, 4_000)), isUnsaved = true)
        val whole = export.compressed()!!.size

        val bytes = export.compressed(whole - 1)!!

        assertTrue(bytes.size < whole)
        val data = read(bytes)
        assertEquals(listOf("3"), data["omittedFarmIDs"])
        assertEquals(true, data["isUnsaved"])
        val kept = data["farms"] as List<*>
        assertEquals(listOf("1", "2"), kept.map { (it as Map<*, *>)["id"] })
        assertEquals(listOf(mapOf("column" to "fishes", "id" to "Old Fish")), (kept[0] as Map<*, *>)["legacy"])
        assertNull(export.compressed(500))
    }
}
