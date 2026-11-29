package com.pickledgames.stardewvalleyguide.guidedata

import android.content.res.AssetManager
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.buffer
import okio.source
import java.io.File
import java.io.InputStream
import java.lang.reflect.Type
import java.util.concurrent.ConcurrentHashMap

/** Where the `guidedata/` files are read from: the APK's assets in the app, the source tree in JVM tests. */
fun interface GuideDataSource {
    /** Opens `guidedata/<path>`, e.g. `Items.json` or `Packs/test/manifest.json`. */
    fun open(path: String): InputStream
}

class AssetGuideDataSource(private val assets: AssetManager) : GuideDataSource {
    override fun open(path: String): InputStream = assets.open("$DIRECTORY/$path")

    companion object {
        const val DIRECTORY = "guidedata"
    }
}

class FileGuideDataSource(private val root: File) : GuideDataSource {
    override fun open(path: String): InputStream = File(root, path).inputStream()
}

/**
 * The guide data tables copied from the iOS app (decision A1). Each table is parsed once, on first
 * use, on [ioDispatcher], and kept for the life of this object. Callers suspend; nothing parses on
 * the calling thread.
 */
class GuideData(
    private val source: GuideDataSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    private val cache = ConcurrentHashMap<String, Lazy<Any>>()

    suspend fun manifest(): GuideDataManifest = load(MANIFEST, GuideDataManifest::class.java)

    suspend fun items(): GuideTable<ItemRow> = typedTable("Items", ItemRow::class.java)
    suspend fun villagers(): GuideTable<VillagerRow> = typedTable("Villagers", VillagerRow::class.java)
    suspend fun giftTastes(): GuideTable<GiftTasteRow> = typedTable("GiftTastes", GiftTasteRow::class.java)
    suspend fun bundles(): GuideTable<BundleRow> = typedTable("Bundles", BundleRow::class.java)
    suspend fun bundleSlots(): GuideTable<BundleSlotRow> = typedTable("BundleSlots", BundleSlotRow::class.java)
    suspend fun fish(): GuideTable<FishRow> = typedTable("Fish", FishRow::class.java)
    suspend fun crops(): GuideTable<CropRow> = typedTable("Crops", CropRow::class.java)
    suspend fun museum(): GuideTable<MuseumRow> = typedTable("Museum", MuseumRow::class.java)
    suspend fun recipes(): GuideTable<RecipeRow> = typedTable("Recipes", RecipeRow::class.java)
    suspend fun craftingRecipes(): GuideTable<CraftingRecipeRow> = typedTable("CraftingRecipes", CraftingRecipeRow::class.java)
    suspend fun festivals(): GuideTable<FestivalRow> = typedTable("Festivals", FestivalRow::class.java)
    suspend fun schedules(): GuideTable<ScheduleRow> = typedTable("Schedules", ScheduleRow::class.java)

    /**
     * The item graph (iOS `ItemGraphIndex`) over `Items`, `GiftTastes`, standard `Bundles`, `Recipes` and `Museum`.
     * Built once on [ioDispatcher] and kept, like a table.
     */
    suspend fun itemGraph(): ItemGraph {
        val items = items().rows
        val giftTastes = giftTastes().rows
        val bundles = bundles().rows
        val recipes = recipes().rows
        val museum = museum().rows
        return cached(ITEM_GRAPH) {
            // "Needed for" lists only standard bundles: remixed ones exist only in Remixed mode (iOS SVG-204).
            ItemGraph(items, giftTastes, bundles.filter { it.variant == STANDARD_BUNDLE_VARIANT }, recipes, museum)
        }
    }

    /**
     * Any envelope file as untyped rows, by its path under `guidedata/` (`"Walnuts.json"`,
     * `"Packs/test/Villagers.json"`). For tables no sprint has typed yet.
     */
    suspend fun untypedTable(path: String): GuideTable<UntypedRow> =
        checked(
            path.substringAfterLast('/').removeSuffix(".json"), path,
            load(path, Types.newParameterizedType(GuideTable::class.java, UNTYPED_ROW)),
        )

    /** Any JSON file under `guidedata/` as a parsed object, e.g. a content pack's `manifest.json`. */
    suspend fun rawJson(path: String): Map<String, Any?> = load(path, UNTYPED_ROW)

    /**
     * The top-level table `<name>.json` with rows of type [row], with the same envelope checks as the typed tables
     * above. Lets a ticket type another table in its own file, e.g. `typedTable("Walnuts", WalnutRow::class.java)`.
     */
    suspend fun <R> typedTable(name: String, row: Class<R>): GuideTable<R> =
        checked(name, "$name.json", load("$name.json", Types.newParameterizedType(GuideTable::class.java, row)))

    /** As iOS `PipelineGuideDataLoader`: refuse a file that is not the expected table or schema. */
    private fun <R> checked(name: String, path: String, table: GuideTable<R>): GuideTable<R> {
        check(table.table == name) { "guidedata/$path holds table '${table.table}', expected '$name'" }
        check(table.schemaVersion == SCHEMA_VERSION) {
            "guidedata/$path has schemaVersion ${table.schemaVersion}, this app reads $SCHEMA_VERSION"
        }
        return table
    }

    private suspend fun <T> load(path: String, type: Type): T =
        // One parse per (path, type).
        cached("$path|${type.typeName}") { parse<T>(path, type) }

    /** Runs [build] once per [key] on [ioDispatcher] and keeps its result; a failure is not cached, so the next call retries and rethrows. */
    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> cached(key: String, build: () -> T): T = withContext(ioDispatcher) {
        val entry = cache.getOrPut(key) { lazy { build() as Any } }
        try {
            entry.value as T
        } catch (e: Exception) {
            cache.remove(key, entry)
            throw e
        }
    }

    private fun <T> parse(path: String, type: Type): T {
        val adapter: JsonAdapter<T> = moshi.adapter(type)
        return source.open(path).source().buffer().use { adapter.fromJson(it) }
            ?: throw IllegalStateException("guidedata/$path is JSON null")
    }

    companion object {
        const val MANIFEST = "MANIFEST.json"

        /** iOS `GDBundle.standardVariant`. */
        const val STANDARD_BUNDLE_VARIANT = "standard"
        private const val ITEM_GRAPH = "ItemGraph|graph"

        /** The envelope schema every table carries at the pinned iOS commit. */
        const val SCHEMA_VERSION = 1
        private val UNTYPED_ROW: Type =
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    }
}
