package com.pickledgames.stardewvalleyguide.saveimport

import java.io.IOException
import java.io.InputStream

/**
 * One child of a picked save folder: its display name and a way to open it. ASV-486 lists a picked tree's children
 * with the platform `DocumentsContract` and opens each through `ContentResolver`; tests open files. [open] may return
 * null or throw an [IOException] / [SecurityException]: the entry then reads as missing ([SaveParseError.NotASaveFolder]).
 */
data class SaveFolderEntry(
    val displayName: String,
    val isDirectory: Boolean = false,
    val open: () -> InputStream?,
)

/**
 * Reads a Stardew Valley save (iOS `SaveFolderReader.swift` at `034ccf35`). A save is a folder
 * `<FarmerName>_<uniqueId>/` holding `SaveGameInfo` (root `<Farmer>`, the load-menu preview) and the farm file named
 * like the folder (root `<SaveGame>`, authoritative). `*_old` backups are never read.
 *
 * Android's pickers give `content://` documents, not paths, so the reader takes streams: the folder form takes the
 * picked folder's named children, and the files form takes the farm file and an optional `SaveGameInfo` (README
 * decision 2: both iOS picks are ported). Each `read` has a `snapshot` twin that reads the header and the host's
 * progress ([SaveProgressCollector]) in the same one pass over the farm file; its header equals `read`'s.
 */
object SaveFolderReader {
    /**
     * 1.6 writes a mod farm's id into `whichFarm` itself (`SaveGame.whichFarm` is a string;
     * `saveData.whichFarm = Game1.whichModFarm.Id`); Meadowlands is the built-in one.
     */
    const val MEADOWLANDS_FARM_ID = "MeadowlandsFarm"

    private const val SAVE_GAME_INFO = "SaveGameInfo"

    /**
     * Reads the header of the farm file inside the folder named [folderName]: the entry whose name equals the
     * folder's name. A `SaveGameInfo` entry beside it, when present, is checked for the same farmer.
     */
    fun read(folderName: String, entries: List<SaveFolderEntry>): SaveHeader {
        val files = files(folderName, entries)
        return read(openFarm = files.farmFile.open, openSaveGameInfo = files.saveGameInfo?.open)
    }

    /**
     * Reads the header and every player's progress (the host's and each farmhand's) of the farm file inside the folder
     * named [folderName], in one pass; the same folder rules and errors as [read].
     */
    fun snapshot(folderName: String, entries: List<SaveFolderEntry>): SaveSnapshot {
        val files = files(folderName, entries)
        return snapshot(openFarm = files.farmFile.open, openSaveGameInfo = files.saveGameInfo?.open)
    }

    /** A save folder's farm file and the `SaveGameInfo` beside it, if any. */
    internal data class Files(val farmFile: SaveFolderEntry, val saveGameInfo: SaveFolderEntry?)

    /**
     * iOS `files(in:)`: the entry named like the folder (not a directory) is the farm file, else
     * [SaveParseError.NotASaveFolder]; `SaveGameInfo` beside it is optional. Nothing is opened.
     */
    internal fun files(folderName: String, entries: List<SaveFolderEntry>): Files {
        val farmFile = entries.firstOrNull { it.displayName == folderName && !it.isDirectory }
            ?: throw SaveParseError.NotASaveFolder
        val info = entries.firstOrNull { it.displayName == SAVE_GAME_INFO && !it.isDirectory }
        return Files(farmFile, info)
    }

    /**
     * Opens, reads and closes a farm file and an optional `SaveGameInfo` picked on their own. An opener that returns
     * null or throws an [IOException] / [SecurityException] is [SaveParseError.NotASaveFolder] (iOS: an unreadable
     * file).
     *
     * Not mapped, so they reach the caller (ASV-491's model catches them): a runtime exception a document provider
     * sends across Binder from `openInputStream` (an `IllegalArgumentException`, an `IllegalStateException`), and an
     * [IOException] from `close()` after a good parse (a pipe-backed descriptor reports the remote side's error there).
     * The folder form shares this.
     */
    fun read(openFarm: () -> InputStream?, openSaveGameInfo: (() -> InputStream?)?): SaveHeader =
        read(openFarm, openSaveGameInfo, sink = null)

    /**
     * Reads the header and every player's progress (host and farmhands) of a farm file and an optional `SaveGameInfo`
     * picked on their own: the same openers, order (the farm file is read and closed before `SaveGameInfo` is opened),
     * errors and header warnings as [read].
     */
    fun snapshot(openFarm: () -> InputStream?, openSaveGameInfo: (() -> InputStream?)?): SaveSnapshot {
        val collector = SaveProgressCollector()
        return collector.snapshot(read(openFarm, openSaveGameInfo, collector))
    }

    private fun read(
        openFarm: () -> InputStream?,
        openSaveGameInfo: (() -> InputStream?)?,
        sink: SaveXmlEventSink?,
    ): SaveHeader {
        val header = opening(openFarm) { readFarmFile(it, sink) }
        val preview = openSaveGameInfo?.let { open -> opening(open) { preview(it) } }
        return withMismatch(header, preview)
    }

    /**
     * Reads the header of a farm file picked on its own. When [saveGameInfo] is given and names a different farmer,
     * the header carries a [SaveParseWarning.SaveGameInfoMismatch] warning. The caller closes both streams.
     */
    fun read(farm: InputStream, saveGameInfo: InputStream?): SaveHeader {
        val header = readFarmFile(farm, sink = null)
        return withMismatch(header, saveGameInfo?.let { preview(it) })
    }

