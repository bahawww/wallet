package com.ivy.ui.kit.filter

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import com.ivy.domain.RootScreen
import com.ivy.ui.kit.model.FileJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The paper of FilePopup needs this long to come out; "File jadi" waits for it. */
internal const val PrintMillis = 1500L

/** What [FileExporter.start] was asked for. */
private class Export(
    val name: String,
    val mime: String,
    val isBackup: Boolean,
    val write: suspend (Uri) -> Unit,
)

/**
 * One export or backup at a time, for the ViewModel of a page ([scope] = viewModelScope). [job] not null = FilePopup is open.
 * [root] is `LocalContext.current as RootScreen`; it comes with each event and is not kept.
 */
class FileExporter(
    private val scope: CoroutineScope,
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val state = MutableStateFlow<FileJob?>(null)
    val job: StateFlow<FileJob?> = state.asStateFlow()

    private var running: Job? = null
    private var export: Export? = null

    /** The file of [export], as long as there is something to share, to write again or to delete. */
    private var file: Uri? = null

    /** Opens the file picker of the phone; closed there = nothing happens. [write] throws when it fails. */
    fun start(
        root: RootScreen,
        name: String,
        mime: String,
        isBackup: Boolean = false,
        write: suspend (Uri) -> Unit
    ): Unit = pick(root, Export(name, mime, isBackup, write))

    /** Full phone: the same file again. Another cause: the picker again. */
    fun retry(root: RootScreen) {
        val failed = state.value as? FileJob.Failed ?: return
        val export = export ?: return
        val same = file
        if (failed.isFull && same != null) run(export, same) else pick(root, export)
    }

    /** Closes the popup and opens the share sheet of Android. */
    fun share(root: RootScreen) {
        val done = file.takeIf { state.value is FileJob.Done }
        val mime = export?.mime
        if (done != null && mime != null) {
            state.value = null
            root.shareFile(done, mime)
        }
    }

    /** The left button in every state. While it runs: stops it and deletes the half file. */
    fun close() {
        val half = file.takeIf { state.value is FileJob.Failed }
        running?.cancel()
        state.value = null
        if (half != null) {
            file = null
            scope.launch { delete(half) }
        }
    }

    private fun pick(root: RootScreen, picked: Export) {
        root.createDocument(picked.name, picked.mime) { uri ->
            if (uri != null) run(picked, uri)
        }
    }

    private fun run(next: Export, uri: Uri) {
        // A write still running deletes its own file
        running?.cancel()
        export = next
        file = uri
        state.value = FileJob.Running(next.name)
        running = scope.launch { write(next, uri) }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun write(export: Export, uri: Uri) {
        try {
            val name = withContext(io) { nameOf(uri) } ?: export.name
            state.value = FileJob.Running(name)
            coroutineScope {
                val printed = launch { delay(PrintMillis) }
                withContext(io) { export.write(uri) }
                printed.join()
            }
            state.value = FileJob.Done(name)
        } catch (e: CancellationException) {
            withContext(NonCancellable) { delete(uri) }
            throw e
        } catch (e: Exception) {
            val isFull = e.isNoSpace()
            // A full phone keeps the file, to write it there again
            if (!isFull) delete(uri)
            state.value = FileJob.Failed(isBackup = export.isBackup, isFull = isFull)
        }
    }

    /** The name the picker gave the file, which may differ from the one asked for. */
    private fun nameOf(uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()

    /** Not every place allows it; then the half file stays. */
    private suspend fun delete(uri: Uri): Unit = withContext(io) {
        runCatching { DocumentsContract.deleteDocument(resolver, uri) }
        Unit
    }
}

private fun Throwable.isNoSpace(): Boolean =
    generateSequence(this) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }
