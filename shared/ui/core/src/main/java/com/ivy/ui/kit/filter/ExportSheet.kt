package com.ivy.ui.kit.filter

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.model.OptionUi
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What "Export" makes. [mime] is for the picker and the share sheet. */
enum class ExportKind(private val prefix: String, private val extension: String, val mime: String) {
    Csv("WalletReport", "csv", "text/csv"),
    Pdf("WalletReport", "pdf", "application/pdf"),
    Backup("WalletBackup", "zip", "application/zip");

    /** "WalletReport_20261224-1720.csv", [now] in the time of the phone. */
    fun fileName(now: LocalDateTime): String = "${prefix}_${FileTime.format(now)}.$extension"
}

private val FileTime = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)

/** The sheet of `kit_export`: the page closes it in [onPick]. */
@Composable
fun ExportSheet(onPick: (ExportKind) -> Unit, onDismiss: () -> Unit) {
    ListSheet(
        title = stringResource(R.string.k3_common_export),
        options = listOf(
            OptionUi(stringResource(R.string.k3_common_csv_file)),
            OptionUi(stringResource(R.string.k3_export_pdf)),
            OptionUi(stringResource(R.string.k3_export_backup)),
        ),
        selected = -1,
        onPick = { onPick(ExportKind.entries[it]) },
        onDismiss = onDismiss,
        hasChecks = false,
    )
}
