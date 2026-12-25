package com.pickledgames.stardewvalleyguide.ui.sprites

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * [SpriteResolver] is the app's one lookup of a resource by its name (`getIdentifier`), which the compiler cannot check
 * (ASV-686): every name the manifest can give must find a drawable in the packaged resources.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SpriteResolverResourcesTest {

    @Test
    fun everySpriteNameInTheManifestFindsItsDrawable() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val index = SpriteIndex.parse(File("src/main/assets/sprites/SPRITES.json").readText())
        assertEquals("manifest drawables", 1025, index.drawables.size)
        assertEquals("iOS imageset names", 927, index.names.size)

        // The iOS names, as screens ask for them.
        assertEquals(emptyList<String>(), index.names.filter { SpriteResolver.find(context, it) == null }.sorted())
        // Every drawable a normalised name can reach, asked of the resources as SpriteResolver asks.
        assertEquals(
            emptyList<String>(),
            index.drawables.filter { context.resources.getIdentifier(it, "drawable", context.packageName) == 0 }.sorted(),
        )
    }
}
