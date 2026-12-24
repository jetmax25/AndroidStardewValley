package com.pickledgames.stardewvalleyguide.assistant

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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
import org.robolectric.shadows.ShadowLog
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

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

    /** The owner's decision (ASV-680): the player-written guides are not bundled. Only wiki passages are. */
    @Test
    fun theBundleHoldsNoExcludedSource() {
        val excluded = excludedSources()
        assertEquals(3, excluded.size)
        val chunks = chunks()
        assertEquals(582, chunks.size)
        assertEquals(emptyList<String>(), chunks.map { it.sourcePath }.filter { it in excluded }.distinct())
        assertEquals(setOf("stardewvalleywiki_com"), chunks.map { it.corpus }.toSet())
        assertTrue(chunks.all { it.sourcePath.startsWith("stardewvalleywiki_com/") && it.id.startsWith("stardewvalleywiki_com/") })
        assertEquals(chunks.size, chunks.map { it.id }.toSet().size)
    }

    /** A route opens an app screen; none may name a source or a passage that was left out. */
    @Test
    fun noRoutePointsToADroppedPassage() = runBlocking {
        val kept = chunks()
        val routes = File(assets, "entity_routes.json").readText()
        for (source in excludedSources()) {
            assertTrue(source, source.removeSuffix(".md") !in routes)
        }
        val search = KnowledgeBundle(KnowledgeTestFiles.source()).search()
        val slugs = kept.flatMap { it.entitySlugs }.toSet()
        for (route in search.routes(slugs.toList())) assertTrue(route.slug, route.destination.navArgs.keys.all { it in ARGUMENTS })
        assertEquals(154, search.routeTotal)
        assertTrue(Regex("#|walkthrough").find(routes) == null)
    }

    private fun excludedSources(): List<String> = (manifest["excludedSources"] as List<*>).map { it as String }

    private fun chunks(): List<KnowledgeChunk> = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        .adapter(KnowledgeChunksFile::class.java)
        .fromJson(File(assets, "knowledge_chunks.json").readText())!!.chunks

    @Test
    fun allChunksAndEntitiesLoad() = runBlocking {
        val search = KnowledgeBundle(KnowledgeTestFiles.source()).search()
        assertEquals(582, search.chunkTotal)
        assertEquals(154, search.routeTotal)
    }

    @Test
    fun theApkSourceFindsTheFiles() = runBlocking {
        val assets = ApplicationProvider.getApplicationContext<Application>().assets
        assertEquals(582, KnowledgeBundle(AssetKnowledgeSource(assets)).search().chunkTotal)
    }

    /**
     * The search counts matches without looking for character boundaries in the corpus: a sync that adds marks fails
     * here. The decoded strings are checked, as the file writes everything outside ASCII as `\uXXXX`.
     */
    @Test
    fun theCorpusIsNfcWithNoCombiningMarks() {
        val strings = chunks().flatMap {
            listOf(it.id, it.corpus, it.dataType, it.title, it.body, it.sourcePath, it.sourceUrl) +
                it.headingPath + it.entitySlugs
        }
        assertTrue(strings.any { text -> text.any { it.code > 127 } })
        val marks = setOf(
            Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK,
        ).map { it.toInt() }
        assertEquals(emptyList<String>(), strings.filterNot { Normalizer.isNormalized(it, Normalizer.Form.NFC) })
        assertEquals(
            emptyList<String>(),
            strings.filter { text -> text.codePoints().anyMatch { Character.getType(it) in marks || it == 0x200D } },
        )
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
    fun aFailedLoadIsLoggedAndTheNextCallReadsAgain() = runBlocking {
        val opens = AtomicInteger()
        val bundle = KnowledgeBundle({ name ->
            if (opens.incrementAndGet() == 1) throw FileNotFoundException(name)
            KnowledgeTestFiles.source().open(name)
        })
        ShadowLog.clear()
        assertEquals(0, bundle.search().chunkTotal)
        assertEquals(1, ShadowLog.getLogsForTag("KnowledgeBundle").count { it.throwable is FileNotFoundException })
        assertEquals(582, bundle.search().chunkTotal)
    }

    @Test
    fun aCallerCancelledWhileItLoadsDoesNotThrowTheLoadAway() = runBlocking {
        val opens = AtomicInteger()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val bundle = KnowledgeBundle({ name ->
            opens.incrementAndGet()
            started.countDown()
            release.await()
            KnowledgeTestFiles.source().open(name)
        })
        try {
            val caller = launch(Dispatchers.Default, CoroutineStart.UNDISPATCHED) { bundle.search() }
            started.await()
            caller.cancel()
            release.countDown()
            caller.join()
            assertEquals(582, bundle.search().chunkTotal)
            assertEquals(2, opens.get())
        } finally {
            release.countDown()
        }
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

    private val ARGUMENTS = setOf("Fish", "Villager", "Crop")

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** The assets as they stand in the source tree (unit tests run in `app/`). */
object KnowledgeTestFiles {
    val assetsDir = File("src/main/assets/knowledge")

    fun source(): KnowledgeSource = KnowledgeSource { File(assetsDir, it).inputStream() }
}
