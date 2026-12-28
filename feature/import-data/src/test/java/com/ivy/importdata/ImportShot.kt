package com.ivy.importdata

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.importdata.csv.CsvDraft
import com.ivy.importdata.csv.DetailKind
import com.ivy.importdata.csv.DetailUi
import com.ivy.importdata.csv.ImportError
import com.ivy.importdata.csv.ImportField
import com.ivy.importdata.csv.ImportFormat
import com.ivy.importdata.csv.ImportPopup
import com.ivy.importdata.csv.ImportSheet
import com.ivy.importdata.csv.ImportState
import com.ivy.importdata.csv.ImportStep
import com.ivy.importdata.csv.ListsUi
import com.ivy.importdata.csv.ResultUi
import com.ivy.importdata.csv.Samples
import com.ivy.importdata.csv.TrnTypeMetadata
import com.ivy.importdata.csv.UndoUi
import com.ivy.importdata.csv.backupAligned
import com.ivy.importdata.csv.check
import com.ivy.importdata.csv.domain.CsvFile
import com.ivy.importdata.csv.domain.dotsAreThousands
import com.ivy.importdata.csv.domain.initialMapping
import com.ivy.importdata.csv.domain.readCsvFile
import com.ivy.importdata.csv.fieldSheet
import com.ivy.importdata.csv.skipped
import com.ivy.importdata.csv.unread
import com.ivy.importdata.csvimport.ImportActions
import com.ivy.importdata.csvimport.ImportUi
import com.ivy.importdata.csvimport.rememberImportScrolls
import com.ivy.legacy.domain.deprecated.logic.csv.FailReason
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

/** The pictures of layar/import.md and of "Balikin backup". */
@RunWith(TestParameterInjector::class)
class ImportShot : KitShot() {
    private val format = ImportFormat("IDR", Locale.forLanguageTag("id-ID"), LocalDate.of(2026, 12, 24))
    private val words = TrnTypeMetadata("Pemasukan", "Pengeluaran", "Transfer")
    private val accounts = listOf(
        account("BCA", 0xFF0060AF, "bank"),
        account("Dana darurat", 0xFFDCDDE2, "safe"),
        account("GoPay", 0xFF00AED6, "account"),
        account("Tunai", 0xFFDE8C00, "cash"),
    )
    private val categories = listOf(
        CategoryEntity(name = "Makan", color = 1, icon = "kit_cat_makan", orderNum = 0.0),
        CategoryEntity(name = "Transport", color = 1, icon = "kit_cat_transport", orderNum = 1.0),
    )

    private fun account(name: String, color: Long, icon: String): AccountEntity =
        AccountEntity(name = name, currency = "IDR", color = color.toInt(), icon = icon, orderNum = 0.0)

    private fun draft(text: String): CsvDraft {
        val rows = (readCsvFile(text.toByteArray(), null) as CsvFile.Table).rows
        val mapping = initialMapping(rows, app = null, appMapping = null, words = words)
        return CsvDraft(rows, null, mapping, true, dotsAreThousands(rows.drop(1), mapping.columns[ImportField.Amount]))
    }

    private val app = draft(Samples.app)
    private val bank = draft(Samples.bank).let {
        // The picture has only the amount chosen
        val columns = mapOf(ImportField.Amount to 4, ImportField.Title to 1)
        it.copy(mapping = it.mapping.copy(columns = columns.toImmutableMap()))
    }
    private val bankTyped = bank.let {
        val columns = it.mapping.columns + (ImportField.Type to 3)
        val mapping = it.mapping.copy(columns = columns.toImmutableMap(), words = TrnTypeMetadata("K", "D", null))
        it.copy(mapping = mapping)
    }

    private val empty = ListsUi(
        persistentListOf(),
        persistentListOf(),
        persistentListOf(),
        persistentListOf(),
        persistentListOf(),
    )

    private val start = ImportState(
        step = ImportStep.Source,
        isBackup = false,
        app = null,
        undo = null,
        fileName = "",
        check = null,
        progress = 0f,
        sheet = null,
        result = null,
        lists = empty,
        popup = null,
        missing = null,
        markedColumn = null,
        message = null,
    )

