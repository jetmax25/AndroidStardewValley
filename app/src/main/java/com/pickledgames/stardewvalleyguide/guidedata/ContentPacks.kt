package com.pickledgames.stardewvalleyguide.guidedata

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import com.squareup.moshi.Moshi
import okio.buffer
import okio.source

/**
 * One content pack the app ships (`guidedata/Packs/<id>/manifest.json`): iOS `GDContentPack`
 * (`Packages/GuideData/Sources/GuideData/ContentPacks.swift` at `034ccf35`).
 */
data class ContentPack(
    /** The pack's folder name and id prefix (`<id>:`); what a farm's enabled-pack list stores. */
    val id: String,
    val name: String,
    val version: String,
    /** Who the pack's facts come from, for About. */
    val attribution: String,
    val gameVersion: String,
    /** Test data (`"fixture": true`): listed and merged only by a [GuideData] built with `includeFixturePacks`. */
    val isFixture: Boolean,
)

/** `manifest.json`: the fields iOS `PackManifest` requires, plus the optional `fixture`. */
data class ContentPackManifest(
    val id: String,
    val name: String,
    val version: String,
    val attribution: String,
    val gameVersion: String,
    val tables: List<String>?,
    val fixture: Boolean?,
)

/** One `Overrides.json` row: [set] replaces fields on the [table] row whose id is [targetId]. */
data class PackOverrideRow(
    val id: String,
    val table: String,
    val targetId: String,
    /** Field → value. Only a string value is applied (iOS `PackOverrideValue.string`); anything else is skipped. */
    val set: Map<String, Any?>,
)

/** A pack folder with a readable manifest. [tables] are table names (`"Villagers"`), with or without `.json` in the manifest. */
data class DiscoveredPack(val pack: ContentPack, val tables: List<String>)

/** One pack's tables. [tooLarge]: a table is over [ContentPacks.MAX_ROWS_PER_PACK_TABLE] rows, so the pack is not merged. */
data class LoadedPack(
    val id: String,
    val villagers: List<VillagerRow> = emptyList(),
    val giftTastes: List<GiftTasteRow> = emptyList(),
    val items: List<ItemRow> = emptyList(),
    val overrides: List<PackOverrideRow> = emptyList(),
    val tooLarge: Boolean = false,
)

/**
 * Swift's `trimmingCharacters(in: .whitespaces).isEmpty`: blank when only spaces and tabs, so a line break is not
 * blank (Kotlin's `isBlank` would also trim it).
 */
internal fun String.isBlankAsSwift(): Boolean =
    all { it == '\t' || Character.getType(it) == Character.SPACE_SEPARATOR.toInt() }

