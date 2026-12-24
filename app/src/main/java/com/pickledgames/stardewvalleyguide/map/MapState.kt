package com.pickledgames.stardewvalleyguide.map

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu

// ASV-521: what the map draws and its session state. iOS `MapFeatureDependencies`, `MapFocus` and `MapTime`
// (`Packages/MapFeature/Sources/MapFeature/MapFeature.swift` at `034ccf35`) and the model half of
// `MapFeatureViewController` (`MapFeatureViewController.swift`: its section keys and words, its layers and time, its
// `sections` and `pinModels()`). The map saves nothing (gate G4): no `ListDisplayOptionsStore` is read or written.

/** The pin the map opens centred and zoomed on, and the layer it belongs to (turned on) (iOS `MapFocus`). */
data class MapFocus(
    /** A [MapPin.id]: `location:<id>` or `forage:<area>:<item>`. */
    val pinId: String,
    val layer: MapLayer,
)

/** The map's time choices, in game time (`900` = 9:00 AM) (iOS `MapTime`). */
object MapTime {
    /** The time the map opens at, and the time "Show on map" places a villager at: the app has no in-game clock. */
    const val DEFAULT: Int = 900

    /** 6:00 AM to 2:00 AM, on the hour: 21 choices. */
    val CHOICES: List<Int> = (600..2600 step 100).toList()
}

/**
 * What the map needs (iOS `MapFeatureDependencies`, less the image, which the screen draws): the pins, the farm's
 * season (the Forage layer shows the items that spawn in it), the villagers the Villagers layer places, where a
 * villager is at a game time (null: not placed), a forage item's name, and a game time's title ("9:00 AM").
 */
class MapInputs(
    val pins: MapPins = MapPins.EMPTY,
    val season: Season = Season.SPRING,
    val villagers: List<MapVillager> = emptyList(),
    val villagerLocation: (villagerId: String, time: Int) -> String? = { _, _ -> null },
    val itemName: (itemId: String) -> String? = { null },
    val timeTitle: (time: Int) -> String = { it.toString() },
) {
    /** A forage pin's name: its item's name, else its text, else its id. */
    fun name(pin: MapPin): String = pin.itemId?.let(itemName) ?: pin.text ?: pin.id
}

/**
 * The map's layers and time (iOS gate G4: stored nowhere, no store key; the screen keeps them across a tab switch
 * and rotation, A13), and the pins they draw. Opens on no layer
 * (or on [focus]'s layer) at [MapTime.DEFAULT]. Compose state, so a screen reading [layers], [time], [sections] or
 * [pinModels] redraws on a change.
 */
class MapState(private val inputs: MapInputs, val focus: MapFocus? = null) {
    private var layersValue: Set<MapLayer> by mutableStateOf(focus?.let { setOf(it.layer) } ?: emptySet())
    private var timeValue: Int by mutableStateOf(MapTime.DEFAULT)

    /** The layers on. */
    val layers: Set<MapLayer> get() = layersValue

    /** The game time the Villagers layer places villagers at. */
    val time: Int get() = timeValue

    fun setLayers(layers: Set<MapLayer>) {
        layersValue = layers
    }

    fun setTime(time: Int) {
        timeValue = time
    }

    /** The pill rows: Layers (None, Villagers, Forage, Both; None the default), then Time (21 choices, 9:00 AM). */
    fun sections(): List<ListDisplayOptionsMenu.Section> {
        val layerChoices = listOf(
            NONE_TITLE to emptySet(),
            VILLAGERS_TITLE to setOf(MapLayer.VILLAGERS),
            FORAGE_TITLE to setOf(MapLayer.FORAGE),
            BOTH_TITLE to setOf(MapLayer.VILLAGERS, MapLayer.FORAGE),
        )
        val current = layers
        val currentTime = time
        return listOf(
            ListDisplayOptionsMenu.Section(
                key = LAYERS_SECTION_KEY,
                title = LAYERS_TITLE,
                choices = layerChoices.map { (title, set) ->
                    ListDisplayOptionsMenu.Choice(title = title, isOn = current == set, isDefault = set.isEmpty()) {
                        setLayers(set)
                    }
                },
            ),
            ListDisplayOptionsMenu.Section(
                key = TIME_SECTION_KEY,
                title = TIME_TITLE,
                choices = MapTime.CHOICES.map { choice ->
                    ListDisplayOptionsMenu.Choice(
                        title = inputs.timeTitle(choice),
                        isOn = currentTime == choice,
                        isDefault = choice == MapTime.DEFAULT,
                    ) { setTime(choice) }
                },
            ),
        )
    }

    /**
     * The pins of the layers on (forage, then villagers at [time]), plus the focused forage pin, first, when no layer
     * drew it.
     */
    fun pinModels(): List<MapPinModel> {
        val on = layers
        val models = mutableListOf<MapPinModel>()
        if (MapLayer.FORAGE in on) {
            models += MapPinBuilder.foragePins(inputs.pins, inputs.season, inputs::name)
        }
        if (MapLayer.VILLAGERS in on) {
            models += MapPinBuilder.villagerPins(inputs.villagers, inputs.pins, time, inputs.villagerLocation)
        }
        val focus = focus
        if (focus != null && models.none { focus.pinId in it.memberPinIds }) {
            val pin = inputs.pins.pins.firstOrNull { it.id == focus.pinId }
            if (pin != null && pin.kind == MapPinKind.FORAGE) {
                models.addAll(0, MapPinBuilder.group(listOf(pin), inputs::name))
            }
        }
        return models
    }

    companion object {
        /** The sections' stable keys ([ListDisplayOptionsMenu.Section.key]). Never localized. */
        val LAYERS_SECTION_KEY: String = L("Layers")
        val TIME_SECTION_KEY: String = L("Time")

        val LAYERS_TITLE: String get() = tr("Layers")
        val TIME_TITLE: String get() = trc("MapFeature", "Time")
        val NONE_TITLE: String get() = tr("None")
        val VILLAGERS_TITLE: String get() = tr("Villagers")
        val FORAGE_TITLE: String get() = tr("Forage")
        val BOTH_TITLE: String get() = tr("Both")
    }
}
