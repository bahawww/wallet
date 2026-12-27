package com.ivy.domain

import android.net.Uri

interface RootScreen {
    /**
     * BuildConfig.DEBUG
     */
    val isDebug: Boolean

    /**
     * BuildConfig.VERSION_NAME
     */
    val buildVersionName: String

    /**
     * BuildConfig.VERSION_CODE
     */
    val buildVersionCode: Int

    fun openUrlInBrowser(url: String)

    fun shareCSVFile(fileUri: Uri)

    fun shareZipFile(fileUri: Uri)

    /** Lets the user pick where a new file goes. [onResult] gets null when nothing was picked. */
    fun createDocument(name: String, mime: String, onResult: (Uri?) -> Unit)

    /** The share sheet of Android. */
    fun shareFile(uri: Uri, mime: String)

    fun openGooglePlayAppPage(appId: String)

    fun <T> pinWidget(widget: Class<T>)
}
