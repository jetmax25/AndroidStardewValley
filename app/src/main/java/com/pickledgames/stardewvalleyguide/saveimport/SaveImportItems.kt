package com.pickledgames.stardewvalleyguide.saveimport

import java.io.IOException
import java.io.InputStream

/**
 * One item a picker handed over (README decision 2; iOS `.fileImporter(allowedContentTypes: [.folder, .xml, .data],
 * allowsMultipleSelection: true)` in `SaveImportViews.swift`): a folder with its named children, or a named file.
 * Nothing is opened until the reader needs it. ASV-486 builds these from the folder picker (`ACTION_OPEN_DOCUMENT_TREE`,
 * children listed with `DocumentsContract`) and the files picker (`ACTION_OPEN_DOCUMENT`, multiple), opening each
 * document through `ContentResolver`.
 */
sealed class SaveImportItem {
    /** The display name: a folder's name, or a file's name (`SaveGameInfo`, or the farm file named like its folder). */
    abstract val name: String

    /** A picked folder; [children] are its entries, as [SaveFolderReader.read] takes them. */
    data class Folder(override val name: String, val children: List<SaveFolderEntry>) : SaveImportItem()

    /**
     * A picked file. [open] may return null or throw an [IOException] / [SecurityException]: the file then reads as
     * unreadable ([SaveParseError.NotASaveFolder]), as [SaveFolderEntry.open].
     */
    data class File(override val name: String, val open: () -> InputStream?) : SaveImportItem()
}

/**
 * Reads what the pickers handed over: iOS `SaveImportReader.read(_ items:)` (`SaveImportReader.swift:55-65` at
 * `034ccf35`).
 *
 * - Exactly one folder and nothing else: a save folder; its child named like it is the farm file, `SaveGameInfo`
 *   beside it is optional ([SaveFolderReader.files]).
 * - No folder: the file named `SaveGameInfo` (at most one) is the preview, the one other file is the farm file.
 * - Anything else (nothing, two folders, a folder and a file, two farm files, two `SaveGameInfo`s) is
 *   [SaveParseError.NotASaveFolder], and nothing is opened.
 *
 * iOS copies each picked URL inside its security scope and reads the copy; Android streams the documents, so there is
 * no copy and no scope. Its counterpart of iOS's "every started scope is stopped" is that every stream this reader
 * opens is closed, on success or a throw.
 */
object SaveImportReader {
    private const val SAVE_GAME_INFO = "SaveGameInfo"

    /**
     * The snapshot (header inside) of the save in [items]: iOS `read(_ items:) throws -> SaveSnapshot`. The one entry
     * the import model (ASV-491) calls. The farm file is read and closed before `SaveGameInfo` is opened, as iOS reads
     * them ([SaveFolderReader.snapshot]); an opener that returns null or throws an [IOException] /
     * [SecurityException] is [SaveParseError.NotASaveFolder].
     */
    fun read(items: List<SaveImportItem>): SaveSnapshot {
        val (openFarm, openSaveGameInfo) = resolve(items)
        return SaveFolderReader.snapshot(openFarm, openSaveGameInfo)
    }

    /**
     * Resolves [items] by iOS's rule, opens the farm file and the optional `SaveGameInfo`, and lends both to [block];
     * both are closed when it returns or throws, and a stream opened before a failing opener is still closed. Kept
     * for the streams-closed test; the app reads [read].
     */
    internal fun <T> read(items: List<SaveImportItem>, block: (farm: InputStream, saveGameInfo: InputStream?) -> T): T {
        val (openFarm, openSaveGameInfo) = resolve(items)
        return SaveFolderReader.opening(openFarm) { farm ->
            if (openSaveGameInfo == null) {
                block(farm, null)
            } else {
                SaveFolderReader.opening(openSaveGameInfo) { block(farm, it) }
            }
        }
    }

    /** The farm file's and the optional `SaveGameInfo`'s openers, by iOS's items rule. Nothing is opened. */
    internal fun resolve(items: List<SaveImportItem>): Pair<() -> InputStream?, (() -> InputStream?)?> {
        val folders = items.filterIsInstance<SaveImportItem.Folder>()
        if (folders.size == 1 && items.size == 1) {
            val folder = folders.single()
            val files = SaveFolderReader.files(folder.name, folder.children)
            return files.farmFile.open to files.saveGameInfo?.open
        }
        if (folders.isNotEmpty()) throw SaveParseError.NotASaveFolder
        val files = items.filterIsInstance<SaveImportItem.File>()
        val info = files.filter { it.name == SAVE_GAME_INFO }
        val farmFiles = files.filter { it.name != SAVE_GAME_INFO }
        if (farmFiles.size != 1 || info.size > 1) throw SaveParseError.NotASaveFolder
        return farmFiles.single().open to info.firstOrNull()?.open
    }
}
