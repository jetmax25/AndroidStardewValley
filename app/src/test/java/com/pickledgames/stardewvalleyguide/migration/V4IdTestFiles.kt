package com.pickledgames.stardewvalleyguide.migration

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File

/** The committed ASV-008 files, read from a JVM unit test (Gradle runs them in `app/`). Written by `tools/build_v4_id_map.py`. */
object V4IdTestFiles {
    val COLUMNS = listOf("communityCenterItems", "museumItems", "fishes")

    private val moshi = Moshi.Builder().build()

    /** `app/src/test/resources/v4_ids_all.json`: column -> every v4 id the old app could have stored. */
    val allIds: Map<String, List<String>> by lazy {
        val text = V4IdTestFiles::class.java.getResourceAsStream("/v4_ids_all.json")
            ?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("test resource v4_ids_all.json missing; run tools/build_v4_id_map.py")
        val type = Types.newParameterizedType(
            Map::class.java, String::class.java,
            Types.newParameterizedType(List::class.java, String::class.java),
        )
        moshi.adapter<Map<String, List<String>>>(type).fromJson(text)!!
    }

    /** `assets/migration/v4_id_map.json`, untyped: column -> v4 id -> {domain, entityId}, plus `unmappable`. */
    val idMap: Map<String, Any?> by lazy {
        val file = listOf("src/main/assets/migration/v4_id_map.json", "app/src/main/assets/migration/v4_id_map.json")
            .map(::File).firstOrNull { it.isFile }
            ?: error("v4_id_map.json not found from ${File(".").absolutePath}")
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type).fromJson(file.readText())!!
    }

    @Suppress("UNCHECKED_CAST")
    fun column(name: String): Map<String, Map<String, String>> = idMap.getValue(name) as Map<String, Map<String, String>>

    @Suppress("UNCHECKED_CAST")
    val unmappable: List<Map<String, String>> get() = idMap.getValue("unmappable") as List<Map<String, String>>

    /** As the v4 converter: split on ",", keep the first of each piece in order, re-join. */
    fun reload(stored: String): String = stored.split(",").toMutableSet().joinToString(",")
}
