package com.pickledgames.stardewvalleyguide.map

import com.pickledgames.stardewvalleyguide.farm.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fixture pins: two locations, one off-map id, forage in two areas (iOS `MapFixture`, `MapFeatureTests.swift`). */
internal object MapFixture {
    val pins = MapPins(
        image = MapImage("Rotated Map", 538, 818),
        pins = listOf(
            MapPin(
                "location:pierres-general-store", MapPinKind.LOCATION, locationId = "pierres-general-store",
                x = 0.5, y = 0.25,
            ),
            MapPin("location:trailer", MapPinKind.LOCATION, locationId = "trailer", x = 0.4, y = 0.3),
            MapPin(
                "forage:backwoods:grape", MapPinKind.FORAGE, itemId = "(O)398", area = "backwoods",
                x = 0.8, y = 0.4, seasons = listOf(Season.SUMMER),
            ),
            MapPin(
                "forage:backwoods:leek", MapPinKind.FORAGE, itemId = "(O)20", area = "backwoods",
                x = 0.8, y = 0.4, seasons = listOf(Season.SPRING),
            ),
            MapPin(
                "forage:beach:coral", MapPinKind.FORAGE, text = "Coral", area = "beach",
                x = 0.2, y = 0.9, seasons = listOf(Season.SPRING, Season.SUMMER, Season.FALL, Season.WINTER),
            ),
        ),
        offMapLocationIds = listOf("calico-desert"),
    )

    fun name(pin: MapPin): String = when (pin.itemId) {
        "(O)398" -> "Grape"
        "(O)20" -> "Leek"
        else -> pin.text ?: pin.id
    }
}

/**
 * [MapState] (ASV-521): the model half of iOS `MapScreenTests` (`MapFeatureTests.swift` at `034ccf35`); the drawn half
 * is ASV-523's.
 */
class MapStateTest {

    /** iOS `MapScreenTests.deps`: summer, Pierre, Grape named, times titled `t<time>`. */
    private fun inputs(location: (String, Int) -> String? = { _, _ -> "pierres-general-store" }) = MapInputs(
        pins = MapFixture.pins,
        season = Season.SUMMER,
        villagers = listOf(MapVillager("Pierre", "Pierre")),
        villagerLocation = location,
        itemName = { if (it == "(O)398") "Grape" else null },
        timeTitle = { "t$it" },
    )

    /** A focus on an out-of-season forage pin still draws it (Leek is Spring-only; the farm is in Summer). */
    @Test
    fun aFocusedOutOfSeasonPinIsStillDrawn() {
        val state = MapState(inputs(), MapFocus("forage:backwoods:leek", MapLayer.FORAGE))
        assertTrue(state.pinModels().any { "forage:backwoods:leek" in it.memberPinIds })
        assertEquals("the focus's layer is on", setOf(MapLayer.FORAGE), state.layers)
    }

    /** The pill rows: each layer choice draws its pins; a time choice asks the resolver at that time. */
    @Test
    fun layerAndTimeChoicesRedrawThePins() {
        val times = mutableListOf<Int>()
        val state = MapState(
            inputs { _, time ->
                times += time
                if (time >= 1200) "trailer" else "pierres-general-store"
            },
        )
        val sections = state.sections()
        assertEquals(listOf("Layers", "Time"), sections.map { it.title })
        assertEquals(listOf("Layers", "Time"), sections.map { it.key })
        assertEquals(listOf("None", "Villagers", "Forage", "Both"), sections[0].choices.map { it.title })
        assertEquals("None", sections[0].fallback?.title)
        assertEquals(21, sections[1].choices.size)
        assertEquals("t900", sections[1].choices.firstOrNull { it.isOn }?.title)
        assertEquals("t900", sections[1].fallback?.title)

        assertEquals("None", sections[0].choices.single { it.isOn }.title)
        sections[0].choices[2].select()
        assertEquals("Forage", state.sections()[0].choices.single { it.isOn }.title)
        assertEquals(listOf(MapLayer.FORAGE, MapLayer.FORAGE), state.pinModels().map { it.layer })
        assertTrue("the villagers layer is off", times.isEmpty())
        state.sections()[0].choices[3].select()
        assertEquals("Both", state.sections()[0].choices.single { it.isOn }.title)
        assertEquals(
            listOf("location:pierres-general-store"),
            state.pinModels().filter { it.layer == MapLayer.VILLAGERS }.map { it.id },
        )
        assertEquals(900, times.last())
        state.sections()[1].choices.first { it.title == "t1300" }.select()
        assertEquals(
            listOf("location:trailer"),
            state.pinModels().filter { it.layer == MapLayer.VILLAGERS }.map { it.id },
        )
        assertEquals(1300, times.last())
        assertEquals("t1300", state.sections()[1].choices.firstOrNull { it.isOn }?.title)
        assertEquals("Both", state.sections()[0].choices.single { it.isOn }.title)
        state.sections()[0].choices[0].select()
        assertEquals("None", state.sections()[0].choices.single { it.isOn }.title)
        assertTrue(state.pinModels().isEmpty())
    }

