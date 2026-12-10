package com.pickledgames.stardewvalleyguide.saveimport

import java.io.File

/** Reads `app/src/test/resources/saves/<name>.xml` (ASV-474's copy of iOS's fixtures; never the iOS repo). */
internal object SaveFixtures {
    fun text(name: String): String = bytes(name).toString(Charsets.UTF_8)

    fun bytes(name: String): ByteArray =
        checkNotNull(SaveFixtures::class.java.getResourceAsStream("/saves/$name.xml")) { "missing fixture $name.xml" }
            .use { it.readBytes() }

    /** iOS `SaveImportProgressTests.folderName`: the folder reader wants the farm file named like its folder. */
    const val FOLDER_NAME = "Mira_413298771"

    /**
     * The fixture `<name>.xml` read as the farm file of a save folder `<Farmer>_<id>/`, through the folder form of
     * [SaveFolderReader.snapshot] (iOS `SaveImportProgressTests.snapshot(ofFixture:)`; ASV-489).
     */
    fun snapshot(name: String): SaveSnapshot {
        val farm = bytes(name)
        val entries = listOf(SaveFolderEntry(displayName = FOLDER_NAME, open = { farm.inputStream() }))
        return SaveFolderReader.snapshot(FOLDER_NAME, entries)
    }

    /**
     * iOS's 10 MB filler farm file (SVG-406), written to `<directory>/big`: `pc16.farm.xml` with at least 10.5 MB of
     * filler `GameLocation`s (each with its own `name` / `year` / `dayOfMonth` / `currentSeason` / `whichFarm` and one
     * `objects` item) just before `</locations>`, between `<player>` and the date, farm and version fields. A reader
     * that stops early, or matches on the last path component, gets the header wrong; the snapshot is pc16's own.
     * Shared by both 10 MB performance tests and ASV-548's limits (BACKLOG 14.1.10).
     */
    fun tenMegabyteFarm(directory: File): File {
        val text = text("pc16.farm")
        val split = text.indexOf("</locations>")
        check(split >= 0) { "the fixture has no </locations>" }
        val file = File(directory, "big")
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
        return file
    }

    /** The values written in `pc16.farm.xml`. */
    val pcHeader = SaveHeader(
        gameVersion = "1.6.15", farmerName = "Mira", farmName = "Willow", day = 17, season = SaveSeason.SUMMER,
        year = 3, farmType = SaveFarmType.WILDERNESS, money = 123_456, totalMoneyEarned = 987_654,
        uniqueMultiplayerId = "-5713268417227356204", warnings = emptyList(),
    )
}
