package com.pickledgames.stardewvalleyguide.assistant

import android.content.res.AssetManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.buffer
import okio.source
import java.io.InputStream

/** Opens a file of `assets/knowledge/`: the APK's assets in the app, the source tree or a stream in JVM tests. */
fun interface KnowledgeSource {
    fun open(name: String): InputStream
}

class AssetKnowledgeSource(private val assets: AssetManager) : KnowledgeSource {
    override fun open(name: String): InputStream = assets.open("knowledge/$name")
}

/**
 * The guide knowledge copied from the iOS app (`tools/sync_ios_knowledge.py`), and its search index. Both are
 * built on the first [search] call, on [ioDispatcher], and kept for the life of this object. A missing or broken
 * file gives a search with no chunks and no routes (iOS throws and then has no assistant).
 */
class KnowledgeBundle(
    private val source: KnowledgeSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Mutex()

    @Volatile
    private var loaded: KnowledgeSearch? = null

    suspend fun search(): KnowledgeSearch = loaded ?: lock.withLock {
        loaded ?: withContext(ioDispatcher) { load() }.also { loaded = it }
    }

    private fun load(): KnowledgeSearch =
        try {
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            KnowledgeSearch(
                chunks = read(moshi, CHUNKS, KnowledgeChunksFile::class.java).chunks,
                entityRoutes = read(moshi, ROUTES, EntityRoutesFile::class.java).entities,
            )
        } catch (e: Exception) {
            KnowledgeSearch(emptyList(), emptyList())
        }

    private fun <T> read(moshi: Moshi, name: String, type: Class<T>): T =
        source.open(name).source().buffer().use { requireNotNull(moshi.adapter(type).fromJson(it)) }

    companion object {
        const val CHUNKS = "knowledge_chunks.json"
        const val ROUTES = "entity_routes.json"
    }
}
