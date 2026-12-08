package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.notes.IosJson
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.IOException
import java.util.UUID

/**
 * One animal, group of animals or pet a player keeps: iOS `RosterEntry` (`AnimalRoster.swift:63-93` at `034ccf35`).
 * Stored as JSON under its [id] in [AnimalsDomains.ANIMAL_ROSTER]; every key is persisted.
 *
 * Built with `RosterEntry(id, kind, typeId, name, count)`, which normalises as iOS's `init`: the name is trimmed and an
 * empty one is null; a named entry counts 1, an unnamed group at least 1. [decode] keeps the stored values as they are
 * (Swift's synthesised `init(from:)` does not run that `init`).
 */
class RosterEntry private constructor(
    /** A UUID string (upper case, as `UUID().uuidString`); the entry's id in the store and in its chores' ids. */
    val id: String,
    val kind: Kind,
    /** [AnimalRow.id] or [PetRow.id]. */
    val typeId: String,
    /** The player's name for it; null for an unnamed group. */
    val name: String?,
    /** How many: 1 for a named animal. */
    val count: Int,
) {
    /** Persisted raw values: never change them. */
    enum class Kind(val raw: String) {
        ANIMAL("animal"), PET("pet");

        companion object {
            fun fromRaw(raw: String): Kind? = entries.firstOrNull { it.raw == raw }
        }
    }

    /** The same entry with another name and count; its type is fixed (iOS `renamed`). */
    fun renamed(name: String?, count: Int): RosterEntry = Companion.invoke(id, kind, typeId, name, count)

    /**
     * iOS `JSONEncoder` with `.sortedKeys`: `{"count":1,"id":"…","kind":"animal","name":"Hen","typeId":"white-chicken"}`,
     * a null [name] left out, strings by [IosJson.quote] (LANES rule 10).
     */
    fun encode(): String = buildString {
        append("{\"count\":").append(count)
        append(",\"id\":").append(IosJson.quote(id))
        append(",\"kind\":").append(IosJson.quote(kind.raw))
        name?.let { append(",\"name\":").append(IosJson.quote(it)) }
        append(",\"typeId\":").append(IosJson.quote(typeId))
        append('}')
    }

    override fun equals(other: Any?): Boolean =
        other is RosterEntry && id == other.id && kind == other.kind && typeId == other.typeId &&
            name == other.name && count == other.count

    override fun hashCode(): Int = listOf(id, kind, typeId, name, count).hashCode()

    override fun toString(): String = "RosterEntry(id=$id, kind=$kind, typeId=$typeId, name=$name, count=$count)"

    companion object {
        /** iOS `RosterEntry.init`: the name trimmed (empty → null); count 1 when named, else at least 1. */
        operator fun invoke(id: String, kind: Kind, typeId: String, name: String?, count: Int): RosterEntry {
            val trimmed = name?.trim().orEmpty().ifEmpty { null }
            return RosterEntry(id, kind, typeId, trimmed, if (trimmed == null) maxOf(1, count) else 1)
        }

        /** A new entry id, as iOS `UUID().uuidString` (upper case). */
        fun newId(): String = UUID.randomUUID().toString().uppercase()

        /**
         * [text] as an entry, as iOS's `JSONDecoder` reads it: `count`, `id`, `kind` (`animal`/`pet`) and `typeId`
         * required with their JSON types, `name` optional (null allowed), unknown keys ignored; null for anything else.
         */
        fun decode(text: String): RosterEntry? = try {
            JsonReader.of(Buffer().writeUtf8(text)).use { reader ->
                read(reader)?.takeIf { reader.peek() == JsonReader.Token.END_DOCUMENT }
            }
        } catch (_: IOException) {
            null
        } catch (_: JsonDataException) {
            null
        }

        private fun read(reader: JsonReader): RosterEntry? {
            var id: String? = null
            var kind: Kind? = null
            var typeId: String? = null
            var name: String? = null
            var count: Int? = null
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "id" -> id = string(reader) ?: return null
                    "kind" -> kind = string(reader)?.let(Kind::fromRaw) ?: return null
                    "typeId" -> typeId = string(reader) ?: return null
                    "name" -> name = if (reader.peek() == JsonReader.Token.NULL) reader.nextNull() else string(reader) ?: return null
                    "count" -> count = if (reader.peek() == JsonReader.Token.NUMBER) reader.nextInt() else return null
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return RosterEntry(
                id ?: return null, kind ?: return null, typeId ?: return null, name, count ?: return null,
            )
        }

        private fun string(reader: JsonReader): String? =
            if (reader.peek() == JsonReader.Token.STRING) reader.nextString() else null
    }
}
