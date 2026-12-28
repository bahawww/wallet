package com.ivy.reports

import android.content.Context
import android.content.ContextWrapper
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Transaction
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.ui.kit.filter.PdfReport
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitShot
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** What the PDF says, with the data of the pictures. A [KitShot] for the texts of the app. */
class ReportPdfUseCaseTest : KitShot() {

    private suspend fun pdf(transactions: List<Transaction>): PdfReport? {
        val filterTransactions = mockk<FilterTransactions>()
        coEvery { filterTransactions(any()) } returns transactions
        val moneyContext = mockk<MoneyContextUseCase>()
        coEvery { moneyContext() } returns LaporanFixture.Money
        val accountRepository = mockk<AccountRepository>()
        coEvery { accountRepository.findAll() } returns KitFixtureDomain.accounts()
        val categoryRepository = mockk<CategoryRepository>()
        coEvery { categoryRepository.findAll() } returns KitFixtureDomain.categories()
        val tagRepository = mockk<TagRepository>()
        coEvery { tagRepository.findAll() } returns KitFixtureDomain.tags()
        val timeProvider = mockk<TimeProvider>()
        every { timeProvider.localDateNow() } returns KitFixture.Today
        val dispatchers = mockk<DispatchersProvider>()
        every { dispatchers.io } returns Dispatchers.Unconfined
        return ReportPdfUseCase(
            context = PhoneContext(paparazzi.context),
            filterTransactions = filterTransactions,
            moneyContext = moneyContext,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            tagRepository = tagRepository,
            timeProvider = timeProvider,
            dispatchers = dispatchers,
        )(TransactionFilter(), period = "Desember", chips = listOf("Makan", "GoPay"))
    }

    @Test
    fun `December has a line of every transaction and ends with the difference`(): Unit = runTest {
        val report = pdf(LaporanFixture.history() + LaporanFixture.planned()).shouldNotBeNull()

        report.period shouldBe "Desember"
        report.filter shouldBe "Makan, GoPay"
        // Planned payments did not happen
        report.rows.size shouldBe KitFixture.December.size
        report.amount shouldBe "Rp +5.740.000"
        report.end.map { it.second } shouldBe listOf("+10.000.000", "\u22124.260.000", "Rp +5.740.000")
    }

    @Test
    fun `without anything that happened there is no PDF`(): Unit = runTest {
        pdf(LaporanFixture.planned()).shouldBeNull()
    }
}

/** The drawing of the test has no service for the language of an app: then it is the one of the phone. */
private class PhoneContext(base: Context) : ContextWrapper(base) {
    override fun getSystemService(name: String): Any? =
        if (name == LOCALE_SERVICE) null else super.getSystemService(name)
}
