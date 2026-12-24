package com.pickledgames.stardewvalleyguide.assistant

import android.content.res.AssetManager
import android.util.Log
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
 * built on the first [search] call, on [ioDispatcher], and kept for the life of this object: keep one instance.
 * A missing or broken file is logged and gives a search with no chunks and no routes, as iOS's assistant does
 * (`AppLaunchCoordinator.swift:301-309`). That one is not kept, so the next call reads the files again (iOS loads
 * them each time the chat is opened).
 */
class KnowledgeBundle(
    private val source: KnowledgeSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Mutex()

    @Volatile
    private var loaded: KnowledgeSearch? = null

    suspend fun search(): KnowledgeSearch = loaded ?: lock.withLock {
        // Kept inside the block: a caller cancelled while it loads must not throw the result away.
        loaded ?: withContext(ioDispatcher) {
            load()?.also { loaded = it } ?: KnowledgeSearch(emptyList(), emptyList())
        }
    }

    private fun load(): KnowledgeSearch? =
        try {
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            KnowledgeSearch(
                chunks = read(moshi, CHUNKS, KnowledgeChunksFile::class.java).chunks,
                entityRoutes = read(moshi, ROUTES, EntityRoutesFile::class.java).entities,
            )
        } catch (e: Exception) {
            Log.w(TAG, "The guide knowledge did not load", e)
            null
        }

    private fun <T> read(moshi: Moshi, name: String, type: Class<T>): T =
        source.open(name).source().buffer().use { requireNotNull(moshi.adapter(type).fromJson(it)) }

    companion object {
        private const val TAG = "KnowledgeBundle"
        const val CHUNKS = "knowledge_chunks.json"
        const val ROUTES = "entity_routes.json"
    }
}
