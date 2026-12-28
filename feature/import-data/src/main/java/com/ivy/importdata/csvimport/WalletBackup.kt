package com.ivy.importdata.csvimport

/** A backup is a ZIP or a JSON object, whatever the file is named. Anything else is read as CSV. */
internal fun isWalletBackup(content: String): Boolean =
    content.startsWith("PK\u0003\u0004") ||
        content.trimStart { it.isWhitespace() || it == '\u0000' || it == '\uFFFD' }.startsWith("{")
