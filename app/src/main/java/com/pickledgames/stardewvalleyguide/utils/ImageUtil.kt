package com.pickledgames.stardewvalleyguide.utils

import android.content.Context
import android.util.Log
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.pickledgames.stardewvalleyguide.R
import kotlin.math.roundToInt

object ImageUtil {

    private val TAG = ImageUtil::class.java.simpleName

    fun getImageId(context: Context, resourceName: String): Int {
        val imageId = findImageId(context, resourceName)

        return if (imageId == 0) {
            Log.e(TAG, "Image resource $resourceName not found. Using default image.")
            R.drawable.default_image
        } else {
            imageId
        }
    }

    /**
     * Sets [drawableId] as the left compound drawable of [textView] at a fixed dp size.
     * The exported iOS sprites live in `drawable-nodpi`, so their intrinsic size is raw pixels;
     * fixed bounds keep the old screens at the size the mdpi legacy files rendered at.
     */
    fun setLeftDrawable(textView: TextView, @DrawableRes drawableId: Int, widthDp: Int, heightDp: Int) {
        val drawable = ContextCompat.getDrawable(textView.context, drawableId)
        if (drawable != null) {
            val density = textView.resources.displayMetrics.density
            drawable.setBounds(0, 0, (widthDp * density).roundToInt(), (heightDp * density).roundToInt())
        }
        textView.setCompoundDrawables(drawable, null, null, null)
    }

    /** Season icons: 48x32 px mdpi in the legacy art, so 48x32 dp. */
    const val SEASON_ICON_WIDTH_DP = 48
    const val SEASON_ICON_HEIGHT_DP = 32

    /**
     * The exported iOS sprite for a legacy drawable name when one exists ([AssetNames.iosSpriteDrawable]),
     * else the legacy drawable itself, else 0.
     */
    fun findImageId(context: Context, resourceName: String): Int {
        val resources = context.resources
        val packageName = context.packageName
        val lookup = { name: String -> resources.getIdentifier(name, "drawable", packageName) }
        val iosSprite = AssetNames.iosSpriteDrawable(resourceName) { lookup(it) != 0 }
        if (iosSprite != null) {
            val id = lookup(iosSprite)
            if (id != 0) return id
        }
        return lookup(resourceName)
    }
}
