package com.ivy.transaction

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.refreshWidget
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.Transfer
import com.ivy.data.model.feeId
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.usecase.fee.TransactionFeeUseCase
import com.ivy.legacy.datamodel.Account
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.ui.R
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountByIdAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.TrnByIdAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.deprecated.logic.SmartTitleSuggestionsLogic
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LoanTransactionsLogic
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.ivy.data.model.Account as DomainAccount
import com.ivy.data.model.Transaction as DomainTransaction

class EditTransactionViewModelTest {
    private val rupiah = Account(name = "Rupiah", color = 0, currency = "IDR")
    private val dollar = Account(name = "Dollar", color = 0, currency = "USD")
    private val bank = Account(name = "Bank", color = 0, currency = "IDR")
    private val euro = Account(name = "Euro", color = 0, currency = "EUR")
    private val withoutCurrency = Account(name = "Cash", color = 0)
    private val allAccounts = persistentListOf(rupiah, dollar, bank, euro, withoutCurrency)
    private val saved = CopyOnWriteArrayList<DomainTransaction>()
    private val storedFees = CopyOnWriteArrayList<StoredFee>()
    private val writes = CopyOnWriteArrayList<String>()
    private val transactionFee = mockk<TransactionFeeUseCase>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val plannedPaymentsLogic = mockk<PlannedPaymentsLogic>()
    private val exchangeRatesLogic = mockk<ExchangeRatesLogic>()
    private val trnByIdAct = mockk<TrnByIdAct>()
    private val categoryRepository = mockk<CategoryRepository>()
    private val tagRepository = mockk<TagRepository>()
    private val loanTransactionsLogic = mockk<LoanTransactionsLogic>()
    private val titleSuggestionsLogic = mockk<SmartTitleSuggestionsLogic> {
        coEvery { suggest(any(), any(), any()) } returns emptySet()
    }
    private val nav = Navigation()

    private lateinit var viewModel: EditTransactionViewModel

