package com.ivy.importdata.csv

import android.content.Context
import android.net.Uri
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.importdata.csv.domain.PickedFiles
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class CSVViewModelTest {
    private val db = FakeDb()
    private val uri = mockk<Uri>(relaxed = true)
    private var content = Samples.app.toByteArray()
    private var mime = "text/csv"
    private val files = mockk<PickedFiles> {
        every { isImage(any()) } answers { mime.startsWith("image/") }
        every { bytes(any()) } answers { content }
        every { name(any()) } returns "Transaksi-2026.csv"
    }
    private val context = mockk<Context> {
        every { getString(any()) } answers {
            when (firstArg<Int>()) {
                com.ivy.ui.R.string.k3_common_income -> "Pemasukan"
                com.ivy.ui.R.string.k3_common_expense -> "Pengeluaran"
                else -> "Transfer"
            }
        }
    }

    private fun viewModel(): CSVViewModel {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        return CSVViewModel(
            context = context,
            files = files,
            csvImporter = db.importer,
            csvImporterV2 = db.importerV2,
            csvMapper = CSVMapper(),
            backupDataUseCase = mockk(relaxed = true) { coEvery { readBackup(any()) } returns null },
            importUndo = db.undo,
            data = ImportData(
                db.accountDao,
                db.categoryDao,
                db.transactionDao,
                db.ruleDao,
                db.budgetDao,
                db.goalDao,
                db.loanDao,
                db.settingsDao,
            ),
            dispatchers = mockk<DispatchersProvider> { every { io } returns Dispatchers.Unconfined },
            timeProvider = mockk<TimeProvider> { every { localDateNow() } returns LocalDate.of(2026, 12, 24) },
            timeConverter = TestTimeConverter(),
        )
    }

    private suspend fun await(condition: () -> Boolean) {
        repeat(1000) {
            if (condition()) return
            delay(10)
        }
        error("Never happened")
    }

    @Test
    fun `from a file to its result, and back to the start by undoing`() {
        val viewModel = viewModel()
        viewModel.runAsyncTest { state ->
            viewModel.start(restoreBackup = false, launchedFromOnboarding = false)
            viewModel.back() shouldBe false
            viewModel.onEvent(ImportEvent.FilePicked(uri))
            await { state().check != null }
            state().check?.count shouldBe 50

            viewModel.onEvent(ImportEvent.Import)
            await { state().step == ImportStep.Result }
            state().result?.number shouldBe 50
            state().result?.canUndo shouldBe true

            viewModel.onEvent(ImportEvent.AskUndo)
            await { state().popup != null }
            viewModel.onEvent(ImportEvent.ConfirmPopup)
            await { state().message == ImportMessage.Undone }
            state().step shouldBe ImportStep.Source
            state().undo shouldBe null
            db.transactions.size shouldBe 0
        }
    }

    @Test
    fun `a missing field opens its sheet`() {
        content = Samples.bank.toByteArray()
        val viewModel = viewModel()
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(ImportEvent.FilePicked(uri))
            await { state().check != null }

            viewModel.onEvent(ImportEvent.Import)
            await { state().sheet != null }

            state().missing shouldBe ImportField.Type
            state().step shouldBe ImportStep.Check
            db.transactions.size shouldBe 0
        }
    }

    @Test
    fun `a photo stays where it was picked`() {
        mime = "image/jpeg"
        val viewModel = viewModel()
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(ImportEvent.FilePicked(uri))
            await { state().message == ImportMessage.Photo }

            state().step shouldBe ImportStep.Source
        }
    }

    @Test
    fun `a file which is not CSV, and back`() {
        content = "a,b\n1,2".toByteArray()
        val viewModel = viewModel()
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(ImportEvent.FilePicked(uri))
            await { state().result != null }
            state().result?.error shouldBe ImportError.NotCsv

            viewModel.back() shouldBe true
            await { state().step == ImportStep.Source }
        }
    }

    @Test
    fun `restore from Setting leaves with back, and refuses a CSV`() {
        val viewModel = viewModel()
        viewModel.runAsyncTest { state ->
            viewModel.start(restoreBackup = true, launchedFromOnboarding = false)
            await { state().step == ImportStep.How }
            viewModel.back() shouldBe false

            viewModel.onEvent(ImportEvent.FilePicked(uri))
            await { state().result != null }
            state().result?.error shouldBe ImportError.NotBackup
        }
    }

    @Test
    fun `back does nothing while the import runs`() {
        val gate = CompletableDeferred<Unit>()
        coEvery { db.settingsDao.findFirst() } coAnswers {
            gate.await()
            mockk(relaxed = true) { every { currency } returns "IDR" }
        }
        val viewModel = viewModel()
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(ImportEvent.FilePicked(uri))
            await { state().check != null }
            viewModel.onEvent(ImportEvent.Import)
            await { state().step == ImportStep.Running }

            viewModel.back() shouldBe true
            state().step shouldBe ImportStep.Running

            gate.complete(Unit)
            await { state().step == ImportStep.Result }
        }
    }
}
