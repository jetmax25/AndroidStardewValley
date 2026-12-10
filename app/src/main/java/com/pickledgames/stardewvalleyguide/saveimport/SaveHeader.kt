package com.pickledgames.stardewvalleyguide.saveimport

/**
 * The season a save is in. The farm file writes it lowercase (`currentSeason`); SaveGameInfo writes it as an index
 * 0–3 (`seasonForSaveGame`). iOS `SaveSeason` (`Packages/SaveImport/Sources/SaveImport/SaveHeader.swift` at
 * `034ccf35`).
 */
enum class SaveSeason(val raw: String) {
    SPRING("spring"),
    SUMMER("summer"),
    FALL("fall"),
    WINTER("winter");

    companion object {
        /** The farm file's `currentSeason` text, exactly as written; anything else is null. */
        fun fromRaw(raw: String): SaveSeason? = entries.firstOrNull { it.raw == raw }

        /** `seasonForSaveGame`: 0 spring … 3 winter; anything else is null. */
        fun fromIndex(index: Int): SaveSeason? = entries.getOrNull(index)
    }
}

/** The farm map a save was started on. iOS `SaveFarmType`. */
enum class SaveFarmType {
    STANDARD,
    RIVERLAND,
    FOREST,
    HILL_TOP,
    WILDERNESS,
    FOUR_CORNERS,
    BEACH,
    MEADOWLANDS;

    companion object {
        private val table = listOf(STANDARD, RIVERLAND, FOREST, HILL_TOP, WILDERNESS, FOUR_CORNERS, BEACH)

        /**
         * `whichFarm` 0–6, in the game's order. Meadowlands (1.6) is not in this range: its `whichFarm` is the text
         * `MeadowlandsFarm` ([SaveFolderReader.resolveFarmType]).
         */
        fun fromWhichFarm(whichFarm: Int): SaveFarmType? = table.getOrNull(whichFarm)
    }
}

/**
 * The header of a farm file (root `<SaveGame>`): who, where and when. iOS `SaveHeader`; Swift's `Int` is 64-bit, so
 * the two money fields are [Long].
 */
data class SaveHeader(
    val gameVersion: String,
    val farmerName: String,
    val farmName: String,
    val day: Int,
    val season: SaveSeason,
    val year: Int,
    /** Null when the farm is neither `whichFarm` 0–6 nor Meadowlands (an [SaveParseWarning.UnrecognisedFarmType] says so). */
    val farmType: SaveFarmType?,
    val money: Long,
    val totalMoneyEarned: Long,
    val uniqueMultiplayerId: String,
    val warnings: List<SaveParseWarning>,
)

/** The load-menu preview in `SaveGameInfo` (root `<Farmer>`). iOS uses it only for the mismatch warning. */
data class SavePreview(
    val farmerName: String,
    val farmName: String,
    val money: Long,
    val day: Int,
    val season: SaveSeason,
    val year: Int,
)

/**
 * Why a save could not be read. iOS `SaveParseError`. Without a stack trace or suppressed list: [NotASaveFolder] is one
 * shared instance, so neither may record a particular read.
 */
sealed class SaveParseError(message: String) : Exception(message, null, false, false) {
    /**
     * No farm file (named like its folder), an unreadable file, the wrong root element, or a required header field
     * that is missing or not a value the game writes.
     */
    data object NotASaveFolder : SaveParseError("not a save folder")

    /** Only 1.5.x and 1.6.x are read; [found] is null when the file has no `gameVersion`. */
    data class UnsupportedVersion(val found: String?) : SaveParseError("unsupported version: $found")

    data class MalformedXml(val line: Int) : SaveParseError("malformed XML at line $line")

    /**
     * Android only, not iOS (ASV-548): a file past [SaveXmlReader.MAX_FARM_BYTES], a read keeping more than
     * [SaveProgressCollector.MAX_KEPT_ENTRIES] entries, or a read that ran out of memory.
     */
    data object TooLarge : SaveParseError("save too large")
}

/** A header fact the reader noticed but read past. iOS `SaveParseWarning`. */
sealed class SaveParseWarning {
    /** [raw] is the `whichFarm` text as written (a number outside 0–6, or a mod farm id). */
    data class UnrecognisedFarmType(val raw: String) : SaveParseWarning()

    /** The SaveGameInfo picked alongside the farm file names a different farmer. */
    data class SaveGameInfoMismatch(val saveGameInfoName: String, val farmFileName: String) : SaveParseWarning()

    /**
     * A progress section the farm file does not have (iOS SVG-407, ported by ASV-488): its snapshot value is empty.
     * [section] is the element or location type, like `CommunityCenter` or `fishCaught`.
     */
    data class MissingSection(val section: String) : SaveParseWarning()
}
