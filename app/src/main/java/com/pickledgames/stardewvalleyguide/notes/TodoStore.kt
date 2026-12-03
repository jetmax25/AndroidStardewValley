package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Buffer
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * One to-do of a farm (iOS `TodoRecord`, `NotesTodos.swift` at `034ccf35`). What it reads as on a day is derived by
 * [TodoRules]: reopening has no day-advance hook.
 *
 * [id] is its entity id in [TodoStore.DOMAIN] (an upper-case UUID string for a new one). [linkedEntityId] is a
 * pipeline stable id such as `(O)128`, `bundle:<name>` or `quest:<id>`, never an `UNSOURCED` one. [dueDay] is the
 * stored due day (`FarmDate.absoluteDay`); a reopened repeating task reads with [state]'s due day. [isDone] is the
 * stored flag, which reads done only with a [completedOn] (the day it was last ticked).
 */
data class TodoRecord(
        val id: String,
        val title: String,
        val linkedEntityId: String?,
        val dueDay: Int?,
        val repeatRule: TodoRepeat,
        val isDone: Boolean,
        val completedOn: Int?
) {
    /** Open or done, and the due day, as it reads on [today]. */
    fun state(today: Int): TodoState =
            TodoRules.state(isDone = isDone, repeat = repeatRule, dueDay = dueDay, completedOn = completedOn, today = today)

    fun isOverdue(today: Int): Boolean = TodoRules.isOverdue(state(today), today)

    /** The day it next falls due whatever today is ([TodoRules.upcomingDue]). */
    val upcomingDue: Int?
        get() = TodoRules.upcomingDue(isDone = isDone, repeat = repeatRule, dueDay = dueDay, completedOn = completedOn)
}

/**
 * What one box tap ([TodoStore.toggleDone]) did, decided inside the store's lock. iOS's host reads the same from the
 * `setCompleted(done)` the tap writes: every [TICKED] tap (a reopened repeating to-do's included, whose flag was already
 * set) gives the check-off feedback, an [UNTICKED] one the untick's, and a [NONE] one none.
 */
enum class TodoToggle { TICKED, UNTICKED, NONE }

/**
 * The to-dos of farm [farmId] over the tracker store (iOS `TodoStore`, `NotesTodos.swift` at `034ccf35`, SVG-404 R31).
 *
 * Under each to-do's id in [DOMAIN] the text is the JSON [encode] writes (`{dueDay?, linkedEntityId?, repeat,
 * title}`, iOS's bytes), the value is the day it was completed and the flag is done; the text id
 * [TrackerDomainIndex.INDEX_ID] holds the ids, oldest first ([TrackerDomainIndex]). Every write but [toggleDone] is an
 * edit (a text or a value): only the box tap writes the completion flag (iOS R21, gate G3).
 *
 * [today] is the farm's current `FarmDate.absoluteDay`, read once per operation; [newId] names a new to-do (an
 * upper-case UUID, as iOS `UUID().uuidString`).
 *
 * **Lock.** [add], [update], [remove] and [toggleDone] each read several rows and write several. Each runs under the
 * process-wide [Mutex] of this farm's [DOMAIN] ([lockFor], LANES rule 2), shared by every instance (two screens on two
 * tabs), and decides from one [FarmStore.progress] snapshot read inside it: `add`'s same-link check, `update`'s
 * reopened check and `toggleDone`'s open-or-done state are never taken from the row a screen drew.
 */
