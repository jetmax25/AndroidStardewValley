package com.pickledgames.stardewvalleyguide.ui.sprites

import com.pickledgames.stardewvalleyguide.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SpriteIndexTest {

    private val index: SpriteIndex by lazy {
        SpriteIndex.parse(File("src/main/assets/sprites/SPRITES.json").readText())
    }

    private val exportedFiles: Set<String> by lazy {
        File("src/main/res/drawable-nodpi").listFiles()!!.map { it.nameWithoutExtension }.toSet()
    }

    private fun iosSpriteKeys(): List<String> {
        val stream = javaClass.classLoader!!.getResourceAsStream("ios_sprite_keys.txt")!!
        return stream.bufferedReader().readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
    }

    @Test
    fun everyIosSpriteKeyResolvesToAnExportedDrawable() {
        val keys = iosSpriteKeys()
        assertEquals("non-null spriteKeys in iOS Items.json at 034ccf35", 471, keys.size)
        val unresolved = keys.filter { key ->
            val name = index.drawableName(key)
            name == null || name !in exportedFiles || !hasDrawableField(name)
        }
        assertTrue("spriteKeys with no exported drawable: $unresolved", unresolved.isEmpty())
    }

    @Test
    fun everyManifestDrawableIsAFileAndAResource() {
        val missing = index.drawables.filter { it !in exportedFiles || !hasDrawableField(it) }
        assertTrue("manifest drawables missing from the app: $missing", missing.isEmpty())
    }

    @Test
    fun exactNamesWinOverNormalisedCollisions() {
        // Icons.xcassets/fish_icon sorts before TabIcons.xcassets/Fish_Icon and their bytes differ.
        assertEquals("sv_fish_icon", index.drawableName("fish_icon"))
        assertEquals("sv_tabicons_fish_icon", index.drawableName("Fish_Icon"))
    }

    @Test
    fun namesNormaliseLikeTheExportTool() {
        assertEquals("glacierfish_jr", SpriteIndex.normalise("Glacierfish_Jr."))
        assertEquals("2_500_bundle", SpriteIndex.normalise("2,500_Bundle"))
        assertEquals("lost_book", SpriteIndex.normalise("Lost Book"))
        assertEquals("sv_lost_book", index.drawableName("Lost Book"))
        assertEquals("sv_parsnip", index.drawableName("parsnip"))
    }

    @Test
    fun unknownNamesHaveNoSprite() {
        assertNull(index.drawableName("Not A Stardew Item"))
        assertNull(index.drawableName(""))
        assertNull(index.drawableName(null))
    }

    private fun hasDrawableField(name: String): Boolean {
        return runCatching { R.drawable::class.java.getField(name) }.isSuccess
    }
}
