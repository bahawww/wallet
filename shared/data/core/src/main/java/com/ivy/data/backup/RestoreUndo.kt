package com.ivy.data.backup

import java.io.File

/** What a restore needs to be taken back. It lives in memory, so it is gone with the process. */
data class RestoreUndo(
    /** The data from before the restore. */
    val file: File,
    val addedTransactions: Int,
    /** Table name to the keys of the rows the backup wrote. */
    val restoredIds: Map<String, List<String>>,
)
