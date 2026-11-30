package com.pickledgames.stardewvalleyguide.itemdetail

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-133: the item screen's domain over the shipped tables (iOS `domainDetail(for:)`,
 * `AppShellCoordinator.swift:2378-2410` at `034ccf35`), and the button title it gives.
 */
class ItemDomainTest {

    private val domain = ItemDomain(GuideDataTestFiles.guideData())

    private fun name(id: String) = runBlocking { domain.name(id) }

    @Test fun pufferfishIsFishing() = assertEquals("Fishing", name("(O)128"))
    @Test fun parsnipIsCrops() = assertEquals("Crops", name("(O)24"))
    @Test fun friedEggIsCooking() = assertEquals("Cooking", name("(O)194"))
    @Test fun prismaticShardIsMuseum() = assertEquals("Museum", name("(O)74"))

    // Abby's Planchette (Weapons.json) and Amethyst Ring (Rings.json), each matched by its row's itemId.
    @Test fun aWeaponAndARingAreEquipment() {
        assertEquals("Equipment", name("(W)40"))
        assertEquals("Equipment", name("(O)529"))
    }

    @Test fun aBookIsBooks() = assertEquals("Books", name("(UNSOURCED)AnimalCatalogue"))

    // Wood: no fish, crop, dish, museum, equipment or book row.
    @Test fun anItemInNoneHasNoRow() = assertNull(name("(O)388"))

    @Test fun anIdTheGuideDoesNotHaveHasNoRow() = assertNull(name("(O)does-not-exist"))

    @Test fun theButtonIsTitledByTheDomain() = assertEquals("Fishing details", ItemDetailStrings.domainDetails("Fishing"))
}
