package com.pickledgames.stardewvalleyguide.utils

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-105: every old-screen name that used a wiki-sourced sprite (46573aa) lands, through the
 * app's real resource lookup, on the replacement chosen in tools/wiki_sprites_46573aa.tsv.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ImageUtilWikiSpritesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val rows: List<Pair<String, String>> =
            java.io.File("../tools/wiki_sprites_46573aa.tsv").readLines()
                    .filter { it.isNotBlank() && !it.startsWith("#") }
                    .map { it.split('\t') }
                    .map { (_, file, replacement) -> file.removeSuffix(".png") to replacement }

    @Test
    fun everyWikiNameResolvesToTheChosenSpriteOrThePlaceholder() {
        assertEquals(93, rows.size)
        for ((name, replacement) in rows) {
            val expected = context.resources.getIdentifier(replacement, "drawable", context.packageName)
            assertNotEquals("$replacement is not a drawable", 0, expected)
            assertEquals(name, expected, ImageUtil.getImageId(context, name))
            if (replacement == "default_image") assertEquals(name, R.drawable.default_image, ImageUtil.getImageId(context, name))
        }
    }
}