    /** Layers and time are one visit's state: a new state opens on None at 9:00 AM (model half of iOS's G4 test). */
    @Test
    fun aNewStateOpensOnNoneAt900() {
        val first = MapState(inputs())
        first.setLayers(setOf(MapLayer.VILLAGERS, MapLayer.FORAGE))
        first.setTime(1500)
        assertEquals(setOf(MapLayer.VILLAGERS, MapLayer.FORAGE), first.layers)
        assertEquals(1500, first.time)
        val second = MapState(inputs())
        assertEquals(emptySet<MapLayer>(), second.layers)
        assertEquals(900, second.time)
    }

    /**
     * Android-only (ASV-521 mutation check): the focused forage pin no layer drew comes first; a focus a layer drew is
     * not drawn twice; a focus on a location pin adds nothing (iOS `pinModels()`).
     */
    @Test
    fun aFocusedPinNoLayerDrewComesFirstAndOnce() {
        val leek = MapState(inputs(), MapFocus("forage:backwoods:leek", MapLayer.FORAGE))
        leek.setLayers(setOf(MapLayer.VILLAGERS, MapLayer.FORAGE))
        assertEquals(
            listOf(
                "forage:backwoods:leek", "forage:backwoods:grape", "forage:beach:coral",
                "location:pierres-general-store",
            ),
            leek.pinModels().map { it.id },
        )
        val grape = MapState(inputs(), MapFocus("forage:backwoods:grape", MapLayer.FORAGE))
        assertEquals(listOf("forage:backwoods:grape", "forage:beach:coral"), grape.pinModels().map { it.id })
        val trailer = MapState(inputs(), MapFocus("location:trailer", MapLayer.VILLAGERS))
        assertEquals(listOf("location:pierres-general-store"), trailer.pinModels().map { it.id })
        // A focus on an area's second item, drawn inside its area's pin (by member, not by the pin's id): no extra pin.
        val twoInOneArea = MapPins(
            image = null,
            pins = listOf(
                MapPin(
                    "forage:backwoods:grape", MapPinKind.FORAGE, itemId = "(O)398", area = "backwoods",
                    x = 0.8, y = 0.4, seasons = listOf(Season.SUMMER),
                ),
                MapPin(
                    "forage:backwoods:spice-berry", MapPinKind.FORAGE, itemId = "(O)396", area = "backwoods",
                    x = 0.8, y = 0.4, seasons = listOf(Season.SUMMER),
                ),
            ),
            offMapLocationIds = emptyList(),
        )
        val spiceBerry = MapState(
            MapInputs(pins = twoInOneArea, season = Season.SUMMER),
            MapFocus("forage:backwoods:spice-berry", MapLayer.FORAGE),
        )
        val drawn = spiceBerry.pinModels()
        assertEquals(listOf("forage:backwoods:grape"), drawn.map { it.id })
        assertEquals(setOf("forage:backwoods:grape", "forage:backwoods:spice-berry"), drawn.single().memberPinIds)
    }

    /** Android-only (ASV-521 mutation check): a forage pin's name is its item's, else its text, else its id. */
    @Test
    fun aForagePinIsNamedByItsItemThenItsTextThenItsId() {
        val inputs = inputs()
        val pin = MapPin("forage:woods:x", MapPinKind.FORAGE, itemId = "(O)398", text = "Text", x = 0.0, y = 0.0)
        assertEquals("Grape", inputs.name(pin))
        assertEquals("Text", inputs.name(pin.copy(itemId = "(O)1")))
        assertEquals("forage:woods:x", inputs.name(pin.copy(itemId = null, text = null)))
        val summer = MapState(inputs).apply { setLayers(setOf(MapLayer.FORAGE)) }.pinModels()
        assertEquals(listOf(listOf("Grape"), listOf("Coral")), summer.map { it.lines })
    }
}
