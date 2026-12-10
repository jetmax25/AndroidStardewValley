package com.pickledgames.stardewvalleyguide.ui.saveimport

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.pickledgames.stardewvalleyguide.saveimport.SaveFolderEntry
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * The Import from Save screen's two pickers (ASV-486). iOS has one `.fileImporter(allowedContentTypes: [.folder, .xml,
 * .data], allowsMultipleSelection: true)` that takes a folder or files (`SaveImportViews.swift:29` at `034ccf35`);
 * Android has no system picker that returns either, so the screen offers both: "Choose Save Folder"
 * (`ACTION_OPEN_DOCUMENT_TREE`, the folder's children listed with `DocumentsContract`) and "Choose Files"
 * (`ACTION_OPEN_DOCUMENT`, several, any MIME type: the farm file has no extension). Both hand their items to the model's
 * `handlePicked`, so `SaveImportReader`'s items rule decides what is a save. Nothing is copied: each document is opened
 * through `ContentResolver.openInputStream` when the reader needs it (iOS copies only because of security scopes).
 */

/** Which picker a pick button asks for. */
enum class SaveImportPick { Folder, Files }

/**
 * Turns what a picker returned into the reader's items. Blocking (it queries the documents provider): the pickers call
 * it off the main thread. Throws when the documents can't be listed or named.
 */
interface SaveImportDocuments {
    /** The picked folder [tree] (an `OpenDocumentTree` result) with its children. */
    fun folder(tree: Uri): SaveImportItem.Folder

    /** The picked files [uris] (an `OpenMultipleDocuments` result), each named by its display name. */
    fun files(uris: List<Uri>): List<SaveImportItem>
}

/** [SaveImportDocuments] over [resolver]: names from the provider, streams from [ContentResolver.openInputStream]. */
class ContentResolverSaveImportDocuments(
    private val resolver: ContentResolver,
) : SaveImportDocuments {
    override fun folder(tree: Uri): SaveImportItem.Folder {
        val folderId = DocumentsContract.getTreeDocumentId(tree)
        val name = displayName(DocumentsContract.buildDocumentUriUsingTree(tree, folderId), DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val entries = mutableListOf<SaveFolderEntry>()
        val cursor = resolver.query(children, projection, null, null, null) ?: throw SaveImportDocumentsException(children)
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val document = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                entries += SaveFolderEntry(
                    displayName = it.getString(1) ?: id,
                    isDirectory = it.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                    open = { resolver.openInputStream(document) },
                )
            }
        }
        return SaveImportItem.Folder(name, entries)
    }

    override fun files(uris: List<Uri>): List<SaveImportItem> = uris.map { uri ->
        SaveImportItem.File(displayName(uri, OpenableColumns.DISPLAY_NAME)) { resolver.openInputStream(uri) }
    }

    private fun displayName(uri: Uri, column: String): String {
        val cursor = resolver.query(uri, arrayOf(column), null, null, null) ?: throw SaveImportDocumentsException(uri)
        return cursor.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: throw SaveImportDocumentsException(uri)
    }
}

/** A picked document that could not be listed or named: the screen shows "Couldn't open that". */
class SaveImportDocumentsException(val uri: Uri) : IllegalStateException("Couldn't list $uri")

/**
 * The two pickers of one screen. [open] launches the picker a pick button asked for ([request]) when the model asks for
 * one (`SaveImportEvent.OpenPicker`); a second request while a picker is up, or its result is still being listed, is
 * ignored, so a double tap never opens two pickers. A picker's result is listed off the main thread ([listing] is true
 * meanwhile, and the screen shows "Reading your save…"), then handed over: the items, an empty list when the picker
 * was dismissed, or a failure when it could not open or its documents could not be listed.
 */
@Stable
class SaveImportPickers internal constructor(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val documents: () -> SaveImportDocuments,
    private val onPicked: () -> (Result<List<SaveImportItem>>) -> Unit,
) {
    internal var launchFolder: () -> Unit = {}
    internal var launchFiles: () -> Unit = {}

    /** The picker the next [open] launches. */
    var requested: SaveImportPick by mutableStateOf(SaveImportPick.Folder)
        private set

    /** A picker is up, or its result is being listed. */
    var pending: Boolean by mutableStateOf(false)
        private set

    /** A picker's result is being listed (off the main thread). */
    var listing: Boolean by mutableStateOf(false)
        private set

    /** Which picker the next [open] launches: set by the pick button before it calls the model's `choose`. */
    fun request(pick: SaveImportPick) {
        requested = pick
    }

    /** Opens the [requested] picker, unless one is pending. Returns whether a picker was launched. */
    fun open(): Boolean {
        if (pending) return false
        pending = true
        try {
            when (requested) {
                SaveImportPick.Folder -> launchFolder()
                SaveImportPick.Files -> launchFiles()
            }
        } catch (error: CancellationException) {
            pending = false
            throw error
        } catch (error: Exception) {
            // No picker came up (no documents app: ActivityNotFoundException; or any other launch failure): free both
            // pick buttons and show "Couldn't open that".
            pending = false
            onPicked()(Result.failure(error))
            return false
        }
        return true
    }

    internal fun folderResult(tree: Uri?) = result(tree?.let { listOf(it) }.orEmpty()) { listOf(documents().folder(it.single())) }

    internal fun filesResult(uris: List<Uri>) = result(uris) { documents().files(it) }

    private fun result(uris: List<Uri>, list: (List<Uri>) -> List<SaveImportItem>) {
        if (uris.isEmpty()) {
            pending = false
            onPicked()(Result.success(emptyList()))
            return
        }
        listing = true
        scope.launch {
            val items = try {
                withContext(io) { Result.success(list(uris)) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            } finally {
                listing = false
                pending = false
            }
            onPicked()(items)
        }
    }
}

/**
 * The screen's [SaveImportPickers]: an `OpenDocumentTree` and an `OpenMultipleDocuments` launcher (any MIME type), listing with
 * [documents] (the app's content resolver by default) on [io], handing results to [onPicked] (the model's
 * `handlePicked`).
 */
@Composable
fun rememberSaveImportPickers(
    onPicked: (Result<List<SaveImportItem>>) -> Unit,
    documents: SaveImportDocuments? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
): SaveImportPickers {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnPicked by rememberUpdatedState(onPicked)
    val latestDocuments by rememberUpdatedState(documents ?: ContentResolverSaveImportDocuments(context.contentResolver))
    val pickers = remember(scope, io) { SaveImportPickers(scope, io, { latestDocuments }, { latestOnPicked }) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree(), pickers::folderResult)
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), pickers::filesResult)
    pickers.launchFolder = { folder.launch(null) }
    pickers.launchFiles = { files.launch(arrayOf(ALL_DOCUMENTS)) }
    return pickers
}

/** Every document type: the farm file has no extension, and `SaveGameInfo` none either. */
private const val ALL_DOCUMENTS = "*/*"
