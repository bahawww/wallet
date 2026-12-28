package com.ivy.reports

import android.content.Context
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.model.AccountId
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.ui.kit.filter.FileExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.data.model.Account as DomainAccount
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.TagId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test

class ReportViewModelTest {
    private val cash = Account(name = "Cash", color = 0)
    private val bank = Account(name = "Bank", color = 0)
    private val accountsAct = mockk<AccountsAct>()
    private val accountRepository = mockk<AccountRepository>()
    private val categoryRepository = mockk<CategoryRepository>()
    private val tagRepository = mockk<TagRepository>()
    private val transactionRepository = mockk<TransactionRepository>()

    private lateinit var viewModel: ReportViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        coEvery { appContext.getString(any()) } returns "text"
        coEvery { appContext.getString(any(), *anyVararg()) } returns "text"
        coEvery { accountsAct(Unit) } returns persistentListOf(cash, bank)
        coEvery { accountRepository.findAll() } returns listOf(domain(cash), domain(bank))
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findAll() } returns emptyList()
        viewModel = viewModel(DeviceTimeProvider())
    }

    private fun viewModel(timeProvider: TimeProvider): ReportViewModel {
        val timeConverter = StandardTimeConverter(timeProvider)
        val currencyRepository = mockk<CurrencyRepository>()
        coEvery { currencyRepository.getBaseCurrency() } returns AssetCode.unsafe("USD")
        val exchangeRates = mockk<ExchangeRatesRepository>()
        every { exchangeRates.findAll() } returns flowOf(emptyList())
        val moneyContext = MoneyContextUseCase(
            currencyRepository = currencyRepository,
            exchangeRatesRepository = exchangeRates,
            categoryRepository = categoryRepository,
            timeProvider = timeProvider,
            timeConverter = timeConverter,
        )
        val exporter = mockk<FileExporter>()
        every { exporter.job } returns MutableStateFlow(null)
        val exports = mockk<ReportExports>()
        every { exports.exporter(any()) } returns exporter
        val categoryTypes = mockk<CategoryTypesUseCase>()
        coEvery { categoryTypes() } returns emptyMap()
        val ruleDao = mockk<PlannedPaymentRuleDao>()
        coEvery { ruleDao.findAll() } returns emptyList()

        return ReportViewModel(
            loader = ReportLoader(
                transactionRepository = transactionRepository,
                accountsAct = accountsAct,
                accountRepository = accountRepository,
                categoryRepository = categoryRepository,
                categoryTypes = categoryTypes,
                tagRepository = tagRepository,
                ruleDao = ruleDao,
                moneyContext = moneyContext,
                filterTransactions = FilterTransactions(transactionRepository, moneyContext),
            ),
            bills = mockk(),
            exports = exports,
            monthlySpending = mockk(),
            dataObserver = DataObserver(),
            ivyContext = IvyWalletCtx(),
            transactionMapper = TransactionMapper(mockk()),
            timeProvider = timeProvider,
            timeConverter = timeConverter,
        )
    }

    @Test
    fun `planned payments are not part of the income and the history`() {
        val paid = income(100.0, settled = true)
        coEvery { transactionRepository.findAll() } returns
            listOf(paid, income(50.0, settled = false))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))

            eventually(5.seconds) { state().transactions.isNotEmpty() shouldBe true }
            state().income shouldBe 100.0
            state().upcomingIncome shouldBe 50.0
            state().transactions.map { it.id } shouldBe listOf(paid.id.value)
            state().lines.filterIsInstance<ReportLine.Entry>().map { it.row.id } shouldBe
                listOf(paid.id.value)
        }
    }

    @Test
    fun `a payment is late from the day after it was due, as on the other screens`() {
        val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val dueToday = income(50.0, settled = false).copy(time = today)
        val late = income(20.0, settled = false).copy(time = today.minusSeconds(1))
        coEvery { transactionRepository.findAll() } returns
            listOf(income(100.0, settled = true), dueToday, late)

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))

            eventually(5.seconds) { state().income shouldBe 100.0 }
            state().upcomingTransactions.map { it.id } shouldBe listOf(dueToday.id.value)
            state().overdueTransactions.map { it.id } shouldBe listOf(late.id.value)
        }
    }

    @Test
    fun `all accounts can still be picked after a filter by one account`() {
        coEvery { transactionRepository.findAll() } returns listOf(income(100.0, settled = true))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))

            eventually(5.seconds) { state().income shouldBe 100.0 }
            state().accounts shouldBe listOf(cash, bank)
        }
    }

    @Test
    fun `opens with a report of everything in the current period`() {
        coEvery { transactionRepository.findAll() } returns
            listOf(income(100.0, settled = true).copy(time = Instant.now()))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().income shouldBe 100.0 }
            state().filter?.accounts shouldBe listOf(cash, bank)
            state().loading shouldBe false
        }
    }

    @Test
    fun `clean filter removes the filter`() {
        coEvery { transactionRepository.findAll() } returns listOf(income(100.0, settled = true))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))
            eventually(5.seconds) { state().income shouldBe 100.0 }

            viewModel.onEvent(ReportScreenEvent.OnFilter(null))

            eventually(5.seconds) {
                state().income shouldBe 0.0
                state().filter shouldBe null
            }
        }
    }

    @Test
    fun `the report is up to date after coming back from an edited transaction`() {
        coEvery { transactionRepository.findAll() } returns listOf(income(100.0, settled = true))
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))
            eventually(5.seconds) { state().income shouldBe 100.0 }
        }
        coEvery { transactionRepository.findAll() } returns listOf(income(70.0, settled = true))

        viewModel.runAsyncTest { state ->
            eventually(3.seconds) { state().income shouldBe 70.0 }
        }
    }

    @Test
    fun `a report of everything has an account that was added later`() {
        coEvery { accountsAct(Unit) } returns persistentListOf(bank)
        coEvery { transactionRepository.findAll() } returns listOf(income(100.0, settled = true))
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().filter?.accounts shouldBe listOf(bank) }
        }
        coEvery { accountsAct(Unit) } returns persistentListOf(cash, bank)

        viewModel.runAsyncTest { state ->
            eventually(3.seconds) { state().filter?.accounts shouldBe listOf(cash, bank) }
        }
    }

    @Test
    fun `a filter by one account stays when an account is added`() {
        val filter = ReportFilter.everything("USD", TimePeriod(), listOf(cash), emptyList())

        val refreshed = filter.refreshed(
            baseCurrency = "USD",
            oldAccounts = listOf(cash, bank),
            newAccounts = listOf(cash, bank, Account(name = "New", color = 0)),
            oldCategories = emptyList(),
            newCategories = emptyList()
        )

        refreshed.accounts shouldBe listOf(cash)
    }

    @Test
    fun `transactions of a deleted category count as unspecified`() {
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true).copy(category = CategoryId(UUID.randomUUID()))
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))

            eventually(5.seconds) { state().income shouldBe 100.0 }
        }
    }

    @Test
    fun `only tagged transactions are in a report by tag`() {
        val tagged = income(100.0, settled = true)
        val tag = TagId(UUID.randomUUID())
        coEvery { transactionRepository.findAll() } returns
            listOf(tagged, income(50.0, settled = true))
        coEvery { tagRepository.findByAllAssociatedIdForTagId(listOf(tag)) } returns mapOf(
            tag to listOf(
                mockk { every { associatedId } returns AssociationId(tagged.id.value) }
            )
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            val filter = filter(state().categories)

            viewModel.onEvent(ReportScreenEvent.OnFilter(filter.copy(includedTags = listOf(tag))))
            eventually(5.seconds) { state().income shouldBe 100.0 }

            viewModel.onEvent(ReportScreenEvent.OnFilter(filter.copy(excludedTags = listOf(tag))))
            eventually(5.seconds) { state().income shouldBe 50.0 }
        }
    }

    @Test
    fun `opens with the current month and without filters`() {
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true).copy(time = Instant.now()),
            income(50.0, settled = true).copy(time = Instant.now().minus(40, ChronoUnit.DAYS))
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().income shouldBe 100.0 }
            state().total shouldBe ReportTotal(ReportTotal.Kind.Income, 100.0)
            state().filter?.period shouldBe TimePeriod.currentMonth(1)
            state().parts() shouldBe emptyList()
            state().hasTransactions shouldBe true
        }
    }

    @Test
    fun `without any transaction there is nothing to report`() {
        coEvery { transactionRepository.findAll() } returns emptyList()

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().hasTransactions shouldBe false }
            state().total shouldBe ReportTotal.Nothing
        }
    }

    @Test
    fun `counts the transactions of a draft and leaves the report alone`() {
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true).copy(time = Instant.now()),
            income(50.0, settled = true).copy(time = Instant.now()),
            expense(20.0)
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().transactions.size shouldBe 3 }
            viewModel.onEvent(ReportScreenEvent.OnFilterSheetVisible(true))
            eventually(5.seconds) { state().matches shouldBe 3 }

            val draft = state().draft!!
            viewModel.onEvent(
                ReportScreenEvent.OnDraft(draft.toggled(FilterPart.OfType(TransactionType.INCOME)))
            )
            eventually(5.seconds) { state().matches shouldBe 2 }

            viewModel.onEvent(
                ReportScreenEvent.OnDraft(draft.toggled(FilterPart.OfType(TransactionType.TRANSFER)))
            )
            eventually(5.seconds) { state().matches shouldBe 0 }

            state().transactions.size shouldBe 3
            state().parts() shouldBe emptyList()
        }
    }

    @Test
    fun `the last of several quick changes is the one that counts`() {
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true).copy(time = Instant.now()),
            expense(20.0),
            expense(30.0)
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().transactions.size shouldBe 3 }
            viewModel.onEvent(ReportScreenEvent.OnFilterSheetVisible(true))
            var draft = state().draft!!
            listOf(TransactionType.INCOME, TransactionType.INCOME, TransactionType.EXPENSE).forEach {
                draft = draft.toggled(FilterPart.OfType(it))
                viewModel.onEvent(ReportScreenEvent.OnDraft(draft))
            }

            eventually(5.seconds) { state().matches shouldBe 2 }
            delay(500)
            state().matches shouldBe 2
        }
    }

    @Test
    fun `an applied draft is the filter of the report`() {
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true).copy(time = Instant.now()),
            expense(20.0)
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().transactions.size shouldBe 2 }
            viewModel.onEvent(ReportScreenEvent.OnFilterSheetVisible(true))
            eventually(5.seconds) { state().draft?.period shouldBe state().filter?.period }
            val draft = state().draft!!.toggled(FilterPart.OfType(TransactionType.INCOME))
            viewModel.onEvent(ReportScreenEvent.OnDraft(draft))
            viewModel.onEvent(ReportScreenEvent.OnApplyDraft)

            eventually(5.seconds) { state().transactions.size shouldBe 1 }
            state().filterSheetVisible shouldBe false
            state().parts() shouldBe listOf(FilterPart.OfType(TransactionType.INCOME))
        }
    }

    @Test
    fun `removing a chip removes only its filter`() {
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true),
            income(50.0, settled = true).copy(account = AccountId(bank.id))
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))
            eventually(5.seconds) { state().income shouldBe 100.0 }
            state().parts() shouldBe
                listOf(FilterPart.OfType(TransactionType.INCOME), FilterPart.InAccount(cash))

            viewModel.onEvent(ReportScreenEvent.OnRemovePart(FilterPart.InAccount(cash)))

            eventually(5.seconds) { state().income shouldBe 150.0 }
            state().parts() shouldBe listOf(FilterPart.OfType(TransactionType.INCOME))
        }
    }

    @Test
    fun `two taps on a chip remove its filter, and a new period does not bring it back`() {
        coEvery { transactionRepository.findAll() } coAnswers {
            delay(100)
            listOf(
                income(100.0, settled = true),
                income(50.0, settled = true).copy(account = AccountId(bank.id))
            )
        }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(ReportScreenEvent.OnFilter(filter(state().categories)))
            eventually(5.seconds) { state().income shouldBe 100.0 }

            val ever = TimePeriod(fromToRange = FromToTimeRange(Instant.EPOCH.plusSeconds(1), null))
            repeat(2) {
                viewModel.onEvent(ReportScreenEvent.OnRemovePart(FilterPart.InAccount(cash)))
            }
            delay(20)
            viewModel.onEvent(ReportScreenEvent.OnPeriod(ever))

            eventually(5.seconds) { state().filter?.period shouldBe ever }
            state().income shouldBe 150.0
            state().parts() shouldBe listOf(FilterPart.OfType(TransactionType.INCOME))
        }
    }

    @Test
    fun `removing all chips keeps the period`() {
        val period = TimePeriod(fromToRange = FromToTimeRange(Instant.EPOCH, null))
        coEvery { transactionRepository.findAll() } returns listOf(
            income(100.0, settled = true),
            income(50.0, settled = true).copy(account = AccountId(bank.id))
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 1 }
            viewModel.onEvent(
                ReportScreenEvent.OnFilter(filter(state().categories).copy(maxAmount = 10.0))
            )
            eventually(5.seconds) { state().parts().size shouldBe 3 }

            viewModel.onEvent(ReportScreenEvent.OnRemoveAllParts)

            eventually(5.seconds) { state().income shouldBe 150.0 }
            state().parts() shouldBe emptyList()
            state().filter?.period shouldBe period
        }
    }

    private fun ReportScreenState.parts() = filter?.toDraft(accounts, categories)?.parts().orEmpty()

    private fun filter(categories: List<Category>) = ReportFilter.emptyFilter("USD").copy(
        trnTypes = listOf(TransactionType.INCOME),
        period = TimePeriod(fromToRange = FromToTimeRange(Instant.EPOCH, null)),
        accounts = listOf(cash),
        categories = categories,
    )

    private fun income(amount: Double, settled: Boolean) = Income(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = Instant.now().plusSeconds(if (settled) -3_600 else 3_600),
        settled = settled,
        metadata = TransactionMetadata(null, null, null, null),
        tags = emptyList(),
        value = PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe("USD")),
        account = AccountId(cash.id),
    )

    private fun expense(amount: Double) = Expense(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = Instant.now(),
        settled = true,
        metadata = TransactionMetadata(null, null, null, null),
        tags = emptyList(),
        value = PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe("USD")),
        account = AccountId(cash.id),
    )

    private fun domain(account: Account) = DomainAccount(
        id = AccountId(account.id),
        name = NotBlankTrimmedString.unsafe(account.name),
        asset = AssetCode.unsafe("USD"),
        color = ColorInt(account.color),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
}
