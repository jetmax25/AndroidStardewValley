package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream

/**
 * iOS `SaveImportProgressTests.testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` at `034ccf35`, kept out of
 * [SaveImportProgressTest] because it asserts a wall-clock limit: classes named `*PerformanceTest` run alone in
 * `./gradlew performanceTest` (ASV-109), which CI runs after the unit tests. The limit is iOS's, unchanged.
 */
class SaveSnapshotPerformanceTest {
    @get:Rule
    val directory = TemporaryFolder()

    /**
     * SVG-406's 10 MB filler shape (decoy `GameLocation`s between `<player>` and the date fields, as
     * [SaveImportHeaderPerformanceTest] builds it), read with the progress pass on: still under five seconds, and the
     * same snapshot as the fixture itself. The file is generated here, as iOS does.
     */
    @Test(timeout = 60_000)
    fun testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds() {
        val text = SaveFixtures.text("pc16.farm")
        val split = text.indexOf("</locations>")
        assertTrue("the fixture has no </locations>", split >= 0)
        val file = File(directory.root, "big")
        file.outputStream().buffered().use { out ->
            out.write(text.substring(0, split).toByteArray(Charsets.UTF_8))
            val chunk = buildString {
                for (index in 0 until 500) {
                    append("<GameLocation xsi:type=\"Filler\"><name>Decoy$index</name><year>99</year>")
                    append("<dayOfMonth>1</dayOfMonth><currentSeason>winter</currentSeason><whichFarm>0</whichFarm>")
                    append("<objects><item><key><Vector2><X>$index</X><Y>7</Y></Vector2></key>")
                    append("<value><Object><name>Weeds</name><stack>1</stack></Object></value></item></objects>")
                    append("</GameLocation>\n")
                }
            }.toByteArray(Charsets.UTF_8)
            var written = 0
            while (written < 10_500_000) {
                out.write(chunk)
                written += chunk.size
            }
            out.write(text.substring(split).toByteArray(Charsets.UTF_8))
        }
        val size = file.length()
        assertTrue("size $size", size >= 10_000_000)

        val start = System.nanoTime()
        val big = SaveFolderReader.snapshot(openFarm = { FileInputStream(file) }, openSaveGameInfo = null)
        val elapsed = (System.nanoTime() - start) / 1e9

        assertEquals(SaveFixtures.snapshot("pc16.farm"), big)
        assertEquals(12, big.goldenWalnutsFound)
        assertTrue("snapshotted $size bytes in $elapsed s", elapsed < 5)
    }
}
