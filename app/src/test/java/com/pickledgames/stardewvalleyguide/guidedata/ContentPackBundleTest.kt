package com.pickledgames.stardewvalleyguide.guidedata

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-408: content packs ship under `assets/guidedata/Packs/<id>/`, beside (not inside) the vanilla tables. Ports
 * iOS `GuideDataTests/ContentPackBundleTests.swift` at `034ccf35` (the two bundle-layout cases there are iOS
 * `Bundle.module` checks; here the asset folder is the one layout).
 */
class ContentPackBundleTest {

    @Test
    fun testTheTestPackManifestLoadsFromItsPacksFolder() = runBlocking {
        val root = GuideDataTestFiles.assetsDir
        val data = GuideData(FileGuideDataSource(root), includeFixturePacks = true)
        val pack = data.installedPacks().single { it.id == "test" }
        assertTrue(pack.isFixture)
        for (field in listOf(pack.name, pack.version, pack.attribution, pack.gameVersion)) assertTrue(field.isNotBlank())
        val manifest = data.rawJson("Packs/test/manifest.json")
        assertEquals(listOf("GiftTastes.json", "Overrides.json", "Villagers.json"), manifest["tables"])
        for (table in manifest["tables"] as List<*>) assertTrue(table.toString(), File(root, "Packs/test/$table").isFile)
        // Not flattened into the vanilla folder (by exact name: a Mac file system would match `MANIFEST.json`).
        val vanillaFiles = root.list()!!.toSet()
        assertFalse("manifest.json" in vanillaFiles)
        assertFalse("Overrides.json" in vanillaFiles)
        assertTrue(data.packLoadErrors().toString(), data.packLoadErrors().isEmpty())
    }

    /**
     * The pack's own `Villagers.json` does not replace the vanilla one: the loader still returns the 34 vanilla
     * villagers (`grep -c '"giftable"' app/src/main/assets/guidedata/Villagers.json` → 34) and no `test:` record.
     */
    @Test
    fun testTheVanillaVillagersAreUnchangedByThePack() = runBlocking {
        val villagers = GuideDataTestFiles.guideData().villagers().rows
        assertEquals(34, villagers.size)
        assertFalse(villagers.any { it.name == "Pack Fixture" || it.id.startsWith("test:") })
    }
}
