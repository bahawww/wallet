package com.ivy.ui.kit.filter

import android.content.ContentResolver
import android.net.Uri
import com.ivy.domain.RootScreen
import com.ivy.ui.kit.model.FileJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * One export or backup at a time, for the ViewModel of a page ([scope] = viewModelScope). [job] not null = FilePopup is open.
 * [root] is `LocalContext.current as RootScreen`; it comes with each event and is not kept.
 */
@Suppress("UnusedPrivateProperty", "UnusedParameter")
class FileExporter(private val scope: CoroutineScope, private val resolver: ContentResolver) {
    val job: StateFlow<FileJob?> get() = TODO("filter-export 3.")

    /** Opens the file picker of the phone; closed there = nothing happens. [write] throws when it fails. */
    fun start(
        root: RootScreen,
        name: String,
        mime: String,
        isBackup: Boolean = false,
        write: suspend (Uri) -> Unit
    ): Unit =
        TODO("filter-export 3.")

    /** Full phone: the same file again. Another cause: the picker again. */
    fun retry(root: RootScreen): Unit = TODO("filter-export 3.")

    /** Closes the popup and opens the share sheet of Android. */
    fun share(root: RootScreen): Unit = TODO("filter-export 3.")

    /** The left button in every state. While it runs: stops it and deletes the half file. */
    fun close(): Unit = TODO("filter-export 3.")
}