    private fun checking(draft: CsvDraft = app, name: String = "Transaksi-2026.csv"): ImportState = start.copy(
        step = ImportStep.Check,
        fileName = name,
        check = draft.check(accounts),
    )

    private fun sheet(draft: CsvDraft, field: ImportField): ImportState = checking(draft, "Mutasi-rekening.csv").copy(
        sheet = ImportSheet.Field(draft.fieldSheet(field, accounts, format))
    )

    private fun result(
        number: Int,
        details: List<DetailUi>,
        rejected: Boolean = false,
        error: ImportError? = null,
    ): ImportState = start.copy(
        step = ImportStep.Result,
        result = ResultUi(
            error = error,
            isRejected = rejected,
            number = number,
            total = 50,
            reason = FailReason.Amount.takeIf { rejected },
            details = details.toImmutableList(),
            canUndo = !rejected && error == null && number > 0,
        ),
    )

    private val usual = listOf(
        DetailUi(DetailKind.Categories, 1),
        DetailUi(DetailKind.Skipped, 2),
        DetailUi(DetailKind.Unread, 2),
        DetailUi(DetailKind.Columns, null),
    )

    @Composable
    private fun Page(state: ImportState): Unit = ImportUi(
        state = state,
        scrolls = rememberImportScrolls(),
        actions = ImportActions({}, {}, {}, {}, {}),
        onEvent = {},
    )

    private fun page(picture: String, frame: KitFrame, state: ImportState): Unit = shot(picture, frame) { Page(state) }

