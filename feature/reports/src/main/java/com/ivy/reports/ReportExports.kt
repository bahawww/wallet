package com.ivy.reports

import android.content.Context
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.model.Transaction
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.usecase.csv.ExportCsvUseCase
import com.ivy.ui.kit.filter.ExportKind
import com.ivy.ui.kit.filter.FileExporter
import com.ivy.ui.kit.filter.writePdf
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The three files of "Export": CSV and PDF of what the filter lets through, a backup of everything. */
class ReportExports @Inject constructor(
    private val exportCsv: ExportCsvUseCase,
    private val backupData: BackupDataUseCase,
    private val reportPdf: ReportPdfUseCase,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
    @ApplicationContext private val context: Context,
) {
    /** One export at a time, for the ViewModel that owns [scope]. */
    fun exporter(scope: CoroutineScope): FileExporter = FileExporter(scope, context.contentResolver)

    /** Opens the picker of the phone. [planned] also has what is not paid yet: the CSV takes it. */
    suspend fun start(
        exporter: FileExporter,
        request: ExportRequest,
        filter: TransactionFilter,
        countsTransfers: Boolean,
        planned: suspend () -> List<Transaction>,
    ) {
        val name = request.kind.fileName(timeProvider.localNow())
        fun open(isBackup: Boolean, write: suspend (android.net.Uri) -> Unit) {
            exporter.start(request.root, name, request.kind.mime, isBackup, write)
        }

        when (request.kind) {
            ExportKind.Backup -> open(isBackup = true) { backupData.exportToFile(it) }
            ExportKind.Csv -> {
                val transactions = withContext(dispatchers.io) { planned() }
                if (transactions.isEmpty()) {
                    request.onNothing()
                } else {
                    open(isBackup = false) { uri ->
                        exportCsv.exportToFile(uri) { transactions }.onLeft { throw it.e }
                    }
                }
            }

            ExportKind.Pdf -> {
                val report = reportPdf(filter, request.period, request.chips, countsTransfers)
                if (report == null) {
                    request.onNothing()
                } else {
                    open(isBackup = false) { writePdf(context, report, it) }
                }
            }
        }
    }
}
