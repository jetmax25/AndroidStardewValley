package com.pickledgames.stardewvalleyguide.ui.secretnotes

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNoteRewardRow
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-334: a note's reward row draws its item's sprite by id only ([SecretNoteDetailMetric.sprite], iOS
 * `ItemSpriteLookup`): an id with no sprite key draws the blank frame (null), never an asset that happens to share the
 * reward's name. Over the real item graph and sprite manifest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SecretNoteDetailScreenTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val graph: ItemGraph = runBlocking { GuideDataTestFiles.guideData().itemGraph() }

    @Test
    fun aRewardWhoseIdHasNoSprite_drawsThePlaceholder_evenWhenItsNameIsAnAsset() {
        // The premise: "Parsnip" is a sprite the manifest resolves, so a name fallback would draw it.
        assertNotNull(SpriteResolver.find(context, "Parsnip"))
        val unknownId = SecretNoteRewardRow(itemId = "(O)no-such-item", name = "Parsnip")
        assertNull(graph.item(unknownId.itemId))

        assertNull(SecretNoteDetailMetric.sprite(unknownId, graph))
        // Before the item graph is read there is no sprite either.
        assertNull(SecretNoteDetailMetric.sprite(unknownId, null))
    }

    @Test
    fun anItemInTheGraphWithNoSpriteKey_drawsThePlaceholder_evenWhenItsNameIsAnAsset() {
        // Any real item without a sprite key whose name the manifest still resolves (none of them may borrow it).
        val bare = graph.allItems.filter { it.spriteKey == null }
            .firstOrNull { SpriteResolver.find(context, it.name) != null }
            ?: return
        assertNull(SecretNoteDetailMetric.sprite(SecretNoteRewardRow(bare.id, bare.name), graph))
    }

    @Test
    fun aRewardWithASpriteKey_drawsIt() {
        val parsnip = graph.item("(O)24")!!
        assertNotNull(parsnip.spriteKey)
        assertEquals(parsnip.spriteKey, SecretNoteDetailMetric.sprite(SecretNoteRewardRow("(O)24", parsnip.name), graph))
    }
}
