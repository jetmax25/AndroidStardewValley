package com.pickledgames.stardewvalleyguide.saveimport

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

    /** The values written in `pc16.farm.xml`. */
    val pcHeader = SaveHeader(
        gameVersion = "1.6.15", farmerName = "Mira", farmName = "Willow", day = 17, season = SaveSeason.SUMMER,
        year = 3, farmType = SaveFarmType.WILDERNESS, money = 123_456, totalMoneyEarned = 987_654,
        uniqueMultiplayerId = "-5713268417227356204", warnings = emptyList(),
    )
}
