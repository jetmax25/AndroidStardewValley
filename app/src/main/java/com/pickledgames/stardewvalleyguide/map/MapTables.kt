package com.pickledgames.stardewvalleyguide.map

import android.util.Log
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

// ASV-520: the MapPins table, typed through `GuideData.typedTable` and `GuideData.rawJson`. The types and their rules
// are iOS `GDMapImage`, `GDMapPin` and `GDMapPins` (`Packages/GuideData/Sources/GuideData/GDMap.swift` at `034ccf35`),
// decoded as `MapPinsTable` and `MapPinRow` decode them (`PipelineRows.swift`, "Map pins (SVG-325)") and read once as
// `PipelineGuideDataLoader.cachedMapPins` reads them. The map saves nothing (iOS gate G4).

/** The image the pins are measured on, in pixels (iOS `GDMapImage`). [name] is the asset name, `Rotated Map`. */
data class MapImage(val name: String, val width: Int, val height: Int)

/** iOS `GDMapPin.Kind`. */
enum class MapPinKind(val raw: String) {
    /** A `ScheduleLocations` row ([MapPin.locationId] is set). */
    LOCATION("location"),

    /** Where a forage item spawns ([MapPin.area], [MapPin.seasons], and [MapPin.itemId] or [MapPin.text] are set). */
    FORAGE("forage"),
    ;

    companion object {
        fun fromRaw(raw: String): MapPinKind? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * One pin (iOS `GDMapPin`). [x] and [y] are 0…1 against the image (x right, y down), never against a scroll view: a
 * view maps them through the image's aspect-fit rect.
 */
data class MapPin(
    /** `location:<locationId>` or `forage:<area>:<item slug>`. */
    val id: String,
    val kind: MapPinKind,
    val locationId: String? = null,
    /** The forage item; null for a location pin, or for a wiki name several items share (then [text] is set). */
    val itemId: String? = null,
    /** The forage name when [itemId] is null. */
    val text: String? = null,
    /** The forage spawn area (`secret-woods`). */
    val area: String? = null,
    val x: Double,
    val y: Double,
    /** The seasons the item spawns there; empty for a location pin. */
    val seasons: List<Season> = emptyList(),
)

/** Every pin, the image they are measured on, and the schedule locations the image does not show (iOS `GDMapPins`). */
data class MapPins(
    val image: MapImage?,
    /** By id. */
    val pins: List<MapPin>,
    /** `ScheduleLocations` ids with no pin because the image does not show them (the desert, Ginger Island). */
    val offMapLocationIds: List<String>,
) {
    /** The location pin for a `ScheduleLocations` id; null when it is off the map or unknown. */
    fun pin(locationId: String): MapPin? =
        pins.firstOrNull { it.kind == MapPinKind.LOCATION && it.locationId == locationId }

    /** Forage pins whose item spawns in [season]. */
    fun foragePins(season: Season): List<MapPin> =
        pins.filter { it.kind == MapPinKind.FORAGE && season in it.seasons }

    companion object {
        /** No table: no image, no pins. */
        val EMPTY = MapPins(image = null, pins = emptyList(), offMapLocationIds = emptyList())
    }
}

/**
 * Reads `MapPins.json` once per instance (iOS `PipelineGuideDataLoader.mapPins()`). A table that cannot be read or
 * decoded, a missing `meta` (or `meta.image`, `meta.offMap`) included, is [MapPins.EMPTY]: the failure goes to
 * [onLoadError] as `MapPins: <reason>` and is never thrown, as iOS records a load error and returns `.empty`.
 */
class MapTables(
    private val guideData: GuideData,
    private val onLoadError: (String) -> Unit = ::logLoadError,
) {
    /** Guards only the read-once [cached] value, so two first calls never read the table twice. */
    private val lock = Mutex()
    private var cached: MapPins? = null

    suspend fun mapPins(): MapPins = lock.withLock { cached ?: load().also { cached = it } }

    private suspend fun load(): MapPins = try {
        val rows = guideData.typedTable(TABLE, MapPinRowJson::class.java).rows
        // `GuideTable` ignores `meta` (`guidedata/GuideTable.kt`), so it is read beside the rows, through the same cache.
        val meta = guideData.rawJson("$TABLE.json")["meta"]?.let { META_ADAPTER.fromJsonValue(it) }
            ?: throw IllegalStateException("no meta")
        MapPins(
            image = MapImage(meta.image.name, meta.image.width, meta.image.height),
            pins = rows.mapNotNull(MapPinRowJson::toPin).sortedBy { it.id },
            offMapLocationIds = meta.offMap.sorted(),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onLoadError("$TABLE: ${e.message ?: e.javaClass.simpleName}")
        MapPins.EMPTY
    }

    /** `MapPins.json`'s `meta` (iOS `MapPinsTable.Meta`): both fields required. */
    internal data class MetaJson(val image: ImageJson, val offMap: List<String>) {
        data class ImageJson(val name: String, val width: Int, val height: Int)
    }

    /** One `MapPins.json` row as parsed (iOS `MapPinRow`): kind and seasons stay strings so an unknown one drops it. */
    internal data class MapPinRowJson(
        val id: String,
        val kind: String,
        val locationId: String?,
        val itemId: String?,
        val text: String?,
        val area: String?,
        val x: Double,
        val y: Double,
        val seasons: List<String>,
    ) {
        /** Null for an unknown kind or season, or for `x` or `y` outside 0…1 (bounds included), as iOS `dto`. */
        fun toPin(): MapPin? {
            val kind = MapPinKind.fromRaw(kind) ?: return null
            if (x !in 0.0..1.0 || y !in 0.0..1.0) return null
            // Not `Season.fromRaw`, which reads an unknown season as spring: iOS drops the row.
            val decoded = seasons.mapNotNull { raw -> Season.entries.firstOrNull { it.raw == raw } }
            if (decoded.size != seasons.size) return null
            return MapPin(id, kind, locationId, itemId, text, area, x, y, decoded)
        }
    }

    companion object {
        const val TABLE = "MapPins"
        private const val TAG = "MapTables"

        private val META_ADAPTER =
            Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build().adapter(MetaJson::class.java)

        private fun logLoadError(message: String) {
            try {
                Log.w(TAG, message)
            } catch (_: RuntimeException) {
                // Plain JVM tests have no android.util.Log.
            }
        }
    }
}