class TodoStore(
        private val store: FarmStore,
        private val farmId: Long,
        private val today: suspend () -> Int,
        private val newId: () -> String = { newUuid() }
) {
    private val index = TrackerDomainIndex(store, farmId, DOMAIN)
    private val writes: Mutex = lockFor(farmId, DOMAIN)

    /** Every readable to-do, in index order (oldest first), now and after every change (iOS `all()`). */
    fun todos(): Flow<List<TodoRecord>> =
            store.progress(farmId, DOMAIN).map(::records).distinctUntilChanged()

    /** Every readable to-do as it reads now. */
    suspend fun all(): List<TodoRecord> = todos().first()

    /** The to-do [id], or null when it is gone or its text cannot be decoded. */
    suspend fun task(id: String): TodoRecord? =
            if (id == TrackerDomainIndex.INDEX_ID) null else record(id, store.slots(farmId, DOMAIN, id))

    /**
     * The single entry point of every "Add to to-do" button (iOS `add`). A blank (trimmed) title adds nothing (null).
     * An `UNSOURCED` or empty [linkedEntityId] is dropped (the title is kept). A link that already has a to-do open
     * today returns that to-do instead of adding a second. Otherwise the text is written, then the index
     * (`liveIDs − id + id`), and the new to-do is returned.
     */
    suspend fun add(
            title: String, linkedEntityId: String? = null, dueDay: Int? = null, repeat: TodoRepeat = TodoRepeat.NONE
    ): TodoRecord? {
        val trimmed = trimmed(title) ?: return null
        val link = linkedEntityId?.takeUnless { it.contains("UNSOURCED") || it.isEmpty() }
        val id = writes.withLock {
            val rows = snapshot()
            if (link != null) openTask(records(rows), link, today())?.let { return it }
            val id = newId()
            writePayload(id, Payload(trimmed, link, dueDay, repeat))
            index.write(liveIds(rows).filter { it != id } + id)
            id
        }
        return task(id)
    }

    /**
     * An edit of the title, due day and repeat (iOS `update`); the link, flag and completion day stay. False when the
     * to-do is gone (or undecodable) or the title is blank. A reopened repeating task (flag set, reading open today)
     * first loses its completion day, so the edit cannot flip it back to done; the flag stays (clearing it would be a
     * check-off).
     */
    suspend fun update(id: String, title: String, dueDay: Int?, repeat: TodoRepeat): Boolean = writes.withLock {
        if (id == TrackerDomainIndex.INDEX_ID) return@withLock false
        val slots = snapshot()[id] ?: return@withLock false
        val payload = decode(slots.textValue) ?: return@withLock false
        val trimmed = trimmed(title) ?: return@withLock false
        val record = record(id, slots) ?: return@withLock false
        if (record.isDone && record.state(today()).isOpen) store.setValue(farmId, DOMAIN, id, null)
        writePayload(id, payload.copy(title = trimmed, dueDay = dueDay, repeat = repeat))
        true
    }

    /**
     * Removes the to-do (iOS `remove`): the index first, then its text and value. The flag stays under its UUID,
     * which is never reused (clearing it would be a check-off); the index drops the id, so it is never listed.
     */
    suspend fun remove(id: String) = writes.withLock {
        index.write(liveIds(snapshot()).filter { it != id })
        store.setText(farmId, DOMAIN, id, null)
        store.setValue(farmId, DOMAIN, id, null)
    }

    /**
     * The box tap, the one check-off (iOS `toggleDone`): a to-do that reads open today is ticked (value = today, flag
     * set), one that reads done is unticked (flag and value cleared). Ticking a reopened repeating task first anchors
     * its stored due day on the occurrence it reads with, so the next one is counted from there.
     *
     * Returns what the tap did, decided inside the lock from the fresh read ([TodoToggle]): iOS returns nothing and its
     * host infers the feedback from the `setCompleted(done)` the tap writes (`NotesTodosCheckOffTests`
     * `testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback`); [TodoToggle.TICKED] is that `true`,
     * [TodoToggle.UNTICKED] that `false`, and [TodoToggle.NONE] a tap that wrote nothing (the to-do is gone or
     * undecodable).
     */
    suspend fun toggleDone(id: String): TodoToggle = writes.withLock {
        if (id == TrackerDomainIndex.INDEX_ID) return@withLock TodoToggle.NONE
        val slots = snapshot()[id] ?: return@withLock TodoToggle.NONE
        val payload = decode(slots.textValue) ?: return@withLock TodoToggle.NONE
        val record = record(id, slots) ?: return@withLock TodoToggle.NONE
        val day = today()
        val state = record.state(day)
        if (state.isOpen) {
            if (record.isDone) writePayload(id, payload.copy(dueDay = state.dueDay))
            store.setValue(farmId, DOMAIN, id, day)
            store.setCompleted(farmId, DOMAIN, id, true)
            TodoToggle.TICKED
        } else {
            store.setCompleted(farmId, DOMAIN, id, false)
            store.setValue(farmId, DOMAIN, id, null)
            TodoToggle.UNTICKED
        }
    }

    /**
     * The to-do linked to [linkedEntityId] that reads open today, if any (iOS `openTask(linkedTo:)`): what [add]
     * returns instead of a second to-do, and what a page's "Added" reads ([TodoLink]).
     */
    suspend fun openTask(linkedEntityId: String): TodoRecord? = openTask(all(), linkedEntityId, today())

    /** To-dos due on [day] ([dueOn] over every to-do and today). */
    suspend fun dueOn(day: Int): List<TodoRecord> = dueOn(all(), day, today())

    /** To-dos open and overdue today. */
    suspend fun overdue(): List<TodoRecord> {
        val day = today()
        return all().filter { it.isOverdue(day) }
    }

    /** One read of the domain: the fresh state every write decides from. */
    private suspend fun snapshot(): Map<String, TrackerSlots> = store.progress(farmId, DOMAIN).first()

    private suspend fun writePayload(id: String, payload: Payload) = store.setText(farmId, DOMAIN, id, encode(payload))

    /** The JSON stored as a to-do's text (iOS `TodoStore.Payload`). Every key is persisted: never change them. */
    internal data class Payload(val title: String, val linkedEntityId: String?, val dueDay: Int?, val repeat: TodoRepeat)

    companion object {
        /** The domain's raw value. Persisted: never change it. Shared (one list per farm, `ProgressScope.of`). */
        const val DOMAIN = "todo"

        /**
         * One lock per farm and JSON domain (`todo`, `note`), kept for as long as the process runs, on the companion
         * so every [TodoStore] and [NotesStore] instance on that farm and domain shares it (LANES rule 2, as
         * `SkillsProgress.lockFor`). Keyed, so writes on different farms or domains never wait on each other.
         */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /** The lock every store of [domain] on farm [farmId] writes under. */
        internal fun lockFor(farmId: Long, domain: String): Mutex = locks.computeIfAbsent(farmId to domain) { Mutex() }

        /** A new id, as iOS `UUID().uuidString`: upper case (LANES rule 10). */
        internal fun newUuid(): String = UUID.randomUUID().toString().uppercase()

        /** [text] without surrounding whitespace and newlines; null when nothing is left (iOS `trimmed`). */
        internal fun trimmed(text: String): String? = text.trim().ifEmpty { null }

        /**
         * The readable to-dos of one read of the domain, in index order ([TrackerDomainIndex.union]); an id with no
         * text or an undecodable one is skipped (iOS `all()`).
         */
        fun records(rows: Map<String, TrackerSlots>): List<TodoRecord> =
                TrackerDomainIndex.union(rows).mapNotNull { id ->
                    if (id == TrackerDomainIndex.INDEX_ID) null else rows[id]?.let { record(id, it) }
                }

        /** The first of [records] linked to [linkedEntityId] that reads open on [today]. */
        fun openTask(records: List<TodoRecord>, linkedEntityId: String, today: Int): TodoRecord? =
                records.firstOrNull { it.linkedEntityId == linkedEntityId && it.state(today).isOpen }

        /**
         * The to-dos of [records] due on [day] (iOS `dueOn`): their [TodoRecord.upcomingDue] is [day], or (SVG-412)
         * [day] is [today] and the task is an [isUnanchoredRepeat] one, which has no day to count from.
         */
        fun dueOn(records: List<TodoRecord>, day: Int, today: Int): List<TodoRecord> = records.filter { record ->
            val due = record.upcomingDue
            if (due != null) due == day else day == today && isUnanchoredRepeat(record, today)
        }

        /**
         * A repeating task with no due day that reads open with no due day on [today] (iOS `isUnanchoredRepeat`):
         * never ticked, or an edit cleared its completion day, so nothing anchors its period.
         */
        fun isUnanchoredRepeat(record: TodoRecord, today: Int): Boolean {
            if (record.repeatRule == TodoRepeat.NONE || record.dueDay != null) return false
            val state = record.state(today)
            return state.isOpen && state.dueDay == null
        }

        /**
         * The live ids (iOS `liveIDs`): the index union whose text is still stored. A text this build cannot decode
         * stays listed, so an add or a remove never drops it from the index (SVG-405).
         */
        internal fun liveIds(rows: Map<String, TrackerSlots>): List<String> =
                TrackerDomainIndex.union(rows).filter { it != TrackerDomainIndex.INDEX_ID && rows[it]?.textValue != null }

        private fun record(id: String, slots: TrackerSlots): TodoRecord? {
            val payload = decode(slots.textValue) ?: return null
            return TodoRecord(
                    id = id, title = payload.title, linkedEntityId = payload.linkedEntityId, dueDay = payload.dueDay,
                    repeatRule = payload.repeat, isDone = slots.completed, completedOn = slots.intValue
            )
        }

        /**
         * [payload] as Swift's `JSONEncoder` with `.sortedKeys` writes it: keys sorted, a nil key left out, strings
         * through [IosJson.quote].
         */
        internal fun encode(payload: Payload): String = IosJsonObject.write(
                listOfNotNull(
                        payload.dueDay?.let { "dueDay" to it.toString() },
                        payload.linkedEntityId?.let { "linkedEntityId" to IosJson.quote(it) },
                        "repeat" to IosJson.quote(payload.repeat.raw),
                        "title" to IosJson.quote(payload.title)
                )
        )

        /**
         * [text] as a payload, or null when it is null or not one, as iOS's `try?` decode: `title` and `repeat` (a
         * known [TodoRepeat]) are required strings, `linkedEntityId` an optional string, `dueDay` an optional whole
         * number; other keys are ignored.
         */
        internal fun decode(text: String?): Payload? {
            val fields = IosJsonObject.read(text) ?: return null
            val title = fields["title"] as? String ?: return null
            val repeat = (fields["repeat"] as? String)?.let(TodoRepeat::fromRaw) ?: return null
            val link = fields["linkedEntityId"]
            if (link != null && link !is String) return null
            val due = fields["dueDay"]
            val dueDay = if (due == null) null else IosJsonObject.wholeInt(due) ?: return null
            return Payload(title, link as String?, dueDay, repeat)
        }
    }
}