    /**
     * [read]'s stream form, with every player's progress (host and farmhands) read in the same pass. The caller closes
     * both streams.
     */
    fun snapshot(farm: InputStream, saveGameInfo: InputStream?): SaveSnapshot {
        val collector = SaveProgressCollector()
        val header = readFarmFile(farm, collector)
        return collector.snapshot(withMismatch(header, saveGameInfo?.let { preview(it) }))
    }

    /** Reads the load-menu preview from a `SaveGameInfo` file (root `<Farmer>`). The caller closes [saveGameInfo]. */
    fun preview(saveGameInfo: InputStream): SavePreview {
        val paths = listOf("name", "farmName", "money", "dayOfMonthForSaveGame", "seasonForSaveGame", "yearForSaveGame")
        val (root, values) = SaveXmlReader.read(saveGameInfo, paths.mapTo(HashSet()) { "Farmer/$it" })
        if (root != "Farmer") throw SaveParseError.NotASaveFolder
        val fields = Fields(values, "Farmer/")
        val season = SaveSeason.fromIndex(fields.int("seasonForSaveGame")) ?: throw SaveParseError.NotASaveFolder
        return SavePreview(
            farmerName = fields.text("name"),
            farmName = fields.text("farmName"),
            money = fields.long("money"),
            day = fields.int("dayOfMonthForSaveGame"),
            season = season,
            year = fields.int("yearForSaveGame"),
        )
    }

    // Farm file

    private val farmPaths: Set<String> = setOf(
        "SaveGame/gameVersion",
        "SaveGame/player/name", "SaveGame/player/farmName", "SaveGame/player/money",
        "SaveGame/player/totalMoneyEarned", "SaveGame/player/UniqueMultiplayerID",
        "SaveGame/dayOfMonth", "SaveGame/currentSeason", "SaveGame/year", "SaveGame/whichFarm",
    )

    /** The header pass; [sink] (the progress collector, when given) receives every element of the same read. */
    internal fun readFarmFile(input: InputStream, sink: SaveXmlEventSink?): SaveHeader {
        val (root, values) = SaveXmlReader.read(input, farmPaths, sink)
        if (root != "SaveGame") throw SaveParseError.NotASaveFolder

        val version = values["SaveGame/gameVersion"]
        if (version == null || !isSupported(version)) throw SaveParseError.UnsupportedVersion(version)

        val fields = Fields(values, "SaveGame/")
        val season = SaveSeason.fromRaw(fields.text("currentSeason")) ?: throw SaveParseError.NotASaveFolder
        val day = fields.int("dayOfMonth")
        if (day !in 1..28) throw SaveParseError.NotASaveFolder

        val warnings = mutableListOf<SaveParseWarning>()
        val whichFarm = fields.text("whichFarm")
        val farmType = resolveFarmType(whichFarm)
        if (farmType == null) warnings += SaveParseWarning.UnrecognisedFarmType(whichFarm)

        return SaveHeader(
            gameVersion = version,
            farmerName = fields.text("player/name"),
            farmName = fields.text("player/farmName"),
            day = day,
            season = season,
            year = fields.int("year"),
            farmType = farmType,
            money = fields.long("player/money"),
            totalMoneyEarned = fields.long("player/totalMoneyEarned"),
            uniqueMultiplayerId = fields.text("player/UniqueMultiplayerID"),
            warnings = warnings,
        )
    }

    /** 1.5.x and 1.6.x only (1.6 is current; 1.5 is still common on console exports). */
    fun isSupported(version: String): Boolean =
        listOf("1.5", "1.6").any { version == it || version.startsWith("$it.") }

    /**
     * `whichFarm` 0–6 by table; `MeadowlandsFarm` is Meadowlands; anything else (another mod farm id, an out-of-range
     * number) is null.
     */
    fun resolveFarmType(whichFarm: String): SaveFarmType? {
        SwiftText.int(whichFarm)?.let { index -> SaveFarmType.fromWhichFarm(index)?.let { return it } }
        if (whichFarm == MEADOWLANDS_FARM_ID) return SaveFarmType.MEADOWLANDS
        return null
    }

    private fun withMismatch(header: SaveHeader, preview: SavePreview?): SaveHeader {
        if (preview == null || preview.farmerName == header.farmerName) return header
        return header.copy(
            warnings = header.warnings +
                SaveParseWarning.SaveGameInfoMismatch(
                    saveGameInfoName = preview.farmerName,
                    farmFileName = header.farmerName,
                ),
        )
    }

    /**
     * Opens a stream with [open], lends it to [block] and closes it. An opener that returns null or throws an
     * [IOException] / [SecurityException] is [SaveParseError.NotASaveFolder]. The one opener of the folder and files
     * forms and of [SaveImportReader].
     */
    internal inline fun <T> opening(open: () -> InputStream?, block: (InputStream) -> T): T {
        val stream = try {
            open()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        } ?: throw SaveParseError.NotASaveFolder
        return stream.use(block)
    }

    /**
     * iOS's `text` / `int` helpers: a missing field, or one that is not a whole number, is
     * [SaveParseError.NotASaveFolder]. Swift's `Int` is 64-bit: [long] reads that range; [int] also needs the value to
     * fit a Kotlin `Int` (a day, a year, a season index).
     */
    private class Fields(private val values: Map<String, String>, private val prefix: String) {
        fun text(path: String): String = values[prefix + path] ?: throw SaveParseError.NotASaveFolder

        fun long(path: String): Long = SwiftText.long(text(path)) ?: throw SaveParseError.NotASaveFolder

        fun int(path: String): Int = SwiftText.int(text(path)) ?: throw SaveParseError.NotASaveFolder
    }
}
