package com.pickledgames.stardewvalleyguide.map

import com.pickledgames.stardewvalleyguide.farm.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * [MapPinBuilder] (ASV-521): iOS `MapPinBuilderTests`
 * (`Packages/MapFeature/Tests/MapFeatureTests/MapFeatureTests.swift` at `034ccf35`), case by case, over [MapFixture].
 */
class MapPinBuilderTest {

    /** With season Summer, a Spring-only forage pin is filtered out and a Summer one is kept. */
    @Test
    fun summerKeepsTheSummerPinAndDropsTheSpringOnlyOne() {
        val summer = MapPinBuilder.foragePins(MapFixture.pins, Season.SUMMER, MapFixture::name)
        val backwoods = summer.firstOrNull { "forage:backwoods:grape" in it.memberPinIds }
        assertEquals(listOf("Grape"), backwoods?.lines)
        assertFalse(summer.any { "forage:backwoods:leek" in it.memberPinIds })
        val spring = MapPinBuilder.foragePins(MapFixture.pins, Season.SPRING, MapFixture::name)
        assertEquals(listOf("Leek"), spring.firstOrNull { "forage:backwoods:leek" in it.memberPinIds }?.lines)
        assertEquals("one pin per area", 2, spring.size)
        assertEquals(
            "text, no item id",
            listOf("Coral"),
            spring.firstOrNull { "forage:beach:coral" in it.memberPinIds }?.lines,
        )
    }

    /** The resolver places a villager; a null answer or an off-map location is left out (gate G3). */
    @Test
    fun villagersArePlacedByTheResolverAndNilOrOffMapIsOmitted() {
        val villagers = listOf("Abigail", "Pierre", "Penny", "Sandy", "Caroline").map { MapVillager(it, it) }
        val asked = mutableMapOf<String, Int>()
        val pins = MapPinBuilder.villagerPins(villagers, MapFixture.pins, 1300) { id, time ->
            asked[id] = time
            when (id) {
                "Pierre", "Caroline" -> "pierres-general-store"
                "Penny" -> "trailer"
                "Sandy" -> "calico-desert"
                else -> null
            }
        }
        assertEquals(5, asked.size)
        assertEquals("asked at the map's time", setOf(1300), asked.values.toSet())
        assertEquals(listOf("location:pierres-general-store", "location:trailer"), pins.map { it.id })
        assertEquals("stacked A–Z", listOf("Caroline", "Pierre"), pins[0].lines)
        assertEquals(0.5, pins[0].x, 0.0)
        assertEquals(0.25, pins[0].y, 0.0)
        assertEquals(listOf("Penny"), pins[1].lines)
        assertFalse("null: omitted", pins.flatMap { it.lines }.contains("Abigail"))
        assertFalse("off the map: omitted", pins.flatMap { it.lines }.contains("Sandy"))
    }

    // Android-only (ASV-521 mutation checks): iOS's fixture has one item per area and season, and its villagers come
    // in id order, so these orders and the grouping survive mutation under the two iOS cases.

    /** Pins by id and names A–Z, whatever order the villagers come in (iOS sorts a dictionary's keys). */
    @Test
    fun villagerPinsAreByIdWhateverTheVillagersOrder() {
        val villagers = listOf("Penny", "Pierre", "Caroline").map { MapVillager(it, it) }
        val pins = MapPinBuilder.villagerPins(villagers, MapFixture.pins, 900) { id, _ ->
            if (id == "Penny") "trailer" else "pierres-general-store"
        }
        assertEquals(listOf("location:pierres-general-store", "location:trailer"), pins.map { it.id })
        assertEquals(listOf("Caroline", "Pierre"), pins[0].lines)
        assertEquals(setOf("location:pierres-general-store"), pins[0].memberPinIds)
        assertEquals(MapLayer.VILLAGERS, pins[0].layer)
    }

    /** An area is one pin at its first pin by id, its names once each A–Z, every member kept; areas A–Z. */
    @Test
    fun anAreaIsOnePinAtItsFirstIdWithItsNamesOnceAToZ() {
        val members = listOf(
            MapPin("forage:woods:b", MapPinKind.FORAGE, text = "Morel", area = "woods", x = 0.2, y = 0.2),
            MapPin("forage:beach:z", MapPinKind.FORAGE, text = "Coral", area = "beach", x = 0.9, y = 0.9),
            MapPin("forage:woods:c", MapPinKind.FORAGE, text = "Morel", area = "woods", x = 0.3, y = 0.3),
            MapPin("forage:woods:a", MapPinKind.FORAGE, text = "Chanterelle", area = "woods", x = 0.1, y = 0.1),
            MapPin("forage:lone", MapPinKind.FORAGE, text = "Lone", x = 0.5, y = 0.5),
        )
        val pins = MapPinBuilder.group(members) { it.text!! }
        assertEquals(listOf("forage:beach:z", "forage:lone", "forage:woods:a"), pins.map { it.id })
        val woods = pins[2]
        assertEquals(listOf("Chanterelle", "Morel"), woods.lines)
        assertEquals(setOf("forage:woods:a", "forage:woods:b", "forage:woods:c"), woods.memberPinIds)
        assertEquals(0.1, woods.x, 0.0)
        assertEquals(0.1, woods.y, 0.0)
        assertEquals(MapLayer.FORAGE, woods.layer)
    }

    /** A layer reads from its route word (`MapRoutes.mapFocus`'s `layer`); an unknown or missing word is none. */
    @Test
    fun aLayerReadsFromItsRouteWord() {
        assertEquals(MapLayer.VILLAGERS, MapLayer.fromRaw("villagers"))
        assertEquals(MapLayer.FORAGE, MapLayer.fromRaw("forage"))
        assertEquals(null, MapLayer.fromRaw("Forage"))
        assertEquals(null, MapLayer.fromRaw(null))
    }
}