/** Discovery and per-table loading over a [GuideDataSource] (iOS `ContentPacks.swift:204-277`). Errors go to [log]. */
internal class ContentPacks(
    private val source: GuideDataSource,
    private val moshi: Moshi,
    private val log: (String) -> Unit,
) {
    /**
     * Every `Packs/<id>/` with a readable manifest whose `id` is its folder name and whose fields are non-blank,
     * sorted by id, at most [MAX_PACKS] folders read. A folder is an entry that lists children (a file lists none).
     */
    fun discover(): List<DiscoveredPack> {
        val folders = source.list(FOLDER)
            .filter { !it.startsWith(".") && source.list("$FOLDER/$it").isNotEmpty() }
            .sorted()
        if (folders.size > MAX_PACKS) log("$FOLDER: ${folders.size} packs, only the first $MAX_PACKS are read")
        val adapter = moshi.adapter(ContentPackManifest::class.java)
        val packs = ArrayList<DiscoveredPack>()
        for (folder in folders.take(MAX_PACKS)) {
            val label = "$FOLDER/$folder/manifest.json"
            val manifest = try {
                source.open(label).source().buffer().use { adapter.fromJson(it) }
            } catch (e: java.io.FileNotFoundException) {
                log("$label: missing")
                continue
            } catch (e: java.io.IOException) {
                log("$label: unreadable")
                continue
            } catch (e: RuntimeException) {
                log("$label: unreadable")
                continue
            }
            if (manifest == null) {
                log("$label: unreadable")
                continue
            }
            val fields = listOf(manifest.id, manifest.name, manifest.version, manifest.attribution, manifest.gameVersion)
            if (manifest.id != folder || fields.any { it.isBlankAsSwift() }) {
                log("$label: id must be the folder name and every field non-blank")
                continue
            }
            val tables = manifest.tables.orEmpty().map { it.removeSuffix(".json") }
            packs += DiscoveredPack(
                ContentPack(
                    manifest.id, manifest.name, manifest.version, manifest.attribution, manifest.gameVersion,
                    isFixture = manifest.fixture ?: false,
                ),
                tables,
            )
        }
        return packs
    }

    /** The pack's tables. A table the manifest does not list is not read. */
    fun load(discovered: DiscoveredPack): LoadedPack {
        var tooLarge = false
        fun <R> read(name: String, row: Class<R>): List<R> {
            if (name !in discovered.tables) return emptyList()
            val label = "$FOLDER/${discovered.pack.id}/$name.json"
            val table = readTable(label, name, moshi.adapter(row)) ?: return emptyList()
            if (table.dropped > 0) log("$label: ${table.dropped} row(s) could not be read and were dropped")
            if (table.rows.size + table.dropped > MAX_ROWS_PER_PACK_TABLE) {
                log("$label: more than $MAX_ROWS_PER_PACK_TABLE rows; the pack is not merged")
                tooLarge = true
            }
            return table.rows
        }
        val villagers = read("Villagers", VillagerRow::class.java)
        val giftTastes = read("GiftTastes", GiftTasteRow::class.java)
        val items = read("Items", ItemRow::class.java)
        val overrides = read("Overrides", PackOverrideRow::class.java)
        return LoadedPack(discovered.pack.id, villagers, giftTastes, items, overrides, tooLarge)
    }

    private class PackTable<R>(val rows: List<R>, val dropped: Int)

    /**
     * iOS `PackTable`: the envelope with rows read one by one; a row that does not decode is dropped and counted.
     * At most [MAX_ROWS_PER_PACK_TABLE] + 1 rows are decoded; the rest are stepped over. A table that is not [name]
     * at schema [GuideData.SCHEMA_VERSION] is refused (null).
     */
    private fun <R> readTable(label: String, name: String, adapter: JsonAdapter<R>): PackTable<R>? = try {
        source.open(label).source().buffer().use { buffer ->
            val reader = JsonReader.of(buffer)
            var table: String? = null
            var schemaVersion: Int? = null
            var contentVersion: Int? = null
            val rows = ArrayList<R>()
            var dropped = 0
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "table" -> table = reader.nextString()
                    "schemaVersion" -> schemaVersion = reader.nextInt()
                    "contentVersion" -> contentVersion = reader.nextInt()
                    "rows" -> {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            if (rows.size + dropped > MAX_ROWS_PER_PACK_TABLE) {
                                reader.skipValue()
                                continue
                            }
                            val value = reader.readJsonValue()
                            val row = try {
                                adapter.fromJsonValue(value)
                            } catch (e: RuntimeException) {
                                null
                            }
                            if (row != null) rows += row else dropped++
                        }
                        reader.endArray()
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            if (table == null || schemaVersion == null || contentVersion == null) {
                // iOS `PackTable` does not decode without these keys; it logs the decoding error.
                log("$label: unreadable (the envelope needs table, schemaVersion and contentVersion)")
                null
            } else if (table != name || schemaVersion != GuideData.SCHEMA_VERSION) {
                log("$label: unexpected envelope (table $table, schema $schemaVersion)")
                null
            } else {
                PackTable(rows, dropped)
            }
        }
    } catch (e: java.io.FileNotFoundException) {
        // iOS `envelope(_:as:in:label:)`: a listed table with no file.
        log("$label: missing")
        null
    } catch (e: java.io.IOException) {
        log("$label: $e")
        null
    } catch (e: RuntimeException) {
        log("$label: $e")
        null
    }

    companion object {
        const val FOLDER = "Packs"

        /** The most packs read from the app or made active at once (iOS `maxPacks`). */
        const val MAX_PACKS = 32

        /** A pack table with more rows than this is not merged: the whole pack is skipped (iOS `maxRowsPerPackTable`). */
        const val MAX_ROWS_PER_PACK_TABLE = 20_000
    }
}

/**
 * Vanilla rows + packs → merged rows (iOS `ContentPackMerge`): add and override, never delete. Pure.
 *
 * - Packs apply in the order given (the loader passes sorted ids), each one's additions before its overrides, so a
 *   later pack wins on the same field.
 * - A pack villager whose `name` is already a villager's (vanilla or an earlier pack) is dropped with its gift rows.
 * - A pack gift row's `villagerId` becomes the villager's `name`, so no `<pack>:` id is ever shown.
 * - Duplicate items and gift rows are dropped. Overrides may set only `GiftTastes.taste`, to one of five tastes.
 * - Every loop runs over a bounded list: at most [ContentPacks.MAX_PACKS] packs, each table at most
 *   [ContentPacks.MAX_ROWS_PER_PACK_TABLE] rows (the loader marks a larger one [LoadedPack.tooLarge]).
 */
