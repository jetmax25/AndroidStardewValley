package com.pickledgames.stardewvalleyguide.assistant

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class KnowledgeBundleTest {

    private val assets = KnowledgeTestFiles.assetsDir

    private val manifest: Map<String, Any?> by lazy {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        Moshi.Builder().build().adapter<Map<String, Any?>>(type).fromJson(File(assets, "SYNC_MANIFEST.json").readText())!!
    }

    /** Catches hand edits: re-run `tools/sync_ios_knowledge.py` instead. */
    @Test
    fun everyAssetMatchesItsSha256AndNothingElseIsThere() {
        val expected = manifest["files"] as Map<*, *>
        assertEquals(setOf("knowledge_chunks.json", "entity_routes.json", "manifest.json"), expected.keys)
        val actual = assets.list().orEmpty().filter { it != "SYNC_MANIFEST.json" && !it.startsWith(".") }
        assertEquals(expected.keys, actual.toSet())
        for (name in actual) assertEquals(name, expected[name], sha256(File(assets, name).readBytes()))
        assertTrue((manifest["iosCommit"] as String).startsWith("034ccf35"))
    }

    @Test
    fun allChunksAndEntitiesLoad() = runBlocking {
        val search = KnowledgeBundle(KnowledgeTestFiles.source()).search()
        assertEquals(835, search.chunkTotal)
        assertEquals(154, search.routeTotal)
    }

    @Test
    fun theApkSourceFindsTheFiles() = runBlocking {
        val assets = ApplicationProvider.getApplicationContext<Application>().assets
        assertEquals(835, KnowledgeBundle(AssetKnowledgeSource(assets)).search().chunkTotal)
    }

    /** The search counts matches without looking for character boundaries in the corpus: a sync that adds marks fails here. */
    @Test
    fun theCorpusIsNfcWithNoCombiningMarks() {
        val text = File(assets, "knowledge_chunks.json").readText()
        assertTrue(Normalizer.isNormalized(text, Normalizer.Form.NFC))
        val marks = setOf(
            Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK,
        ).map { it.toInt() }
        assertEquals(emptyList<Int>(), text.codePoints().toArray().filter { Character.getType(it) in marks || it == 0x200D })
    }

    @Test
    fun aBrokenOrMissingFileGivesEmptyLists() = runBlocking {
        val broken = listOf<(String) -> ByteArray>(
            { "{\"schema_version\":1,\"chunks\":[{\"id\":".toByteArray() },
            { "null".toByteArray() },
            { "{\"schema_version\":1}".toByteArray() },
            { throw FileNotFoundException(it) },
        )
        for (bytes in broken) {
            for (bad in listOf(KnowledgeBundle.CHUNKS, KnowledgeBundle.ROUTES)) {
                val source = KnowledgeSource { name ->
                    if (name == bad) ByteArrayInputStream(bytes(name)) else KnowledgeTestFiles.source().open(name)
                }
                val search = KnowledgeBundle(source).search()
                assertEquals(0, search.chunkTotal)
                assertEquals(0, search.routeTotal)
                assertEquals(emptyList<KnowledgeSearchResult>(), search.search("What does Abigail love?"))
                assertNull(search.route("abigail"))
            }
        }
    }

    @Test
    fun itReadsEachFileOnceAndNotOnTheCallingThread() = runBlocking {
        val opened = Collections.synchronizedList(ArrayList<Pair<String, Thread>>())
        val bundle = KnowledgeBundle({ name ->
            opened += name to Thread.currentThread()
            KnowledgeTestFiles.source().open(name)
        })
        val caller = Thread.currentThread()
        val (first, second) = coroutineScope { listOf(async { bundle.search() }, async { bundle.search() }).awaitAll() }
        assertSame(first, second)
        assertSame(first, bundle.search())
        assertEquals(listOf(KnowledgeBundle.CHUNKS, KnowledgeBundle.ROUTES), opened.map { it.first })
        for ((_, thread) in opened) assertNotEquals(caller, thread)
    }

    @Test
    fun theKeysDecodeAndTheHeadingFallsBackToTheTitle() = runBlocking {
        val search = KnowledgeBundle(KnowledgeTestFiles.source()).search()
        val chunk = search.search("What does Abigail love?").first { "abigail" in it.chunk.entitySlugs }.chunk
        for (value in listOf(chunk.id, chunk.corpus, chunk.dataType, chunk.title, chunk.body, chunk.sourcePath, chunk.sourceUrl)) {
            assertTrue(value.isNotEmpty())
        }
        assertEquals(chunk.headingPath.last(), chunk.displayHeading)
        assertEquals(chunk.title, chunk.copy(headingPath = emptyList()).displayHeading)
        val route = search.routes(listOf("alex", "nobody", "abigail"))
        assertEquals(listOf("Alex", "Abigail"), route.map { it.displayName })
        assertNotNull(route.first().destination.navArgs["Villager"])
        assertEquals("villager", route.first().kind)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** The assets as they stand in the source tree (unit tests run in `app/`). */
object KnowledgeTestFiles {
    val assetsDir = File("src/main/assets/knowledge")

    fun source(): KnowledgeSource = KnowledgeSource { File(assetsDir, it).inputStream() }
}
