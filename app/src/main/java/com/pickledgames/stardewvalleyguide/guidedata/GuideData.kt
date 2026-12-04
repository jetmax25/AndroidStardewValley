package com.pickledgames.stardewvalleyguide.guidedata

import android.content.res.AssetManager
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.buffer
import okio.source
import java.io.File
import java.io.InputStream
import java.lang.reflect.Type
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/** Where the `guidedata/` files are read from: the APK's assets in the app, the source tree in JVM tests. */
fun interface GuideDataSource {
    /** Opens `guidedata/<path>`, e.g. `Items.json` or `Packs/test/manifest.json`. */
    fun open(path: String): InputStream

    /**
     * The names of the entries directly under `guidedata/<path>` (e.g. `Packs` → the pack folders); empty when
     * [path] is a file, missing or the source cannot list. The default lists nothing, so a source built as a lambda
     * simply has no content packs.
     */
    fun list(path: String): List<String> = emptyList()
}

class AssetGuideDataSource(private val assets: AssetManager) : GuideDataSource {
    override fun open(path: String): InputStream = assets.open("$DIRECTORY/$path")

    override fun list(path: String): List<String> =
        try {
            assets.list("$DIRECTORY/$path")?.toList().orEmpty()
        } catch (e: java.io.IOException) {
            emptyList()
        }

    companion object {
        const val DIRECTORY = "guidedata"
    }
}

class FileGuideDataSource(private val root: File) : GuideDataSource {
    override fun open(path: String): InputStream = File(root, path).inputStream()

    override fun list(path: String): List<String> = File(root, path).list()?.toList().orEmpty()
}

/**
 * The guide data tables copied from the iOS app (decision A1). Each table is parsed once, on first
 * use, on [ioDispatcher], and kept for the life of this object. Callers suspend; nothing parses on
 * the calling thread.
 *
 * Content packs (iOS `ContentPacks.swift` at `034ccf35`): [setActivePacks] makes a set of `Packs/<id>/` packs active;
 * from then on [villagers], [giftTastes] and [itemGraph] answer with vanilla + those packs (add and override, never
 * delete), and with the vanilla tables, unchanged, while none is active. Fixture packs (`"fixture": true`) are test
 * data: listed and merged only when [includeFixturePacks] is set, which only tests do (BACKLOG 5.6).
 */
