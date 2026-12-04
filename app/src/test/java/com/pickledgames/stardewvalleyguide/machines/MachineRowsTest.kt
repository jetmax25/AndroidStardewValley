package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.farmcalc.MachineRecipesTable
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * [MachineTables] (ASV-460): iOS `MachineRow.dto` and `PipelineGuideDataLoader.machines()` (`034ccf35`) over the
 * bundled `Machines.json` and a fixture with a row iOS drops.
 */
class MachineRowsTest {

    /** Ports `MachineDetailAndSearchTests.testTheBundledMachinesHaveRealIdsAndAKegRecipe`. */
    @Test
    fun theBundledMachinesHaveRealIdsAndAKegRecipe() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val machines = MachineTables(guideData).machines()
        assertEquals(30, machines.size)
        // iOS `MachinesProgress.isPersistable`: no `(UNSOURCED)` id; and every id is a qualified big-craftable `(BC)` id.
        assertTrue(machines.map { it.id }.toString(), machines.all { QUALIFIED.matches(it.id) && "UNSOURCED" !in it.id })
        val keg = machines.single { it.name == "Keg" }
        assertEquals("(BC)12", keg.id)
        assertTrue("S6a's recipe table has a Keg recipe", MachineRecipesTable(guideData).machineRecipes().any { it.machineItemId == keg.id })
    }

    @Test
    fun theCountIsTheTableRowsMinusTheRowsIosDropsInGameOrder() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val raw = guideData.untypedTable("Machines.json").rows
        val dropped = raw.count { row -> (row["source"] as Map<*, *>)["kind"] !in setOf("crafting", "shop", "other") }
        val machines = MachineTables(guideData).machines()
        assertEquals(raw.size - dropped, machines.size)
        assertEquals(machines.map { it.inGameOrder }.sorted(), machines.map { it.inGameOrder })
        assertEquals("Bee House", machines.first { it.inGameOrder == 2 }.name)
        assertEquals(MachineSourceKind.CRAFTING, machines.first().source.kind)
    }

    @Test
    fun aVendorSourceKindDropsTheRowAndEveryIosKindIsKept() = runBlocking {
        val machines = MachineTables(fixture(FIXTURE)).machines()
        assertEquals(listOf("(BC)13", "(BC)12", "(BC)21"), machines.map { it.id })
        assertEquals(
            listOf(MachineSourceKind.OTHER, MachineSourceKind.CRAFTING, MachineSourceKind.SHOP),
            machines.map { it.source.kind },
        )
        assertEquals("Crafting recipe learned at Farming level 8", machines[1].source.text)
    }

    /**
     * Ports `MachinesWiringTests.testTheMachinesComeFromTheTypedLoader`: the bundled 30 are the contrast, and a
     * GuideData whose Machines table holds no rows reads none.
     */
    @Test
    fun theMachinesComeFromTheTypedLoader() = runBlocking {
        assertEquals(30, MachineTables(GuideDataTestFiles.guideData()).machines().size)
        assertEquals(0, MachineTables(fixture("[]")).machines().size)
    }

    @Test
    fun theInstanceKeepsItsListAfterTheFirstRead() = runBlocking {
        val tables = MachineTables(GuideDataTestFiles.guideData())
        assertSame(tables.machines(), tables.machines())
    }

    private fun fixture(rows: String): GuideData {
        val json = """{"table": "Machines", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(GuideDataSource { path ->
            if (path == "Machines.json") json.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
    }

    private companion object {
        val QUALIFIED = Regex("""\(BC\)\S+""")

        /** Out of order; one `vendor` source kind iOS does not know. */
        const val FIXTURE = """
        [{"id": "(BC)12", "name": "Keg", "inGameOrder": 2,
          "source": {"kind": "crafting", "text": "Crafting recipe learned at Farming level 8"}},
         {"id": "(BC)99", "name": "Vendor Machine", "inGameOrder": 1, "source": {"kind": "vendor", "text": "Sold."}},
         {"id": "(BC)21", "name": "Crystalarium", "inGameOrder": 4, "source": {"kind": "shop", "text": "Bought."}},
         {"id": "(BC)13", "name": "Furnace", "inGameOrder": 0, "source": {"kind": "other", "text": "Clint."}}]
        """
    }
}