    @Before
    fun setup() {
        mockkStatic("com.ivy.base.legacy.GlobalUtilsKt")
        every { refreshWidget(any()) } answers { writes += "widget" }
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns allAccounts
        val accountByIdAct = mockk<AccountByIdAct>()
        val accountRepository = mockk<AccountRepository>()
        allAccounts.forEach { account ->
            coEvery { accountByIdAct(account.id) } returns account
            coEvery { accountRepository.findById(AccountId(account.id)) } returns account.toDomain()
        }
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findByText(any()) } returns emptyList()
        coEvery { tagRepository.findByIds(any()) } returns emptyList()
        coEvery { tagRepository.findByAssociatedId(any<AssociationId>()) } returns emptyList()
        coEvery { transactionRepository.save(any()) } answers {
            saved += firstArg<DomainTransaction>()
            writes += "transaction"
        }
        coEvery { transactionRepository.skipById(any()) } answers { writes += "delete" }
        coEvery { transactionFee.find(any()) } returns null
        coEvery { transactionFee.set(any(), any(), any()) } answers {
            storedFees += StoredFee(firstArg(), secondArg<PositiveDouble?>()?.value)
            writes += "fee"
        }
        val loanDao = mockk<LoanDao>()
        coEvery { loanDao.findById(any()) } returns null
        coEvery {
            loanTransactionsLogic.updateAssociatedLoanData(any(), any(), any(), any())
        } returns Unit
        viewModel = EditTransactionViewModel(
            context = mockk<Context> {
                every { getString(R.string.admin_fee) } returns "Biaya admin"
            },
            toaster = mockk(relaxed = true),
            loanDao = loanDao,
            settingsDao = settingsDao,
            nav = nav,
            sharedPrefs = mockk<SharedPrefs>(relaxed = true),
            exchangeRatesLogic = exchangeRatesLogic,
            categoryCreator = mockk(),
            accountCreator = mockk(),
            plannedPaymentsLogic = plannedPaymentsLogic,
            smartTitleSuggestionsLogic = titleSuggestionsLogic,
            loanTransactionsLogic = loanTransactionsLogic,
            accountsAct = accountsAct,
            categoryRepository = categoryRepository,
            trnByIdAct = trnByIdAct,
            accountByIdAct = accountByIdAct,
            transactionRepo = transactionRepository,
            transactionMapper = TransactionMapper(accountRepository),
            transactionFee = transactionFee,
            tagRepository = tagRepository,
            tagMapper = mockk(),
            features = mockk(relaxed = true),
            timeConverter = mockk(),
            timeProvider = DeviceTimeProvider(),
            dateTimePicker = mockk(),
        )
    }

    @After
    fun tearDown() = unmockkAll()

    private fun open(transaction: Transaction) {
        coEvery { trnByIdAct(transaction.id) } returns transaction
        val screen = EditTransactionScreen(transaction.id, transaction.type)
        nav.navigateTo(screen)
        viewModel.start(screen)
    }

    private fun expense(amount: String) = Transaction(
        accountId = dollar.id,
        type = TransactionType.EXPENSE,
        amount = BigDecimal(amount),
        dateTime = Instant.EPOCH,
    )

    @Test
    fun `titles are suggested as soon as a transaction opens`() = viewModel.runAsyncTest {
        open(expense("10").copy(title = "Umkm"))

        eventually(5.seconds) {
            coVerify { titleSuggestionsLogic.suggest("Umkm", null, dollar.id) }
        }
    }

    @Test
    fun `changing the amount of a transfer keeps its exchange rate`() {
        val transfer = expense("100000.0").copy(
            type = TransactionType.TRANSFER,
            accountId = rupiah.id,
            toAccountId = dollar.id,
            toAmount = BigDecimal("6.5"),
        )
        viewModel.runAsyncTest { state ->
            open(transfer)
            eventually(5.seconds) { state().customExchangeRateState.showCard shouldBe true }
            state().customExchangeRateState.exchangeRate shouldBe 0.000065

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(200_000.0))

            eventually(5.seconds) {
                (saved.last() as Transfer).toValue.amount.value shouldBe (13.0 plusOrMinus 1e-9)
            }
        }
    }

    @Test
    fun `a duplicate is not linked to the loan and the recurring rule of the original`() {
        val original = expense("10.0").copy(
            loanId = UUID.randomUUID(),
            loanRecordId = UUID.randomUUID(),
            recurringRuleId = UUID.randomUUID(),
            paidFor = Instant.EPOCH,
        )
        viewModel.runAsyncTest { state ->
            open(original)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.Duplicate)

            eventually(5.seconds) { saved.size shouldBe 1 }
            with(saved.single()) {
                (id == TransactionId(original.id)) shouldBe false
                metadata.loanId shouldBe null
                metadata.loanRecordId shouldBe null
                metadata.recurringRuleId shouldBe null
                metadata.paidForDateTime shouldBe null
            }
        }
    }

    @Test
    fun `double tap on save closes only the edit screen`() {
        nav.navigateTo(MainScreen)
        nav.navigateTo(CategoriesScreen)
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.Save(closeScreen = true))
            viewModel.onEvent(EditTransactionViewEvent.Save(closeScreen = true))
            eventually(5.seconds) { saved.size shouldBe 1 }
            delay(300)

            saved.size shouldBe 1
            nav.currentScreen shouldBe CategoriesScreen
        }
    }

    @Test
    fun `double tap on duplicate makes one copy`() {
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            delay(500)

            saved.size shouldBe 1
        }
    }

    @Test
    fun `an edit is saved when another transaction opens during the loan update`() {
        val loanUpdate = CompletableDeferred<Unit>()
        coEvery {
            loanTransactionsLogic.updateAssociatedLoanData(any(), any(), any(), any())
        } coAnswers { loanUpdate.await() }
        val first = expense("10.0").copy(loanId = UUID.randomUUID())
        val second = expense("99.0")
        viewModel.runAsyncTest { state ->
            open(first)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(20.0))
            delay(200)
            open(second)
            eventually(5.seconds) { state().amount shouldBe 99.0 }

            loanUpdate.complete(Unit)

            eventually(5.seconds) { saved.size shouldBe 1 }
            saved.single().id shouldBe TransactionId(first.id)
            (saved.single() as Expense).value.amount.value shouldBe 20.0
        }
    }

    @Test
    fun `only the last tag search runs`() {
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.TagEvent.OnTagSearch("f"))
            delay(100)
            viewModel.onEvent(EditTransactionViewEvent.TagEvent.OnTagSearch("fo"))
            delay(1000)

            coVerify(exactly = 0) { tagRepository.findByText("f") }
            coVerify(exactly = 1) { tagRepository.findByText("fo") }
        }
    }

    private fun Account.toDomain() = DomainAccount(
        id = AccountId(id),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe(currency ?: "USD"),
        color = ColorInt(color),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    @Test
    fun `the same kind of entry can be opened again`() = viewModel.runAsyncTest {
        repeat(2) {
            val screen = EditTransactionScreen(null, TransactionType.EXPENSE)
            viewModel.start(screen)
            viewModel.isShowing(screen) shouldBe true
        }
    }

    @Test
    fun `a duplicate made right after an edit has the new converted amount`() {
        val transfer = expense("100000.0").copy(
            type = TransactionType.TRANSFER,
            accountId = rupiah.id,
            toAccountId = dollar.id,
            toAmount = BigDecimal("6.5"),
        )
        viewModel.runAsyncTest { state ->
            open(transfer)
            eventually(5.seconds) { state().customExchangeRateState.showCard shouldBe true }

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(200_000.0))
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)

            eventually(5.seconds) {
                val copy = saved.single { it.id != TransactionId(transfer.id) } as Transfer
                copy.toValue.amount.value shouldBe (13.0 plusOrMinus 1e-9)
            }
        }
    }

    @Test
    fun `a transfer without a destination is not closed as if it was duplicated`() {
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(
                EditTransactionViewEvent.OnSetTransactionType(TransactionType.TRANSFER)
            )
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            delay(300)

            (nav.currentScreen is EditTransactionScreen) shouldBe true
        }
    }

    @Test
    fun `a typed title is still there when the screen comes back after the app lock`() {
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            viewModel.start(nav.currentScreen as EditTransactionScreen)

            eventually(5.seconds) { state().initialTitle shouldBe "Lunch" }
        }
    }

    @Test
    fun `an amount and a type entered while a new entry loads are saved`() {
        val categoriesLoad = CompletableDeferred<List<Category>>()
        coEvery { categoryRepository.findAll() } coAnswers { categoriesLoad.await() }
        viewModel.runAsyncTest { state ->
            openNew()
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(1.0))
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(12.0))
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            state().isLoading shouldBe true

            categoriesLoad.complete(emptyList())
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().amount shouldBe 12.0
            state().transactionType shouldBe TransactionType.INCOME
            viewModel.onEvent(EditTransactionViewEvent.Save(closeScreen = true))

            eventually(5.seconds) { saved.size shouldBe 1 }
            (saved.single() as Income).value.amount.value shouldBe 12.0
        }
    }

    @Test
    fun `the tags of a new entry are stored only when it is saved`() {
        val kept = tag("kept")
        val removed = tag("removed")
        val deleted = tag("deleted")
        coEvery { tagRepository.associateTagToEntity(any(), any()) } returns Unit
        coEvery { tagRepository.deleteById(any()) } returns Unit
        viewModel.runAsyncTest { state ->
            openNew()
            eventually(5.seconds) { state().isLoading shouldBe false }

            listOf(kept, removed, deleted).forEach {
                viewModel.onEvent(EditTransactionViewEvent.TagEvent.OnTagSelect(it))
            }
            viewModel.onEvent(EditTransactionViewEvent.TagEvent.OnTagDeSelect(removed))
            viewModel.onEvent(EditTransactionViewEvent.TagEvent.OnTagDelete(deleted))
            eventually(5.seconds) { state().transactionAssociatedTags shouldBe listOf(kept.id) }
            delay(200)
            coVerify(exactly = 0) { tagRepository.associateTagToEntity(any(), any()) }

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(5.0))
            viewModel.onEvent(EditTransactionViewEvent.Save(closeScreen = true))

            eventually(5.seconds) { saved.size shouldBe 1 }
            coVerify(exactly = 1) { tagRepository.associateTagToEntity(any(), any()) }
            coVerify {
                tagRepository.associateTagToEntity(AssociationId(saved.single().id.value), kept.id)
            }
        }
    }

    @Test
    fun `a new transfer is saved with its fee`() {
        viewModel.runAsyncTest { state ->
            openNew(TransactionType.TRANSFER, rupiah)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnToAccountChanged(bank))
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(500_000.0))

            viewModel.onEvent(EditTransactionViewEvent.Save(closeScreen = true))

            eventually(5.seconds) { nav.currentScreen shouldBe MainScreen }
            storedFees.toList() shouldBe listOf(StoredFee(saved.single(), 2_500.0))
            writes.toList() shouldBe listOf("transaction", "fee", "widget")
            coVerify(exactly = 1) {
                transactionFee.set(any(), any(), NotBlankTrimmedString.unsafe("Biaya admin"))
            }
        }
    }

    @Test
    fun `a new entry does not store the fee before it is saved`() {
        viewModel.runAsyncTest { state ->
            openNew()
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2.5))
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(10.0))
            delay(300)

            state().fee shouldBe 2.5
            writes.toList() shouldBe emptyList()
        }
    }

    @Test
    fun `an edit keeps the fee that is already stored`() {
        val transaction = expense("10.0")
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2_500.0)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().fee shouldBe 2_500.0

            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(20.0))

            eventually(5.seconds) { storedFees.size shouldBe 2 }
            storedFees.map(StoredFee::amount) shouldBe listOf(2_500.0, 2_500.0)
        }
    }

    @Test
    fun `an edit before the fee has loaded does not delete it`() {
        val transaction = expense("10.0")
        val feeLoad = CompletableDeferred<PositiveDouble?>()
        coEvery { transactionFee.find(TransactionId(transaction.id)) } coAnswers { feeLoad.await() }
        viewModel.runAsyncTest { state ->
            // The state of the entry before it is still there
            open(expense("99.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }
            open(transaction)
            delay(200)
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(0.0))
            viewModel.onEvent(EditTransactionViewEvent.Save(closeScreen = false))
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            delay(200)
            state().isLoading shouldBe true
            writes.toList() shouldBe emptyList()

            feeLoad.complete(fee(2_500.0))

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().fee shouldBe 2_500.0
        }
    }

    @Test
    fun `a late save of the previous entry does not store one that still loads`() {
        val rate = CompletableDeferred<Double>()
        coEvery { exchangeRatesLogic.convertAmount(any(), any(), any(), any()) } coAnswers {
            rate.await()
        }
        val second = expense("99.0")
        coEvery { transactionFee.find(TransactionId(second.id)) } coAnswers { awaitCancellation() }
        viewModel.runAsyncTest { state ->
            open(transferToDollar())
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(euro))
            delay(200)
            open(second)
            delay(200)

            rate.complete(2.0)
            delay(300)

            writes.toList() shouldBe emptyList()
        }
    }

    @Test
    fun `an account in another currency clears the fee`() {
        val transfer = transferToDollar()
        coEvery { transactionFee.find(TransactionId(transfer.id)) } returns fee(2_500.0)
        coEvery { exchangeRatesLogic.convertAmount(any(), any(), any(), any()) } returns 2.0
        viewModel.runAsyncTest { state ->
            open(transfer)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(euro))

            // The new exchange rate is saved on its own, before the account
            eventually(5.seconds) { storedFees.size shouldBe 2 }
            storedFees.map(StoredFee::amount) shouldBe listOf(null, null)
            state().fee shouldBe null
        }
    }

    @Test
    fun `an account in the same currency keeps the fee`() {
        val transaction = expense("10.0")
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2.5)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            // It has the base currency, which is also USD
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(withoutCurrency))

            eventually(5.seconds) { storedFees.size shouldBe 1 }
            storedFees.single().amount shouldBe 2.5
            storedFees.single().parent.getFromAccount() shouldBe AccountId(withoutCurrency.id)

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(rupiah))

            eventually(5.seconds) { storedFees.size shouldBe 2 }
            storedFees.last().amount shouldBe null
        }
    }

    @Test
    fun `an income cannot have a fee, and it comes back with the old type`() {
        val transaction = expense("10.0")
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2_500.0)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().canHaveFee shouldBe true

            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            state().canHaveFee shouldBe false
            // The use case deletes the fee of an income
            eventually(5.seconds) { (storedFees.last().parent is Income) shouldBe true }

            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE))
            state().canHaveFee shouldBe true
            state().fee shouldBe 2_500.0
            eventually(5.seconds) { (storedFees.last().parent is Expense) shouldBe true }
            storedFees.last().amount shouldBe 2_500.0
        }
    }

    @Test
    fun `a planned payment that is not paid yet cannot have a fee`() {
        val planned = expense("10.0").copy(dateTime = null, dueDate = Instant.EPOCH)
        coEvery {
            plannedPaymentsLogic.payOrGetLegacy(any<Transaction>(), any(), any(), any())
        } coAnswers {
            arg<suspend (Transaction) -> Unit>(3).invoke(
                firstArg<Transaction>().copy(dueDate = null, dateTime = Instant.EPOCH)
            )
        }
        viewModel.runAsyncTest { state ->
            open(planned)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().canHaveFee shouldBe false
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))
            state().fee shouldBe null

            viewModel.onEvent(EditTransactionViewEvent.OnPayPlannedPayment)

            eventually(5.seconds) { saved.size shouldBe 1 }
            delay(200)
            storedFees.toList() shouldBe emptyList()
        }
    }

    @Test
    fun `a duplicate gets its own fee`() {
        val transaction = expense("10.0")
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2_500.0)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.Duplicate)

            eventually(5.seconds) { writes.size shouldBe 3 }
            writes.toList() shouldBe listOf("transaction", "fee", "widget")
            storedFees.toList() shouldBe listOf(StoredFee(saved.single(), 2_500.0))
            (saved.single().id == TransactionId(transaction.id)) shouldBe false
        }
    }

    @Test
    fun `a transfer to someone else becomes an expense with the same details`() {
        val transfer = transferToDollar().copy(title = "Rent")
        coEvery { transactionFee.find(TransactionId(transfer.id)) } returns fee(2_500.0)
        viewModel.runAsyncTest { state ->
            open(transfer)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(
                EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE)
            )

            eventually(5.seconds) { storedFees.size shouldBe 1 }
            storedFees.single() shouldBe StoredFee(saved.single(), 2_500.0)
            with(saved.single() as Expense) {
                id shouldBe TransactionId(transfer.id)
                account shouldBe AccountId(rupiah.id)
                value.amount.value shouldBe 100_000.0
                title shouldBe NotBlankTrimmedString.unsafe("Rent")
            }
        }
    }

    @Test
    fun `only a fee that the user removed is deleted`() {
        val transaction = expense("10.0")
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            eventually(5.seconds) { saved.size shouldBe 1 }
            delay(200)
            storedFees.toList() shouldBe emptyList()

            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(0.0))
            eventually(5.seconds) { storedFees.size shouldBe 2 }
            storedFees.map(StoredFee::amount) shouldBe listOf(2_500.0, null)
            state().fee shouldBe null
        }
    }

    @Test
    fun `a fee does not get a fee of its own`() {
        val fee = expense("2.5").copy(id = TransactionId(UUID.randomUUID()).feeId().value)
        viewModel.runAsyncTest { state ->
            open(fee)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().canHaveFee shouldBe false

            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(1.0))
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("BI-FAST"))

            eventually(5.seconds) { saved.size shouldBe 1 }
            delay(200)
            storedFees.toList() shouldBe emptyList()
        }
    }

    @Test
    fun `a save that waits for the delete does not bring the entry and its fee back`() {
        val transaction = expense("10.0").copy(loanId = UUID.randomUUID())
        val loanUpdate = CompletableDeferred<Unit>()
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2_500.0)
        coEvery {
            loanTransactionsLogic.updateAssociatedLoanData(any(), any(), any(), any())
        } coAnswers { loanUpdate.await() }
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            delay(200)
            viewModel.onEvent(EditTransactionViewEvent.Delete)
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(6_500.0))
            open(expense("99.0"))

            loanUpdate.complete(Unit)

            eventually(5.seconds) { writes.contains("delete") shouldBe true }
            delay(300)
            writes.toList() shouldBe listOf("transaction", "fee", "widget", "delete")
        }
    }

    private data class StoredFee(val parent: DomainTransaction, val amount: Double?)

    private fun fee(amount: Double) = PositiveDouble.unsafe(amount)

    private fun transferToDollar() = expense("100000.0").copy(
        type = TransactionType.TRANSFER,
        accountId = rupiah.id,
        toAccountId = dollar.id,
        toAmount = BigDecimal("6.5"),
    )

    private fun openNew(
        type: TransactionType = TransactionType.EXPENSE,
        account: Account = dollar,
    ) {
        val screen = EditTransactionScreen(null, type, accountId = account.id)
        nav.navigateTo(MainScreen)
        nav.navigateTo(screen)
        viewModel.start(screen)
    }

    private fun tag(name: String) = Tag(
        id = TagId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        description = null,
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
        creationTimestamp = Instant.EPOCH,
    )
}