class GuideData(
    private val source: GuideDataSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
    private val includeFixturePacks: Boolean = false,
) {
    private val cache = ConcurrentHashMap<String, Lazy<Any>>()

    private val packErrors: MutableList<String> = Collections.synchronizedList(ArrayList())
    private val packs = ContentPacks(source, moshi) { packErrors += it }
    private val loadedPacks = ConcurrentHashMap<String, Lazy<LoadedPack>>()

    /** Guards [activeIds] and [generation] together, so a reader always sees a matching pair. */
    private val packLock = Any()
    private var activeIds: List<String> = emptyList()
    private val generation = MutableStateFlow(0)

    /** The merged view of one generation; rebuilt when [packGeneration] moves. */
    @Volatile
    private var merged: MergedPackView? = null
    private val mergeLock = Mutex()

    private class MergedPackView(
        val generation: Int,
        val villagers: GuideTable<VillagerRow>,
        val giftTastes: GuideTable<GiftTasteRow>,
        val itemGraph: ItemGraph,
    )

    /** Moves (by one) on every change of [activePacks], so a reader that built an index can tell it is stale. */
    val packGeneration: StateFlow<Int> = generation.asStateFlow()

    /** The pack ids merged now, sorted; empty is the vanilla game. */
    val activePacks: List<String> get() = synchronized(packLock) { activeIds }

    suspend fun manifest(): GuideDataManifest = load(MANIFEST, GuideDataManifest::class.java)

    suspend fun items(): GuideTable<ItemRow> = typedTable("Items", ItemRow::class.java)

    /** The villagers: vanilla + the active packs' (by name), or [vanillaVillagers] itself while no pack is active. */
    suspend fun villagers(): GuideTable<VillagerRow> = mergedView()?.villagers ?: vanillaVillagers()

    /** The gift tastes: vanilla with the active packs' rows and overrides, or [vanillaGiftTastes] itself while none is. */
    suspend fun giftTastes(): GuideTable<GiftTasteRow> = mergedView()?.giftTastes ?: vanillaGiftTastes()

    /** `Villagers.json` whatever packs are active (widgets and other vanilla readers, iOS `vanillaVillagerIDs`). */
    suspend fun vanillaVillagers(): GuideTable<VillagerRow> = typedTable("Villagers", VillagerRow::class.java)

    /** `GiftTastes.json` whatever packs are active; pack overrides never reach it. */
    suspend fun vanillaGiftTastes(): GuideTable<GiftTasteRow> = typedTable("GiftTastes", GiftTasteRow::class.java)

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
     * Built once on [ioDispatcher] and kept, like a table. While a pack is active it is the merged graph (the
     * pack's items and gift rows added, its overrides applied, still standard bundles only), built once per
     * [packGeneration].
     */
    suspend fun itemGraph(): ItemGraph = mergedView()?.itemGraph ?: vanillaItemGraph()

    /** The graph over the vanilla tables, whatever packs are active. */
    suspend fun vanillaItemGraph(): ItemGraph {
        val items = items().rows
        val giftTastes = vanillaGiftTastes().rows
        val bundles = bundles().rows
        val recipes = recipes().rows
        val museum = museum().rows
        return cached(ITEM_GRAPH) {
            // "Needed for" lists only standard bundles: remixed ones exist only in Remixed mode (iOS SVG-204).
            ItemGraph(items, giftTastes, bundles.filter { it.variant == STANDARD_BUNDLE_VARIANT }, recipes, museum)
        }
    }

    /**
     * The packs a farm may turn on: every `Packs/<id>/` with a readable manifest, sorted by id, at most
     * [ContentPacks.MAX_PACKS]; fixture packs only when [includeFixturePacks]. Read once.
     */
    suspend fun installedPacks(): List<ContentPack> =
        discoveredPacks().map { it.pack }.filter { includeFixturePacks || !it.isFixture }

    /**
     * Makes [ids] (deduplicated, sorted, limited to [installedPacks], at most [ContentPacks.MAX_PACKS]) the merged
     * packs; an unknown or hidden id is ignored. Returns whether the active set changed: only then does
     * [packGeneration] move (by one) and the merged view rebuild; an unchanged set keeps every cache.
     */
    suspend fun setActivePacks(ids: Collection<String>): Boolean {
        val visible = installedPacks().mapTo(HashSet()) { it.id }
        val normalized = ids.toSet().filter { it in visible }.sorted().take(ContentPacks.MAX_PACKS)
        synchronized(packLock) {
            if (normalized == activeIds) return false
            activeIds = normalized
            generation.value += 1
            return true
        }
    }

    /** What reading the packs logged (a dropped row, a skipped override, a pack too large): iOS `loadErrors`. */
    fun packLoadErrors(): List<String> = synchronized(packErrors) { packErrors.toList() }

    private suspend fun discoveredPacks(): List<DiscoveredPack> = cached(PACKS) { packs.discover() }

    /**
     * The merged view for the active packs, or null while none is active. Built on [ioDispatcher], once per
     * generation: readers that ask together wait on [mergeLock] for the one build (and its errors are logged once).
     */
    private suspend fun mergedView(): MergedPackView? {
        current()?.let { return it }
        // ASV-409: no pack active reads the vanilla tables at once, never waiting behind a build of an older generation.
        if (synchronized(packLock) { activeIds.isEmpty() }) return null
        return mergeLock.withLock {
            val (ids, gen) = synchronized(packLock) { activeIds to generation.value }
            if (ids.isEmpty()) return@withLock null
            merged?.let { if (it.generation == gen) return@withLock it }
            buildMergedView(ids, gen)
        }
    }

    /** The cached view when it is the current generation's; null otherwise (or while no pack is active). */
    private fun current(): MergedPackView? = synchronized(packLock) {
        merged?.takeIf { activeIds.isNotEmpty() && it.generation == generation.value }
    }

    private suspend fun buildMergedView(ids: List<String>, gen: Int): MergedPackView {
        val villagers = vanillaVillagers()
        val giftTastes = vanillaGiftTastes()
        val items = items().rows
        val bundles = bundles().rows
        val recipes = recipes().rows
        val museum = museum().rows
        val byId = discoveredPacks().associateBy { it.pack.id }
        return withContext(ioDispatcher) {
            val loaded = ids.mapNotNull { byId[it] }.map { pack ->
                loadedPacks.getOrPut(pack.pack.id) { lazy { packs.load(pack) } }.value
            }
            val result = ContentPackMerge.merge(villagers.rows, giftTastes.rows, items, loaded)
            packErrors += result.errors
            val graph = ItemGraph(
                result.items, result.giftTastes,
                // BACKLOG 8.3.8: the merged graph re-applies the filter, so a remixed bundle never shows in "Needed for".
                bundles.filter { it.variant == STANDARD_BUNDLE_VARIANT }, recipes, museum,
            )
            val view = MergedPackView(
                gen,
                // iOS `GDVillager.id` is the name (`GDVillager.swift:11`): a pack villager reads, joins its renamed
                // gift rows and stores friendship under its name, never `<pack>:`. Vanilla rows already have id == name.
                villagers.copy(rows = result.villagers.map { if (it.id == it.name) it else it.copy(id = it.name) }),
                giftTastes.copy(rows = result.giftTastes),
                graph,
            )
            synchronized(packLock) { if (generation.value == gen) merged = view }
            view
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
        private const val PACKS = "Packs|discovered"

        /** The envelope schema every table carries at the pinned iOS commit. */
        const val SCHEMA_VERSION = 1
        private val UNTYPED_ROW: Type =
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    }
}
