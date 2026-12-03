package com.pickledgames.stardewvalleyguide.notes

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * ASV-426: [NotesStore] over a Room [FarmStore]: the note-only case of iOS `NotesTodosStoreTests`
 * (`NotesTodosStoreTests.swift` at `034ccf35`) by name, the stored bytes and the notes' lock. The cases that cover
 * both stores are in [TodoStoreTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NotesStoreTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("notes-store-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val ids = ArrayDeque((1..20).map { "00000000-0000-0000-0000-%012d".format(it) })
    private var clock = Instant.ofEpochMilli(1_800_000_000_750)

    private fun notes() = NotesStore(store, farm, now = { clock }, newId = { ids.removeFirst() })
    private suspend fun text(id: String) = store.slots(farm, NotesStore.DOMAIN, id).textValue

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun testANoteIsStoredAsJSONWithISODates() = runBlocking {
        val notes = notes()
        val note = notes.add("Buy a scarecrow")!!
        assertEquals(
                """{"created":"2027-01-15T08:00:00Z","edited":"2027-01-15T08:00:00Z","text":"Buy a scarecrow"}""",
                text(note.id)
        )
        assertEquals("[\"${note.id}\"]", text("index"))
        assertEquals("to the second, as stored", Instant.ofEpochSecond(1_800_000_000), note.created)

        clock = clock.plusSeconds(60)
        assertTrue(notes.update(note.id, "Buy two scarecrows"))
        val edited = notes.note(note.id)!!
        assertEquals("Buy two scarecrows", edited.text)
        assertEquals("created stays", note.created, edited.created)
        assertEquals(Instant.ofEpochSecond(1_800_000_060), edited.edited)
    }

    /** LANES rule 10: `/` escaped as `\/`, a newline as `\n`; a new id is an upper-case UUID; an offset date reads. */
    @Test
    fun aStoredNoteEscapesAsSwiftAndReadsAnOffsetDate() = runBlocking {
        val notes = NotesStore(store, farm, now = { clock })
        val note = notes.add("Seeds 1/2\nRobin")!!
        assertEquals(
                """{"created":"2027-01-15T08:00:00Z","edited":"2027-01-15T08:00:00Z","text":"Seeds 1\/2\nRobin"}""",
                text(note.id)
        )
        assertTrue(note.id, Regex("[0-9A-F]{8}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{12}").matches(note.id))
        assertEquals(
                Instant.parse("2026-11-01T09:00:00Z"),
                NotesStore.decode("""{"created":"2026-11-01T10:00:00+01:00","edited":"2026-11-01T10:00:00Z","text":"x"}""")
                        ?.created
        )
        assertNull("a fraction is not Swift's .iso8601",
                NotesStore.decode("""{"created":"2026-11-01T10:00:00.5Z","edited":"2026-11-01T10:00:00Z","text":"x"}"""))
        assertNull(NotesStore.decode("""{"created":"2026-11-01T10:00:00Z","edited":"2026-11-01T10:00:00Z"}"""))
    }

    @Test
    fun removeDropsTheNoteAndAnEmptyIndexIsCleared() = runBlocking {
        val notes = notes()
        val a = notes.add("a")!!
        val b = notes.add("b")!!
        assertEquals(listOf(a, b), notes.all())
        notes.remove(a.id)
        assertNull(notes.note(a.id))
        assertNull(text(a.id))
        assertEquals("[\"${b.id}\"]", text("index"))
        notes.remove(b.id)
        assertNull(text("index"))
        assertEquals(emptyList<NoteRecord>(), notes.all())
    }

    /** Two note adds at once keep both ids in the stored index; without the lock each writes what it read plus its own. */
    @Test
    fun twoAddsAtOnceKeepBothInTheIndex() = RacingDb(context).use { racing ->
        val notes = NotesStore(racing.store, racing.farm)
        val added = racing.race({ notes.add("A") }, { notes.add("B") })
        assertEquals(added.map { it!!.id }.toSet(), racing.storedIndex(NotesStore.DOMAIN)?.toSet())
    }
}
