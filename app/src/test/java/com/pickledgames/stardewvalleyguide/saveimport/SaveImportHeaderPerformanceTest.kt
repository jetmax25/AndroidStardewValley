package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream

/**
 * iOS `SaveImportHeaderTests.testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` (gate G2) at `034ccf35`, moved
 * out of [SaveImportHeaderTest] because it asserts a wall-clock limit: classes named `*PerformanceTest` run alone in
 * `./gradlew performanceTest` (ASV-109), which CI runs after the unit tests. The limit is iOS's, unchanged.
 */
class SaveImportHeaderPerformanceTest {
    @get:Rule
    val directory = TemporaryFolder()

    /**
     * The ≥10 MB of filler sits between `<player>` and the date, farm and version fields, and carries decoy
     * `name`/`year`/`dayOfMonth` elements: a reader that stops early, or matches on the last path component, gets
     * these values wrong. The file is generated here, as iOS does.
     */
    @Test
    fun testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds() {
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
        val header = SaveFolderReader.read(openFarm = { FileInputStream(file) }, openSaveGameInfo = null)
        val elapsed = (System.nanoTime() - start) / 1e9

        assertEquals(SaveFixtures.pcHeader, header)
        assertTrue("parsed $size bytes in $elapsed s", elapsed < 5)
    }
}
