package com.pickledgames.stardewvalleyguide.ui.sprites

import android.content.Context
import android.util.Log
import androidx.annotation.DrawableRes
import com.pickledgames.stardewvalleyguide.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Resolves iOS imageset names and `spriteKey`s (iOS `Items.json`) to the exported `sv_*`
 * drawables (decision D6). A name the iOS catalogs do not have resolves to [FALLBACK].
 */
object SpriteResolver {

    private const val TAG = "SpriteResolver"
    const val MANIFEST_ASSET = "sprites/SPRITES.json"

    /** The sprite shown when a name has no iOS sprite: the app's existing placeholder. */
    @DrawableRes
    val FALLBACK: Int = R.drawable.default_image

    @Volatile
    private var index: SpriteIndex? = null

    /**
     * Parses the manifest (~470 KB) on an IO thread so that the first [resolve] on the main
     * thread does not pay for it. The screen that first uses this resolver (the Compose shell,
     * ASV-009) calls it at start-up; [index] stays safe to call from any thread meanwhile.
     */
    fun warmUp(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { index(appContext) }.onFailure { Log.e(TAG, "Sprite manifest failed to load", it) }
        }
    }

    /** The parsed manifest. Loads it on the calling thread the first time; see [warmUp]. */
    fun index(context: Context): SpriteIndex {
        index?.let { return it }
        synchronized(this) {
            index?.let { return it }
            val json = context.applicationContext.assets.open(MANIFEST_ASSET)
                    .bufferedReader().use { it.readText() }
            return SpriteIndex.parse(json).also { index = it }
        }
    }

    /** The drawable for an iOS imageset name or `spriteKey`, or [FALLBACK]. */
    @DrawableRes
    fun resolve(context: Context, iosName: String?): Int {
        return find(context, iosName) ?: run {
            Log.w(TAG, "No iOS sprite for $iosName. Using the fallback sprite.")
            FALLBACK
        }
    }

    /** The drawable for an iOS imageset name or `spriteKey`, or null when there is none. */
    @DrawableRes
    fun find(context: Context, iosName: String?): Int? {
        val name = index(context).drawableName(iosName) ?: return null
        val id = context.resources.getIdentifier(name, "drawable", context.packageName)
        return if (id == 0) null else id
    }
}
