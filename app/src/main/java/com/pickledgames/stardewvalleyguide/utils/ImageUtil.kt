package com.pickledgames.stardewvalleyguide.utils

import android.content.Context
import android.util.Log
import com.pickledgames.stardewvalleyguide.R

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
