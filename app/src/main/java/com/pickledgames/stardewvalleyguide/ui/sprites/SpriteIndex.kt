package com.pickledgames.stardewvalleyguide.ui.sprites

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.Locale

/**
 * The iOS sprite export (`assets/sprites/SPRITES.json`, written by
 * `tools/export_ios_sprites.py`): iOS imageset name or `spriteKey` -> drawable resource name.
 * Pure Kotlin, so JVM tests can load the committed manifest directly.
 */
class SpriteIndex(
        private val sprites: Map<String, String>,
        val drawables: Set<String>
) {

    /** Every iOS imageset name the manifest lists. */
    val names: Set<String> get() = sprites.keys

    /**
     * The drawable for an iOS imageset name or `spriteKey`: the exact name first (that is the
     * one collisions are resolved for), then the normalised `sv_` name. Null when the iOS
     * catalogs have no such sprite.
     */
    fun drawableName(iosName: String?): String? {
        if (iosName.isNullOrBlank()) return null
        sprites[iosName]?.let { return it }
        val normalised = normalise(iosName)
        if (normalised.isEmpty()) return null
        val candidate = PREFIX + normalised
        return if (candidate in drawables) candidate else null
    }

    companion object {
        const val PREFIX = "sv_"
        private val NON_ALPHANUMERIC = Regex("[^a-z0-9]+")

        /** Keep in sync with `normalise` in tools/export_ios_sprites.py. */
        fun normalise(name: String): String {
            return NON_ALPHANUMERIC.replace(name.lowercase(Locale.US), "_").trim('_')
        }

        fun parse(json: String): SpriteIndex {
            val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val root = Moshi.Builder().build().adapter<Map<String, Any>>(type).fromJson(json)
                    ?: throw IllegalArgumentException("empty sprite manifest")
            @Suppress("UNCHECKED_CAST")
            val sprites = (root["sprites"] as Map<String, Map<String, Any>>)
                    .mapValues { it.value["drawable"] as String }
            @Suppress("UNCHECKED_CAST")
            val drawables = (root["drawables"] as Map<String, Any>).keys
            return SpriteIndex(sprites, drawables)
        }
    }
}
