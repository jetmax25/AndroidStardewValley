package com.pickledgames.stardewvalleyguide.migration

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

/** A tracker row's key: `tracker_progress.domain` and `entityId`. */
data class TrackerKey(val domain: String, val entityId: String)

/**
 * `assets/migration/v4_id_map.json` (ASV-008) at run time: every id the old app (DB v4) can have saved in one of the
 * three checklist columns, with its tracker key. Used by the 4 -> 5 migration.
 *
 * Several v4 ids can share one key (ASV-008): the 22 `Remix:` bundles iOS treats as standard bundles share the
 * standard copy's keys, and the pre-3->4 spellings (`ChecklistIdMigration`) share their renamed id's key.
 */
class V4IdMap private constructor(
        private val columns: Map<String, Map<String, TrackerKey>>,
        private val unmappable: Map<String, Set<String>>
) {

    private val parsers = HashMap<String, V4IdParser>()

    /** Per column, the domains its keys use. */
    val domains: Map<String, Set<String>> = columns.mapValues { (_, ids) -> ids.values.mapTo(HashSet()) { it.domain } }

    fun key(column: String, v4Id: String): TrackerKey? = columns[column]?.get(v4Id)

    /** A parser that knows every v4 id of [column] (mapped and unmappable). */
    @Synchronized
    fun parser(column: String): V4IdParser = parsers.getOrPut(column) {
        V4IdParser(columns.getValue(column).keys + unmappable[column].orEmpty())
    }

    companion object {
        const val ASSET = "migration/v4_id_map.json"
        const val COMMUNITY_CENTER = "communityCenterItems"
        const val MUSEUM = "museumItems"
        const val FISHES = "fishes"

        /** The three v4 `Farm` checklist columns. */
        val COLUMNS = listOf(COMMUNITY_CENTER, MUSEUM, FISHES)

        fun fromAssets(context: Context): V4IdMap =
                parse(context.assets.open(ASSET).use { it.readBytes().toString(Charsets.UTF_8) })

        fun parse(json: String): V4IdMap {
            val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val root: Map<String, Any?> = Moshi.Builder().build().adapter<Map<String, Any?>>(type).fromJson(json)
                    ?: error("empty $ASSET")
            val columns = COLUMNS.associateWith { column ->
                @Suppress("UNCHECKED_CAST")
                val table = root[column] as? Map<String, Map<String, String>> ?: error("$ASSET has no $column")
                table.mapValues { (id, target) ->
                    TrackerKey(
                            target["domain"] ?: error("$column/$id has no domain"),
                            target["entityId"] ?: error("$column/$id has no entityId")
                    )
                }
            }
            @Suppress("UNCHECKED_CAST")
            val unmappable = (root["unmappable"] as? List<Map<String, String>>).orEmpty()
                    .groupBy({ it.getValue("column") }, { it.getValue("v4Id") })
                    .mapValues { it.value.toSet() }
            return V4IdMap(columns, unmappable)
        }
    }
}