object ContentPackMerge {
    /** Fields an override may set, per table (iOS `overridable`). */
    val OVERRIDABLE: Map<String, Set<String>> = mapOf("GiftTastes" to setOf("taste"))
    val TASTES: Set<String> = setOf("love", "like", "neutral", "dislike", "hate")

    data class Result(
        val villagers: List<VillagerRow>,
        val giftTastes: List<GiftTasteRow>,
        val items: List<ItemRow>,
        val errors: List<String>,
    )

    fun merge(
        villagers: List<VillagerRow>,
        giftTastes: List<GiftTasteRow>,
        items: List<ItemRow>,
        packs: List<LoadedPack>,
    ): Result {
        val outVillagers = ArrayList(villagers)
        val outGifts = ArrayList(giftTastes)
        val outItems = ArrayList(items)
        val errors = ArrayList<String>()
        val names = villagers.mapTo(HashSet()) { it.name }
        val villagerNames = HashMap<String, String>().apply { for (v in villagers) putIfAbsent(v.id, v.name) }
        val itemIds = items.mapTo(HashSet()) { it.id }
        val giftIndex = HashMap<String, Int>().apply { giftTastes.forEachIndexed { i, g -> putIfAbsent(g.id, i) } }

        for (pack in packs.take(ContentPacks.MAX_PACKS)) {
            val prefix = "${ContentPacks.FOLDER}/${pack.id}"
            if (pack.tooLarge) {
                errors += "$prefix: not merged (a table is over ${ContentPacks.MAX_ROWS_PER_PACK_TABLE} rows)"
                continue
            }
            val dropped = HashSet<String>()
            for (row in pack.villagers) {
                if (row.name in names || villagerNames[row.id] != null) {
                    dropped += row.id
                    errors += "$prefix/Villagers.json:${row.id}: \"${row.name}\" is already a villager; dropped with its rows"
                    continue
                }
                if (row.name.isBlankAsSwift()) {
                    dropped += row.id
                    errors += "$prefix/Villagers.json:${row.id}: no name; dropped with its rows"
                    continue
                }
                outVillagers += row
                names += row.name
                villagerNames[row.id] = row.name
            }
            for (row in pack.items) {
                if (row.id in itemIds) {
                    errors += "$prefix/Items.json:${row.id}: already an item; dropped"
                    continue
                }
                outItems += row
                itemIds += row.id
            }
            for (row in pack.giftTastes) {
                if (row.villagerId in dropped) continue
                val name = villagerNames[row.villagerId]
                if (name == null) {
                    errors += "$prefix/GiftTastes.json:${row.id}: unknown villager ${row.villagerId}; dropped"
                    continue
                }
                if (giftIndex[row.id] != null) {
                    errors += "$prefix/GiftTastes.json:${row.id}: already a gift taste; dropped"
                    continue
                }
                giftIndex[row.id] = outGifts.size
                outGifts += row.copy(villagerId = name)
            }
            for (override in pack.overrides) apply(override, prefix, outGifts, giftIndex, errors)
        }
        return Result(outVillagers, outGifts, outItems, errors)
    }

    private fun apply(
        override: PackOverrideRow,
        prefix: String,
        gifts: MutableList<GiftTasteRow>,
        giftIndex: Map<String, Int>,
        errors: MutableList<String>,
    ) {
        val label = "$prefix/Overrides.json:${override.id}"
        val fields = OVERRIDABLE[override.table]
        if (fields == null) {
            errors += "$label: table ${override.table} cannot be overridden; skipped"
            return
        }
        val index = giftIndex[override.targetId]
        if (index == null) {
            errors += "$label: no ${override.table} row ${override.targetId}; skipped"
            return
        }
        for (field in override.set.keys.sorted()) {
            if (field !in fields) errors += "$label: $field cannot be overridden; skipped"
        }
        val taste = override.set["taste"] as? String ?: return
        if (taste !in TASTES) {
            errors += "$label: taste $taste is not a taste; skipped"
            return
        }
        gifts[index] = gifts[index].copy(taste = taste)
    }
}
