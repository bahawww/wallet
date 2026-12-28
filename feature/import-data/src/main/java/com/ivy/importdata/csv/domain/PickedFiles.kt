package com.ivy.importdata.csv.domain

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject

/** What the phone tells about a picked file. */
class PickedFiles @Inject constructor(
    @ApplicationContext
    private val context: Context,
) {
    fun isImage(uri: Uri): Boolean = context.contentResolver.getType(uri)?.startsWith("image/") == true

    /** Null when the file cannot be read. */
    @Suppress("TooGenericExceptionCaught")
    fun bytes(uri: Uri): ByteArray? = try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (e: Exception) {
        Timber.e(e, "Cannot read the file")
        null
    }

    @Suppress("TooGenericExceptionCaught")
    fun name(uri: Uri): String = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: Exception) {
        Timber.e(e, "Cannot read the name of the file")
        null
    } ?: uri.lastPathSegment.orEmpty()
}