    @Test
    fun source(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("import", frame, start)

    @Test
    fun undoRow(): Unit = page("import-urung", KitFrame.L, start.copy(undo = UndoUi(false, 48)))

    @Test
    fun photoToast(): Unit = shot(
        "import-salah-file",
        KitFrame.L,
        open = KitOpen(toast = KitToast("Itu foto, pilih file CSV", "Ganti", isError = true)),
    ) { Page(start) }

    @Test
    fun how(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page(
        "import-cara",
        frame,
        start.copy(
            step = ImportStep.How,
            app = if (frame == KitFrame.L) ImportType.MONEY_MANAGER else ImportType.SPENDEE,
        ),
    )

    @Test
    fun check(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("import-cek", frame, checking())

    @Test
    fun checkWhole(): Unit = shot("import-cek-penuh", KitFrame.L, height = 1500) { Page(checking()) }

    @Test
    fun unmatched(): Unit = page("import-belum", KitFrame.L, checking(bank, "Mutasi-rekening.csv"))

    @Test
    fun amountSheet(): Unit = page(
        "import-kolom-jumlah",
        KitFrame.L,
        checking().copy(sheet = ImportSheet.Field(app.fieldSheet(ImportField.Amount, accounts, format))),
    )

    @Test
    fun dateSheet(): Unit = page(
        "import-kolom-tanggal",
        KitFrame.L,
        checking().copy(sheet = ImportSheet.Field(app.fieldSheet(ImportField.Date, accounts, format))),
    )

    @Test
    fun typeSheet(): Unit = page("import-kolom-tipe", KitFrame.L, sheet(bankTyped, ImportField.Type))

    @Test
    fun accountSheet(): Unit = page("import-kolom-akun", KitFrame.D, sheet(bank, ImportField.Account))

    @Test
    fun running(@TestParameter("L", "D") frame: KitFrame): Unit =
        page("import-jalan", frame, checking().copy(step = ImportStep.Running, progress = .62f))

    @Test
    fun done(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("import-hasil", frame, result(46, usual))

    @Test
    fun doneNew(): Unit = page(
        "import-baru",
        KitFrame.L,
        result(
            48,
            listOf(
                DetailUi(DetailKind.Accounts, 4),
                DetailUi(DetailKind.Categories, 6),
                DetailUi(DetailKind.Unread, 2),
                DetailUi(DetailKind.Columns, null),
            ),
        ),
    )

    @Test
    fun skippedSheet(): Unit = page(
        "import-hasil-lewat",
        KitFrame.L,
        result(46, usual).copy(
            sheet = ImportSheet.Names(DetailKind.Skipped),
            lists = empty.copy(
                skipped = app.rows.subList(1, 3).map { app.skipped(it, categories, format) }.toImmutableList()
            ),
        ),
    )

    @Test
    fun unreadSheet(): Unit = page(
        "import-hasil-buruk",
        KitFrame.L,
        result(46, usual).copy(
            sheet = ImportSheet.Names(DetailKind.Unread),
            lists = empty.copy(
                unread = persistentListOf(
                    app.unread(
                        16,
                        listOf("31/02/2026", "Simpan ke Dana darurat", "5", "Transfer"),
                        FailReason.Date,
                    ),
                    app.unread(34, listOf("23/12/2026", "Kopi Kenangan", "", "Pengeluaran"), FailReason.Amount),
                )
            ),
        ),
    )

    @Test
    fun undoPopup(): Unit =
        page("import-batalin", KitFrame.L, result(46, usual).copy(popup = ImportPopup.Undo(false, 46)))

    @Test
    fun rejected(): Unit = page(
        "import-sebagian",
        KitFrame.L,
        result(
            9,
            listOf(DetailUi(DetailKind.Unread, 41), DetailUi(DetailKind.Columns, null)),
            rejected = true,
        ),
    )

    @Test
    fun unreadable(@TestParameter("L", "D") frame: KitFrame): Unit =
        page("import-galat", frame, result(0, emptyList(), error = ImportError.Photo))

    // region Balikin backup
    private val restore = start.copy(isBackup = true)

    private val backupDetails: ImmutableList<DetailUi> = persistentListOf(
        DetailUi(DetailKind.Accounts, 4),
        DetailUi(DetailKind.Categories, 6),
        DetailUi(DetailKind.Bills, 13),
    )

    private fun backupRow(title: String, amount: String, type: String): ImmutableList<String> =
        persistentListOf("24/12/2026", title, amount, type, "GoPay", "", "Makan", "")

    private val backupCheck = restore.copy(
        step = ImportStep.Check,
        fileName = "Wallet-backup-20-Des.zip",
        check = app.check(accounts).copy(
            count = 48,
            header = persistentListOf(),
            rows = persistentListOf(
                backupRow("Warung Bu Sri", "28.000", "Pengeluaran"),
                backupRow("Gojek", "17.500", "Pengeluaran"),
                backupRow("Indomaret", "86.400", "Pengeluaran"),
                backupRow("Simpan ke Dana darurat", "1.750.000", "Transfer"),
                backupRow("Gaji Desember", "10.000.000", "Pemasukan"),
            ),
            rightAligned = backupAligned().toImmutableList(),
            fields = persistentListOf(),
            details = backupDetails,
        ),
    )

    private val restored = restore.copy(
        step = ImportStep.Result,
        result = ResultUi(null, false, 48, 0, null, backupDetails, true),
    )

    @Test
    fun restoreHow(@TestParameter("L", "D") frame: KitFrame): Unit =
        page("restore", frame, restore.copy(step = ImportStep.How))

    @Test
    fun restoreCheck(): Unit = page("restore-cek", KitFrame.L, backupCheck)

    @Test
    fun restoreAsk(): Unit = page("restore-tanya", KitFrame.L, backupCheck.copy(popup = ImportPopup.Restore))

    @Test
    fun restoreRunning(): Unit =
        page("restore-jalan", KitFrame.D, backupCheck.copy(step = ImportStep.Running, progress = .63f))

    @Test
    fun restoreDone(): Unit = page("restore-hasil", KitFrame.L, restored)

    @Test
    fun restoreUndo(): Unit =
        page("restore-batalin", KitFrame.L, restored.copy(popup = ImportPopup.Undo(true, 48)))

    @Test
    fun restoreError(): Unit = page(
        "restore-galat",
        KitFrame.L,
        restore.copy(
            step = ImportStep.Result,
            result = ResultUi(ImportError.NotBackup, false, 0, 0, null, persistentListOf(), false),
        ),
    )
    // endregion
}