/**
 * A flat JSON object read and written as iOS's `Codable` payloads are (`JSONDecoder` / `JSONEncoder` with
 * `.sortedKeys`). Shared by [TodoStore] and [NotesStore].
 */
internal object IosJsonObject {

    /** `{"k":v,…}` from [fields] (key, already-encoded value), keys sorted. */
    fun write(fields: List<Pair<String, String>>): String =
            fields.sortedBy { it.first }.joinToString(",", "{", "}") { (key, value) -> IosJson.quote(key) + ":" + value }

    /**
     * [text] as one JSON object (values as Moshi reads them: a string, a `Double`, a boolean, null, a list or a
     * map); null when [text] is null, not an object, or followed by anything.
     */
    fun read(text: String?): Map<String, Any?>? {
        if (text == null) return null
        return try {
            JsonReader.of(Buffer().writeUtf8(text)).use { reader ->
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) return null
                @Suppress("UNCHECKED_CAST")
                val fields = reader.readJsonValue() as? Map<String, Any?> ?: return null
                if (reader.peek() != JsonReader.Token.END_DOCUMENT) return null
                fields
            }
        } catch (_: IOException) {
            null
        } catch (_: JsonDataException) {
            null
        }
    }

    /** A JSON number that is a whole `Int` (Swift's `Int` decode); null for anything else. */
    fun wholeInt(value: Any): Int? {
        val number = value as? Double ?: return null
        if (number != Math.floor(number) || number < Int.MIN_VALUE || number > Int.MAX_VALUE) return null
        return number.toInt()
    }
}
