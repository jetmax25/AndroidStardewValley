package com.pickledgames.stardewvalleyguide.map

import com.pickledgames.stardewvalleyguide.farm.Season

// ASV-521: the pins each layer draws, iOS `MapPinBuilder`, `MapPinModel`, `MapLayer` and `MapVillager`
// (`Packages/MapFeature/Sources/MapFeature/MapPinBuilder.swift` at `034ccf35`). Pure. Ids and names are sorted with
// `String.compareTo`, which orders these ASCII strings as Swift's `<` on `String` does.

/** A pin layer (iOS `MapLayer`). [raw] is the `layer` argument of `MapRoutes.mapFocus`: never change it. */
enum class MapLayer(val raw: String) {
    VILLAGERS("villagers"),
    FORAGE("forage"),
    ;

    companion object {
        /** The layer of a route's `layer` argument; null for null or an unknown word. */
        fun fromRaw(raw: String?): MapLayer? = entries.firstOrNull { it.raw == raw }
    }
}

/** One pin the map draws: a point and the names stacked on it (iOS `MapPinModel`). */
data class MapPinModel(
    /** The [MapPin.id] of a villager pin's location (`location:<id>`), or of the first (A–Z) forage pin of an area. */
    val id: String,
    val layer: MapLayer,
    /** Normalized 0…1 against the image. */
    val x: Double,
    val y: Double,
    /** The names drawn, A–Z. */
    val lines: List<String>,
    /** Every [MapPin.id] this pin stands for: a focus on any of them is a focus on this pin. */
    val memberPinIds: Set<String>,
)

/** A villager the map can place: the Villagers id and the name drawn (iOS `MapVillager`). */
data class MapVillager(val id: String, val name: String)

/** Builds the pins of each layer from [MapPins] (iOS `MapPinBuilder`). Pure. */
object MapPinBuilder {
    /**
     * One pin per location with a villager at [time]: [location] answers a villager's `ScheduleLocations` id at a
     * game time. A villager whose answer is null, off the map, or without a pin is left out. Several villagers at one
     * location share its pin, names A–Z. Pins by id.
     */
    fun villagerPins(
        villagers: List<MapVillager>,
        pins: MapPins,
        time: Int,
        location: (villagerId: String, time: Int) -> String?,
    ): List<MapPinModel> {
        val namesByPin = mutableMapOf<String, MutableList<String>>()
        val pinById = mutableMapOf<String, MapPin>()
        for (villager in villagers) {
            val locationId = location(villager.id, time) ?: continue
            val pin = pins.pin(locationId) ?: continue
            namesByPin.getOrPut(pin.id) { mutableListOf() } += villager.name
            pinById[pin.id] = pin
        }
        return namesByPin.keys.sorted().mapNotNull { id ->
            val pin = pinById[id] ?: return@mapNotNull null
            val names = namesByPin[id] ?: return@mapNotNull null
            MapPinModel(pin.id, MapLayer.VILLAGERS, pin.x, pin.y, names.sorted(), setOf(pin.id))
        }
    }

    /** One pin per forage area with an item that spawns in [season] ([MapPins.foragePins]), its items A–Z. */
    fun foragePins(pins: MapPins, season: Season, name: (MapPin) -> String): List<MapPinModel> =
        group(pins.foragePins(season), name)

    /**
     * The forage pins in [members] as one pin per area (a pin with no area is its own), as [foragePins] draws them:
     * at the area's first pin by id, its names deduplicated A–Z, every member id kept. [MapState.pinModels] also draws
     * a focused out-of-season pin with it.
     */
    internal fun group(members: List<MapPin>, name: (MapPin) -> String): List<MapPinModel> {
        val byArea = members.groupBy { it.area ?: it.id }
        return byArea.keys.sorted().mapNotNull { area ->
            val group = byArea[area]?.sortedBy { it.id } ?: return@mapNotNull null
            val first = group.firstOrNull() ?: return@mapNotNull null
            MapPinModel(
                id = first.id,
                layer = MapLayer.FORAGE,
                x = first.x,
                y = first.y,
                lines = group.map(name).toSet().sorted(),
                memberPinIds = group.map { it.id }.toSet(),
            )
        }
    }
}
