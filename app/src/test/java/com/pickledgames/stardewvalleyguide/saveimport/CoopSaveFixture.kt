package com.pickledgames.stardewvalleyguide.saveimport

/**
 * The synthetic co-op save: iOS `CoopSaveFixture` (`StardewValleyGuide/StardewValleyGuideTests/CoopSaveImportTests.swift`
 * 38-60 at `034ccf35`), built from the pc16 fixture's text. pc16's `<farmhands>` block (one decoy farmhand with no id)
 * is replaced by two joined farmhands and one empty cabin; everything else (the host Mira, the world sections) is pc16
 * as written:
 * - Ben, `UniqueMultiplayerID` 111111: Bream `(O)132` caught 2; Abigail 1000 points (4 hearts);
 * - Ana, `UniqueMultiplayerID` 222222: Largemouth Bass `(O)136` caught 2 (iOS's file header says 1, its builder
 *   writes 2 for every farmer); Sam 500 points (2 hearts);
 * - an unjoined cabin: `<name />`, `UniqueMultiplayerID` 333333.
 *
 * Every value is invented, as iOS's. [farmXml] is also committed as `app/src/test/resources/saves/coop16/coop16`
 * (with `SaveGameInfo`, a copy of `pc16.SaveGameInfo.xml`, beside it) for the sprint-6b exit demo;
 * `CoopSaveRulesTest.theCommittedCoopSaveIsTheFixture` keeps the file equal to this.
 */
internal object CoopSaveFixture {
    const val BEN_ID = "111111"
    const val ANA_ID = "222222"
    const val BLANK_ID = "333333"

    /** The committed save's folder, and its farm file (the folder reader wants the farm file named like the folder). */
    const val FOLDER = "coop16"

    fun farmer(name: String, id: String, fish: String, friend: String, points: Int): String =
        "<Farmer><name>$name</name><UniqueMultiplayerID>$id</UniqueMultiplayerID>" +
            "<fishCaught><item><key><string>$fish</string></key><value><ArrayOfInt><int>2</int><int>20</int>" +
            "</ArrayOfInt></value></item></fishCaught>" +
            "<friendshipData><item><key><string>$friend</string></key><value><Friendship><Points>$points</Points>" +
            "<Status>Friendly</Status></Friendship></value></item></friendshipData></Farmer>"

    val ben = farmer(name = "Ben", id = BEN_ID, fish = "(O)132", friend = "Abigail", points = 1000)
    val ana = farmer(name = "Ana", id = ANA_ID, fish = "(O)136", friend = "Sam", points = 500)
    val blankCabin = "<Farmer><name /><UniqueMultiplayerID>$BLANK_ID</UniqueMultiplayerID></Farmer>"

    /** pc16 with its `<farmhands>` block replaced by [farmhands]. */
    fun text(pc16: String, farmhands: String): String {
        val start = pc16.indexOf("<farmhands>")
        val end = pc16.indexOf("</farmhands>")
        check(start >= 0 && end > start) { "pc16 has no <farmhands> block" }
        return pc16.substring(0, start) + "<farmhands>$farmhands</farmhands>" + pc16.substring(end + "</farmhands>".length)
    }

    /** The co-op farm file: Ben, Ana and the blank cabin unless [farmhands] says otherwise. */
    fun farmXml(farmhands: String = ben + ana + blankCabin): String = text(SaveFixtures.text("pc16.farm"), farmhands)

    /** A file of the committed folder `app/src/test/resources/saves/coop16/`. */
    fun committed(name: String): ByteArray =
        checkNotNull(CoopSaveFixture::class.java.getResourceAsStream("/saves/$FOLDER/$name")) { "missing $FOLDER/$name" }
            .use { it.readBytes() }
}
