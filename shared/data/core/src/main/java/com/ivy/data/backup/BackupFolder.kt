package com.ivy.data.backup

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.InputStream
import javax.inject.Inject

data class BackupFile(val uri: Uri, val name: String)

/** The documents of a folder that the user picked. Every call can block: the folder can be remote. */
class BackupFolder @Inject constructor(
    @ApplicationContext
    private val context: Context,
) {
    private val resolver: ContentResolver get() = context.contentResolver

    /** @throws SecurityException when the folder can't be used after a restart of the app */
    fun keepAccess(folder: Uri): Unit =
        resolver.takePersistableUriPermission(folder, READ_WRITE)

    fun releaseAccess(folder: Uri) {
        try {
            resolver.releasePersistableUriPermission(folder, READ_WRITE)
        } catch (e: SecurityException) {
            Timber.w(e, "The access to the backup folder was already gone")
        }
    }

    fun isAccessible(folder: Uri): Boolean {
        val isAllowed = resolver.persistedUriPermissions.any {
            it.uri == folder && it.isReadPermission && it.isWritePermission
        }
        return isAllowed && displayName(folder) != null
    }

    fun name(folder: Uri): String = displayName(folder)?.takeIf { it.isNotBlank() }
        ?: DocumentsContract.getTreeDocumentId(folder).substringAfterLast('/').substringAfterLast(':')

    fun files(folder: Uri): List<BackupFile> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            folder,
            DocumentsContract.getTreeDocumentId(folder),
        )
        return resolver.query(
            children,
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            cursor.rows().map {
                BackupFile(
                    uri = DocumentsContract.buildDocumentUriUsingTree(folder, it.getString(0)),
                    name = it.getString(1).orEmpty(),
                )
            }.toList()
        }.orEmpty()
    }

    fun create(folder: Uri, name: String): Uri = checkNotNull(
        DocumentsContract.createDocument(resolver, folder.asDocument(), "application/zip", name)
    ) { "The folder did not create the file" }

    /** Some folders can't rename: they return null or throw. */
    fun rename(file: Uri, name: String): Uri? =
        DocumentsContract.renameDocument(resolver, file, name)

    /** A file that stays is not worth failing a backup. */
    @Suppress("TooGenericExceptionCaught")
    fun delete(file: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, file)
        } catch (e: Exception) {
            Timber.w(e, "Cannot delete a file of the backup folder")
        }
    }

    fun open(file: Uri): InputStream =
        checkNotNull(resolver.openInputStream(file)) { "Cannot open the file to read" }

    private fun displayName(folder: Uri): String? = try {
        resolver.query(folder.asDocument(), arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { cursor -> cursor.rows().firstOrNull()?.let { it.getString(0).orEmpty() } }
    } catch (e: SecurityException) {
        Timber.w(e, "No access to the backup folder")
        null
    }

    private fun Uri.asDocument(): Uri = DocumentsContract.buildDocumentUriUsingTree(
        this,
        DocumentsContract.getTreeDocumentId(this),
    )

    private fun Cursor.rows(): Sequence<Cursor> = generateSequence { takeIf { moveToNext() } }

    private companion object {
        const val READ_WRITE =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
