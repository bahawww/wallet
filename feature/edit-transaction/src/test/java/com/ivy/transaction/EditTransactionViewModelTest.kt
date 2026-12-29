package com.ivy.transaction

import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.datamodel.Loan
import com.ivy.base.model.LoanRecordType
import com.ivy.data.model.LoanType
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.LoanEntity
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.data.db.dao.read.LoanRecordDao
import android.content.Context
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.refreshWidget
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account as DomainAccount
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Tag
import com.ivy.data.model.TagAssociation
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction as DomainTransaction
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
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.domain.usecase.fee.TransactionFeeUseCase
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.Picked
import com.ivy.ui.R
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountByIdAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.TrnByIdAct
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.DeleteTransactionUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LoanTransactionsLogic
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds

private const val SecondsOfDay = 24 * 60 * 60L

@Suppress("LargeClass")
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
    private val sortedCategories = mockk<SortedCategoriesAct>()
    private val categoryTypes = mockk<CategoryTypesUseCase>()
    private val accountOrder = mockk<AccountOrder>()
    private val accountsAct = mockk<AccountsAct>()
    private val templateResults = CopyOnWriteArrayList<TemplateResult>()
    private val nav = Navigation()
    private val ruleDao = mockk<PlannedPaymentRuleDao>()
    private val deleteTransaction = mockk<DeleteTransactionUseCase>()
    private val bills = mockk<BillsUseCase>()
    private val loanDao = mockk<LoanDao>()
    private val loanRecordDao = mockk<LoanRecordDao>()
    private val saveLoan = mockk<SaveLoanUseCase>()
    private val timeConverter = StandardTimeConverter(DeviceTimeProvider())
    private val accountRepository = mockk<AccountRepository>()
    private val dao = FakeTransactionDao()
    private val templateDao = FakeTransactionTemplateDao()
    private val undoToken = UndoToken(transactions = emptyList(), records = emptyList())
    private val database = TransactionRepository(
        mapper = TransactionMapper(accountRepository),
        transactionDao = dao,
        writeTransactionDao = dao,
        dispatchersProvider = TestDispatchersProvider,
        tagRepository = tagRepository,
    )

    private lateinit var viewModel: EditTransactionViewModel

    @Before
    fun setup() {
        mockkStatic("com.ivy.base.legacy.GlobalUtilsKt")
        every { refreshWidget(any()) } answers { writes += "widget" }
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        coEvery { accountsAct(Unit) } returns allAccounts
        coEvery { sortedCategories.invoke(any()) } returns emptyList()
        // Without a rate unless a test has one
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns null
        coEvery { categoryTypes.invoke() } returns emptyMap()
        every { accountOrder.sorted(any(), any(), any()) } answers { firstArg() }
        coEvery { transactionRepository.findAllWithOpening() } returns emptyList()
        coEvery { tagRepository.findByAllTagsForAssociations() } returns emptyMap()
        val accountByIdAct = mockk<AccountByIdAct>()
        allAccounts.forEach { account ->
            coEvery { accountByIdAct(account.id) } returns account
            coEvery { accountRepository.findById(AccountId(account.id)) } returns account.toDomain()
        }
        coEvery { accountRepository.findAll() } returns allAccounts.map { it.toDomain() }
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findByText(any()) } returns emptyList()
        coEvery { tagRepository.findByIds(any()) } returns emptyList()
        coEvery { tagRepository.findByAssociatedId(any<AssociationId>()) } returns emptyList()
        coEvery { transactionRepository.save(any()) } answers {
            saved += firstArg<DomainTransaction>()
            writes += "transaction"
        }
        coEvery { plannedPaymentsLogic.skip(any()) } answers { writes += "delete" }
        coEvery { transactionFee.find(any()) } returns null
        coEvery { transactionFee.set(any(), any(), any()) } answers {
            storedFees += StoredFee(firstArg(), secondArg<PositiveDouble?>()?.value)
            writes += "fee"
        }
        coEvery { ruleDao.findById(any()) } returns null
        coEvery { deleteTransaction(any()) } coAnswers {
            plannedPaymentsLogic.skip(TransactionId(firstArg()))
            undoToken
        }
        coEvery { loanDao.findById(any()) } returns null
        coEvery {
            loanTransactionsLogic.updateAssociatedLoanData(any(), any(), any(), any())
        } returns Unit
        viewModel = EditTransactionViewModel(
            context = mockk<Context> {
                every { getString(R.string.k3_common_fee) } returns "Biaya admin"
            },
            loanDao = loanDao,
            settingsDao = settingsDao,
            nav = nav,
            sharedPrefs = mockk<SharedPrefs>(relaxed = true),
            exchangeRatesLogic = exchangeRatesLogic,
            categoryCreator = mockk(),
            accountCreator = mockk(),
            loanTransactionsLogic = loanTransactionsLogic,
            accountsAct = accountsAct,
            categoryRepository = categoryRepository,
            trnByIdAct = trnByIdAct,
            accountByIdAct = accountByIdAct,
            transactionRepo = transactionRepository,
            transactionDao = dao,
            transactionMapper = TransactionMapper(accountRepository),
            transactionFee = transactionFee,
            templates = TemplatesUseCase(
                templateDao = templateDao,
                templateWriter = templateDao,
                accountRepository = accountRepository,
                categoryRepository = categoryRepository,
            ),
            tagRepository = tagRepository,
            tagMapper = mockk(),
            features = mockk(relaxed = true),
            timeConverter = timeConverter,
            timeProvider = DeviceTimeProvider(),
            sortedCategories = sortedCategories,
            categoryTypes = categoryTypes,
            dataObserver = DataObserver(),
            accountRepository = accountRepository,
            accountOrder = accountOrder,
            ruleDao = ruleDao,
            deleteTransaction = deleteTransaction,
            bills = bills,
            undo = mockk(relaxed = true),
            saveLoan = saveLoan,
            loanRecordDao = loanRecordDao,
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
            coVerify { transactionRepository.findAllWithOpening() }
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
            startCopy()
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.Save)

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

            viewModel.onEvent(EditTransactionViewEvent.Save)
            viewModel.onEvent(EditTransactionViewEvent.Save)
            eventually(5.seconds) { saved.size shouldBe 1 }
            delay(300)

            saved.size shouldBe 1
            nav.currentScreen shouldBe CategoriesScreen
        }
    }

    @Test
    fun `double tap on duplicate opens one copy`() {
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            val original = expense("10.0")
            open(original)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            nav.back()

            (nav.currentScreen as EditTransactionScreen).initialTransactionId shouldBe original.id
        }
    }

    @Test
    fun `a copy has what the original has and is saved only by the user`() {
        val tag = tag("kept")
        val original = expense("28.5").copy(title = "Warung Bu Sri", description = "Lunch")
        coEvery { tagRepository.associateTagToEntity(any(), any()) } returns Unit
        coEvery {
            tagRepository.findByAssociatedId(AssociationId(original.id))
        } returns listOf(tag)
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            open(original)
            eventually(5.seconds) { state().isLoading shouldBe false }
            val detail = nav.currentScreen

            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            startCopy()
            eventually(5.seconds) { state().isLoading shouldBe false }
            with(state()) {
                title shouldBe "Warung Bu Sri"
                description shouldBe "Lunch"
                amount shouldBe 28.5
                account shouldBe dollar
                transactionAssociatedTags shouldBe listOf(tag.id)
                dateTime shouldBe null
                // It can be left without a question
                hasUnsavedInput shouldBe false
            }
            delay(200)
            writes.toList() shouldBe emptyList()
            coVerify(exactly = 0) { tagRepository.associateTagToEntity(any(), any()) }

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(30.0))
            viewModel.onEvent(EditTransactionViewEvent.Save)

            eventually(5.seconds) { nav.currentScreen shouldBe detail }
            val copy = saved.single() as Expense
            (copy.id == TransactionId(original.id)) shouldBe false
            copy.value.amount.value shouldBe 30.0
            (copy.time == Instant.EPOCH) shouldBe false
            coVerify { tagRepository.associateTagToEntity(AssociationId(copy.id.value), tag.id) }
        }
    }

    @Test
    fun `a new entry after a copy that was left is empty`() {
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            open(expense("10.0").copy(title = "Lunch"))
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            startCopy()
            eventually(5.seconds) { state().isLoading shouldBe false }

            openNew()

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().title shouldBe null
            state().amount shouldBe 0.0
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
            // Before the mock changes: a load that runs meanwhile can miss its answer
            eventually(5.seconds) { state().customExchangeRateState.showCard shouldBe true }
            // The copy reads what is stored by then
            coEvery { trnByIdAct(transfer.id) } answers {
                (saved.lastOrNull() as Transfer?)?.let {
                    transfer.copy(
                        amount = it.fromValue.amount.value.toBigDecimal(),
                        toAmount = it.toValue.amount.value.toBigDecimal()
                    )
                } ?: transfer
            }

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(200_000.0))
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            // It opens once the edit is saved
            eventually(5.seconds) {
                (nav.currentScreen as EditTransactionScreen).initialTransactionId shouldBe null
            }
            startCopy()
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(state().amount))
            viewModel.onEvent(EditTransactionViewEvent.Save)

            eventually(5.seconds) {
                val copy = saved.single { it.id != TransactionId(transfer.id) } as Transfer
                copy.toValue.amount.value shouldBe (13.0 plusOrMinus 1e-9)
            }
        }
    }

    @Test
    fun `a transfer without a destination cannot be copied`() {
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(
                EditTransactionViewEvent.OnSetTransactionType(TransactionType.TRANSFER)
            )
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            delay(300)

            (nav.currentScreen as EditTransactionScreen).initialTransactionId shouldNotBe null
        }
    }

    @Test
    fun `a typed title is still there when the screen comes back after the app lock`() {
        viewModel.runAsyncTest { state ->
            val transaction = expense("10.0")
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            // The screen reads it again, after what is being saved
            coEvery { trnByIdAct(transaction.id) } answers {
                transaction.copy(title = saved.lastOrNull()?.title?.value)
            }
            viewModel.start(nav.currentScreen as EditTransactionScreen)

            eventually(5.seconds) { state().title shouldBe "Lunch" }
        }
    }

    @Test
    fun `an amount and a type entered while a new entry loads are saved`() {
        val categoriesLoad = CompletableDeferred<List<Category>>()
        coEvery { sortedCategories.invoke(any()) } coAnswers { categoriesLoad.await() }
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
            viewModel.onEvent(EditTransactionViewEvent.Save)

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
            viewModel.onEvent(EditTransactionViewEvent.Save)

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

            viewModel.onEvent(EditTransactionViewEvent.Save)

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

            // The user can have edited the fee itself, so only a change that concerns it is stored
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(20.0))
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(dollar))
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))
            eventually(5.seconds) { saved.size shouldBe 3 }
            delay(200)
            storedFees.toList() shouldBe emptyList()
            state().fee shouldBe 2_500.0

            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(6_500.0))
            eventually(5.seconds) { storedFees.map(StoredFee::amount) shouldBe listOf(6_500.0) }
        }
    }

    @Test
    fun `another currency asks before it moves the loan of the transaction`() {
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 2.0
        val loan = LoanEntity(name = "Raka", amount = 30.0, type = LoanType.LEND)
        coEvery { loanDao.findById(loan.id) } returns loan
        coEvery { loanRecordDao.findAllByLoanId(loan.id) } returns emptyList()
        coEvery { saveLoan.loan(any<Loan>(), true) } returns true
        val transaction = expense("30.0").copy(loanId = loan.id)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(rupiah))
            eventually(5.seconds) { state().detail.loanMove?.newAmount shouldBe 60.0 }
            state().account?.id shouldBe transaction.accountId
            coVerify(exactly = 0) { saveLoan.loan(any<Loan>(), any()) }

            viewModel.onEvent(EditTransactionViewEvent.OnMoveLoan)

            eventually(5.seconds) {
                coVerify { saveLoan.loan(match<Loan> { it.accountId == rupiah.id }, true) }
            }
        }
    }

    @Test
    fun `a record moves with its money, its worth in the loan stays`() {
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 2.0
        val loan = LoanEntity(name = "Raka", amount = 30.0, type = LoanType.LEND)
        val record = LoanRecordEntity(
            loanId = loan.id,
            amount = 10.0,
            dateTime = Instant.EPOCH,
            loanRecordType = LoanRecordType.DECREASE,
        )
        coEvery { loanDao.findById(loan.id) } returns loan
        coEvery { loanRecordDao.findById(record.id) } returns record
        coEvery { saveLoan.record(any<LoanRecord>(), true) } returns true
        val transaction = expense("10.0").copy(loanId = loan.id, loanRecordId = record.id)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(rupiah))
            eventually(5.seconds) { state().detail.loanMove?.isRecord shouldBe true }
            viewModel.onEvent(EditTransactionViewEvent.OnMoveLoan)

            eventually(5.seconds) {
                coVerify {
                    saveLoan.record(
                        match<LoanRecord> {
                            it.accountId == rupiah.id && it.amount == 20.0 && it.convertedAmount == 10.0
                        },
                        true
                    )
                }
            }
        }
    }

    @Test
    fun `the fee follows a new date and time`() {
        val transaction = expense("10.0")
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2_500.0)
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            val time = LocalDateTime.of(2026, 12, 1, 9, 30)
            viewModel.onEvent(EditTransactionViewEvent.OnDateTimeChanged(time))
            eventually(5.seconds) { storedFees.size shouldBe 1 }

            storedFees.map(StoredFee::amount) shouldBe listOf(2_500.0)
            storedFees.last().parent.time shouldBe with(timeConverter) { time.toUTC() }
        }
    }

    @Test
    fun `a fee that the user moved to another account stays as it is`() {
        useDatabase()
        val parent = expense("10.0")
        viewModel.runAsyncTest { state ->
            store(parent, 2.5)
            val moved = feeOf(parent)!!.copy(accountId = euro.id, title = "BI-FAST")
            dao.save(moved)
            open(parent)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().fee shouldBe null

            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(withoutCurrency))
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE))
            // Enter in the empty fee sheet
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(0.0))
            viewModel.onEvent(EditTransactionViewEvent.Save)

            eventually(5.seconds) { (nav.currentScreen is EditTransactionScreen) shouldBe false }
            dao.findById(parent.id)!!.accountId shouldBe withoutCurrency.id
            feeOf(parent) shouldBe moved
        }
    }

    @Test
    fun `an account in another currency and back brings the fee back`() {
        useDatabase()
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 2.0
        val parent = transferToDollar()
        viewModel.runAsyncTest { state ->
            store(parent, 2_500.0)
            val edited = feeOf(parent)!!.copy(title = "BI-FAST", description = "Dari HP")
            dao.save(edited)
            open(parent)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(euro))
            state().fee shouldBe null
            eventually(5.seconds) {
                dao.findById(parent.id)!!.accountId shouldBe euro.id
                feeOf(parent) shouldBe null
            }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(bank))
            state().fee shouldBe 2_500.0
            state().currency shouldBe "IDR"
            eventually(5.seconds) { feeOf(parent) shouldBe edited.copy(accountId = bank.id) }
            storedFees.map(StoredFee::amount).toSet() shouldBe setOf(2_500.0, null)
            storedFees.forEach {
                (it.amount == null) shouldBe (it.parent.getFromAccount() == AccountId(euro.id))
            }
        }
    }

    @Test
    fun `the wrong type and back keeps what the user gave the fee`() {
        useDatabase()
        val parent = expense("10.0")
        viewModel.runAsyncTest { state ->
            store(parent, 2.5)
            val edited = feeOf(parent)!!.copy(title = "BI-FAST", categoryId = UUID.randomUUID())
            dao.save(edited)
            open(parent)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            eventually(5.seconds) { feeOf(parent) shouldBe null }
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE))

            eventually(5.seconds) { feeOf(parent) shouldBe edited }
        }
    }

    @Test
    fun `a new entry keeps its fee through another currency and another type`() {
        useDatabase()
        viewModel.runAsyncTest { state ->
            openNew(TransactionType.EXPENSE, rupiah)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(500_000.0))
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(dollar))
            state().fee shouldBe null
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(bank))
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE))
            state().fee shouldBe 2_500.0
            dao.findAll() shouldBe emptyList()
            viewModel.onEvent(EditTransactionViewEvent.Save)

            eventually(5.seconds) { nav.currentScreen shouldBe MainScreen }
            dao.findAll().map { it.accountId to it.amount }.toSet() shouldBe
                setOf(bank.id to 500_000.0, bank.id to 2_500.0)
        }
    }

    @Test
    fun `a new entry in another currency is saved without the fee`() {
        useDatabase()
        viewModel.runAsyncTest { state ->
            openNew(TransactionType.EXPENSE, rupiah)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(dollar))
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(10.0))
            viewModel.onEvent(EditTransactionViewEvent.Save)

            eventually(5.seconds) { nav.currentScreen shouldBe MainScreen }
            dao.findAll().single().amount shouldBe 10.0
        }
    }

    @Test
    fun `a copy gets a fee and the deleted original takes only its own along`() {
        useDatabase()
        val parent = expense("10.0")
        viewModel.runAsyncTest { state ->
            store(parent, 2.5)
            nav.navigateTo(MainScreen)
            open(parent)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            startCopy()
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().fee shouldBe 2.5
            viewModel.onEvent(EditTransactionViewEvent.Save)
            eventually(5.seconds) { dao.findAll().size shouldBe 4 }
            nav.back()

            open(parent)
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.Delete {})

            eventually(5.seconds) { nav.currentScreen shouldBe MainScreen }
            val copy = dao.findAll().single { it.amount == 10.0 }
            dao.findAll().size shouldBe 2
            feeOf(copy.toLegacyDomain())!!.amount shouldBe 2.5
        }
    }

    @Test
    fun `a fee stays an expense`() {
        val fee = expense("2.5").copy(id = TransactionId(UUID.randomUUID()).feeId().value)
        viewModel.runAsyncTest { state ->
            open(fee)
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.INCOME))
            delay(200)

            state().transactionType shouldBe TransactionType.EXPENSE
            writes.toList() shouldBe emptyList()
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
            viewModel.onEvent(EditTransactionViewEvent.Save)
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
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } coAnswers {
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
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 2.0
        viewModel.runAsyncTest { state ->
            open(transfer)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(euro))

            eventually(5.seconds) { storedFees.map(StoredFee::amount) shouldBe listOf(null) }
            state().fee shouldBe null
        }
    }

    @Test
    fun `an account in the same currency keeps the fee`() {
        val transaction = expense("10.0")
        coEvery { transactionFee.find(TransactionId(transaction.id)) } returns fee(2.5)
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 15_000.0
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
        coEvery { bills.pay(any(), any()) } returns undoToken
        viewModel.runAsyncTest { state ->
            open(planned)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().canHaveFee shouldBe false
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2_500.0))
            state().fee shouldBe null

            val paid = CompletableDeferred<UndoToken>()
            viewModel.onEvent(EditTransactionViewEvent.PayPlanned(paid::complete))

            paid.await() shouldBe undoToken
            coVerify { bills.pay(planned.id, any()) }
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
            startCopy()
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.Save)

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
            viewModel.onEvent(EditTransactionViewEvent.Delete {})
            viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(6_500.0))
            open(expense("99.0"))

            loanUpdate.complete(Unit)

            eventually(5.seconds) { writes.contains("delete") shouldBe true }
            delay(300)
            writes.toList() shouldBe listOf("transaction", "widget", "delete")
        }
    }

    @Test
    fun `save as template keeps the entry open and does not save it`() {
        val original = expense("10.0").copy(
            title = " Kopi ",
            description = "",
            loanId = UUID.randomUUID(),
            recurringRuleId = UUID.randomUUID(),
        )
        viewModel.runAsyncTest { state ->
            open(original)
            eventually(5.seconds) { state().isLoading shouldBe false }
            val screen = nav.currentScreen

            saveAsTemplate(12.5)

            eventually(5.seconds) { templateResults shouldBe listOf(TemplateResult.Saved) }
            with(templateDao.findAll().single()) {
                title shouldBe "Kopi"
                description shouldBe null
                type shouldBe TransactionType.EXPENSE
                amount shouldBe 12.5
                accountId shouldBe dollar.id
                toAccountId shouldBe null
                toAmount shouldBe null
            }
            saved.size shouldBe 0
            nav.currentScreen shouldBe screen
        }
    }

    @Test
    fun `the same template is not saved twice`() = viewModel.runAsyncTest { state ->
        open(expense("10.0"))
        eventually(5.seconds) { state().isLoading shouldBe false }

        saveAsTemplate(10.0)
        saveAsTemplate(10.0)

        eventually(5.seconds) {
            templateResults.toSet() shouldBe setOf(TemplateResult.Saved, TemplateResult.Exists)
        }
        templateDao.findAll().size shouldBe 1
    }

    @Test
    fun `a new entry can become a template`() = viewModel.runAsyncTest { state ->
        openNew(TransactionType.INCOME)
        eventually(5.seconds) { state().isLoading shouldBe false }

        saveAsTemplate(0.0)
        saveAsTemplate(50.0)

        eventually(5.seconds) {
            templateResults shouldBe listOf(TemplateResult.Failed, TemplateResult.Saved)
        }
        with(templateDao.findAll().single()) {
            type shouldBe TransactionType.INCOME
            amount shouldBe 50.0
        }
        saved.size shouldBe 0
    }

    @Test
    fun `a template of a transfer keeps the rate for the amount that was typed`() =
        viewModel.runAsyncTest { state ->
            open(transferToDollar())
            eventually(5.seconds) { state().customExchangeRateState.showCard shouldBe true }

            saveAsTemplate(200_000.0)

            eventually(5.seconds) { templateDao.findAll().size shouldBe 1 }
            with(templateDao.findAll().single()) {
                toAccountId shouldBe dollar.id
                toAmount!! shouldBe (13.0 plusOrMinus 1e-9)
            }
        }

    @Test
    fun `the user is told that a template has no fee`() {
        val transfer = expense("100000.0").copy(
            type = TransactionType.TRANSFER,
            accountId = rupiah.id,
            toAccountId = bank.id,
            toAmount = BigDecimal("100000.0"),
        )
        coEvery { transactionFee.find(TransactionId(transfer.id)) } returns fee(2_500.0)
        viewModel.runAsyncTest { state ->
            open(transfer)
            eventually(5.seconds) { state().fee shouldBe 2_500.0 }

            saveAsTemplate(100_000.0)

            eventually(5.seconds) {
                templateResults shouldBe listOf(TemplateResult.SavedWithoutFee)
            }
            templateDao.findAll().single().toAmount shouldBe null
        }
    }

    @Test
    fun `the other account of a transfer swaps both in one save`() {
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } answers {
            // The third argument is the currency converted from
            if (arg<String>(2) == "USD") 15_000.0 else 1 / 15_000.0
        }
        viewModel.runAsyncTest { state ->
            open(transferToDollar())
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(dollar))
            eventually(5.seconds) { saved.size shouldBe 1 }
            state().account shouldBe dollar
            state().toAccount shouldBe rupiah
            state().currency shouldBe "USD"
            with(saved.single() as Transfer) {
                fromAccount shouldBe AccountId(dollar.id)
                toAccount shouldBe AccountId(rupiah.id)
                // 100.000 rupiah are 6,67 dollar of the new source
                fromValue.amount.value shouldBe 6.67
                toValue.amount.value shouldBe (6.67 * 15_000.0 plusOrMinus 1e-6)
            }

            viewModel.onEvent(EditTransactionViewEvent.OnToAccountChanged(dollar))
            eventually(5.seconds) { saved.size shouldBe 2 }
            state().account shouldBe rupiah
            state().toAccount shouldBe dollar
            delay(200)
            saved.size shouldBe 2
        }
    }

    @Test
    fun `a new transfer always has a destination that is not its source`() {
        viewModel.runAsyncTest { state ->
            openNew(TransactionType.TRANSFER, rupiah)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().toAccount shouldBe dollar

            viewModel.onEvent(EditTransactionViewEvent.OnToAccountChanged(rupiah))
            eventually(5.seconds) { state().account shouldBe dollar }
            state().toAccount shouldBe rupiah

            viewModel.onEvent(
                EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE)
            )
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(rupiah))
            viewModel.onEvent(
                EditTransactionViewEvent.OnSetTransactionType(TransactionType.TRANSFER)
            )
            eventually(5.seconds) { state().account shouldBe rupiah }
            state().toAccount shouldBe dollar
        }
    }

    @Test
    fun `what becomes a transfer keeps its type until it has a destination, but not the old amount`() {
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 2.0
        viewModel.runAsyncTest { state ->
            open(expense("10"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(
                EditTransactionViewEvent.OnSetTransactionType(TransactionType.TRANSFER)
            )
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(25.0))
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Tabungan"))

            eventually(5.seconds) { saved.size shouldBe 3 }
            with(saved.last() as Expense) {
                value.amount.value shouldBe 25.0
                title shouldBe NotBlankTrimmedString.unsafe("Tabungan")
            }
            state().transactionType shouldBe TransactionType.TRANSFER

            viewModel.onEvent(EditTransactionViewEvent.OnToAccountChanged(rupiah))

            eventually(5.seconds) { saved.size shouldBe 4 }
            (saved.last() as Transfer).fromValue.amount.value shouldBe 25.0
        }
    }

    @Test
    fun `every change of a transfer is saved once`() {
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 2.0
        viewModel.runAsyncTest { state ->
            open(transferToDollar())
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(200_000.0))
            viewModel.onEvent(EditTransactionViewEvent.OnDescriptionChanged("Kurs"))
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Tabungan"))
            eventually(5.seconds) { saved.size shouldBe 3 }
            viewModel.onEvent(EditTransactionViewEvent.UpdateExchangeRate(0.5))
            eventually(5.seconds) { saved.size shouldBe 4 }
            viewModel.onEvent(EditTransactionViewEvent.OnToAccountChanged(euro))
            eventually(5.seconds) { saved.size shouldBe 5 }
            delay(200)

            saved.size shouldBe 5
            with(saved.last() as Transfer) {
                title shouldBe NotBlankTrimmedString.unsafe("Tabungan")
                description shouldBe NotBlankTrimmedString.unsafe("Kurs")
                fromValue.amount.value shouldBe 200_000.0
                toValue.amount.value shouldBe 400_000.0
            }
            (saved[3] as Transfer).toValue.amount.value shouldBe 100_000.0
        }
    }

    @Test
    fun `others with the same name are shown newest first`() {
        useDatabase()
        val shown = expense("1.0").copy(title = "Warung Bu Sri")
        fun visit(day: Long, title: String = "Warung Bu Sri") = expense("$day.0").copy(
            title = title,
            dateTime = Instant.EPOCH.plusSeconds(day * SecondsOfDay)
        )
        viewModel.runAsyncTest { state ->
            listOf(3L, 7L, 5L, 2L, 6L, 4L).forEach { store(visit(it), 0.5) }
            store(visit(9, title = "Warung Bu Sri Dua"), 0.5)
            store(visit(8, title = "warung bu sri"), 0.5)
            // Of the next month
            store(visit(40), 0.5)
            store(shown, 0.5)

            open(shown)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().others.map(OtherEntry::amount) shouldBe listOf(7.0, 6.0, 5.0, 4.0, 3.0, 2.0)
            state().others.first().currency shouldBe "USD"

            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Warung Bu Sri Dua"))
            eventually(5.seconds) { state().others.map(OtherEntry::amount) shouldBe listOf(9.0) }
            viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged(""))
            eventually(5.seconds) { state().others shouldBe emptyList() }
        }
    }

    @Test
    fun `an unpaid planned payment with the same name is not one of the others`() {
        useDatabase()
        val shown = expense("1.0").copy(title = "IndiHome")
        viewModel.runAsyncTest { state ->
            store(shown.copy(id = UUID.randomUUID(), dateTime = null, dueDate = Instant.EPOCH), 0.5)
            store(shown, 0.5)

            open(shown)

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().others shouldBe emptyList()
        }
    }

    @Test
    fun `a template fills a new entry, which is saved only by the user`() {
        coEvery { categoryRepository.findById(any()) } returns null
        viewModel.runAsyncTest { state ->
            templateDao.save(
                TransactionTemplateEntity(
                    title = "Tabungan",
                    type = TransactionType.TRANSFER,
                    amount = 100_000.0,
                    accountId = rupiah.id,
                    toAccountId = dollar.id,
                    toAmount = 6.5,
                    categoryId = null,
                    description = "Tiap bulan",
                    id = UUID.randomUUID(),
                )
            )
            openNew()
            eventually(5.seconds) { state().templates.size shouldBe 1 }

            viewModel.onEvent(
                EditTransactionViewEvent.FillFromTemplate(state().templates.single())
            )

            eventually(5.seconds) { state().customExchangeRateState.showCard shouldBe true }
            with(state()) {
                transactionType shouldBe TransactionType.TRANSFER
                amount shouldBe 100_000.0
                account shouldBe rupiah
                toAccount shouldBe dollar
                title shouldBe "Tabungan"
                description shouldBe "Tiap bulan"
                customExchangeRateState.exchangeRate shouldBe 0.000065
                // What the template brought would be lost by leaving
                hasUnsavedInput shouldBe true
            }
            saved.size shouldBe 0

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(200_000.0))
            viewModel.onEvent(EditTransactionViewEvent.Save)

            eventually(5.seconds) { saved.size shouldBe 1 }
            (saved.single() as Transfer).toValue.amount.value shouldBe (13.0 plusOrMinus 1e-9)
        }
    }

    @Test
    fun `a new entry knows what would be lost`() = viewModel.runAsyncTest { state ->
        openNew()
        eventually(5.seconds) { state().isLoading shouldBe false }
        state().hasUnsavedInput shouldBe false

        viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged("Lunch"))
        state().hasUnsavedInput shouldBe true
        viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged(""))
        state().hasUnsavedInput shouldBe false
        viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(2.5))
        state().hasUnsavedInput shouldBe true
    }

    @Test
    fun `the day of a payment that is not paid yet can be changed`() {
        val planned = expense("10.0").copy(dateTime = null, dueDate = Instant.EPOCH)
        viewModel.runAsyncTest { state ->
            open(planned)
            eventually(5.seconds) { state().isLoading shouldBe false }

            val morning = LocalDateTime.of(2026, 12, 1, 9, 30)
            viewModel.onEvent(EditTransactionViewEvent.OnDateTimeChanged(morning))

            val noon = LocalDateTime.of(2026, 12, 1, 12, 0)
            state().dueDate shouldBe with(timeConverter) { noon.toUTC() }
            state().dateTime shouldBe null
            eventually(5.seconds) { saved.size shouldBe 1 }
        }
    }

    @Test
    fun `a new entry without accounts stays open`() {
        coEvery { accountsAct(Unit) } returns persistentListOf()
        nav.navigateTo(MainScreen)
        val screen = EditTransactionScreen(null, TransactionType.EXPENSE)
        nav.navigateTo(screen)
        viewModel.runAsyncTest { state ->
            viewModel.start(screen)

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().account shouldBe null
            nav.currentScreen shouldBe screen
        }
    }

    @Test
    fun `an amount typed while the form loads is not replaced by the one it opened with`() {
        val accounts = CompletableDeferred<Unit>()
        coEvery { accountsAct(Unit) } coAnswers {
            accounts.await()
            allAccounts
        }
        val screen = EditTransactionScreen(null, TransactionType.EXPENSE, amount = 5.0)
        nav.navigateTo(screen)
        viewModel.runAsyncTest { state ->
            viewModel.start(screen)
            eventually(5.seconds) { state().amount shouldBe 5.0 }

            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(52.0))
            accounts.complete(Unit)

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().amount shouldBe 52.0
            state().hasUnsavedInput shouldBe true
        }
    }

    @Test
    fun `the balances of the form count what is paid until today`() {
        val history = listOf(
            domain(expense("10.0")),
            domain(expense("500.0").copy(dateTime = null, dueDate = Instant.EPOCH)),
            domain(
                expense("100.0").copy(
                    type = TransactionType.TRANSFER,
                    accountId = bank.id,
                    toAccountId = dollar.id,
                    toAmount = BigDecimal("40.0")
                )
            ),
        )
        coEvery { transactionRepository.findAllWithOpening() } returns history
        viewModel.runAsyncTest { state ->
            openNew()

            eventually(5.seconds) { state().entry.balances?.get(dollar.id) shouldBe 30.0 }
            state().entry.balances?.get(bank.id) shouldBe -100.0
            state().entry.balances?.get(euro.id) shouldBe 0.0
        }
    }

    @Test
    fun `a transfer without a rate is not saved until one is typed`() {
        coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns null
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            openNew(TransactionType.TRANSFER, rupiah)
            eventually(5.seconds) { state().customExchangeRateState.showCard shouldBe true }
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(1_670_000.0))
            val save = EditTransactionViewEvent.SaveEntry(onSaved = {}, onFailed = {})

            viewModel.onEvent(save)
            delay(200)
            saved.size shouldBe 0

            viewModel.onEvent(EditTransactionViewEvent.UpdateExchangeRate(1.0 / 16_000))
            eventually(5.seconds) { state().entry.isRateTyped shouldBe true }
            viewModel.onEvent(save)

            eventually(5.seconds) { saved.size shouldBe 1 }
            (saved.single() as Transfer).toValue.amount.value shouldBe 104.38
        }
    }

    @Test
    fun `a new entry says that it is saved and saves once on a double tap`() {
        var told = 0
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            openNew()
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(12.0))
            val save = EditTransactionViewEvent.SaveEntry(onSaved = { told++ }, onFailed = {})

            viewModel.onEvent(save)
            viewModel.onEvent(save)

            eventually(5.seconds) { told shouldBe 1 }
            delay(200)
            saved.size shouldBe 1
            nav.currentScreen shouldBe MainScreen
        }
    }

    @Test
    fun `a new entry that could not be saved stays and can be saved again`() {
        var failures = 0
        coEvery { transactionRepository.save(any()) } throws IllegalStateException("full")
        viewModel.runAsyncTest { state ->
            openNew()
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(12.0))
            val screen = nav.currentScreen
            val save = EditTransactionViewEvent.SaveEntry(onSaved = {}, onFailed = { failures++ })

            viewModel.onEvent(save)
            eventually(5.seconds) { failures shouldBe 1 }
            viewModel.onEvent(save)

            eventually(5.seconds) { failures shouldBe 2 }
            nav.currentScreen shouldBe screen
        }
    }

    @Test
    fun `a tag renamed to the name of another one becomes that one`() {
        val kept = tag("Kerja")
        val merged = tag("Kantor")
        val row = AssociationId(UUID.randomUUID())
        coEvery { tagRepository.findAll() } returns listOf(kept, merged)
        coEvery { tagRepository.findByAllAssociatedIdForTagId(listOf(merged.id)) } returns
            mapOf(merged.id to listOf(TagAssociation(merged.id, row)))
        coEvery { tagRepository.associateTagToEntity(any(), any()) } returns Unit
        coEvery { tagRepository.deleteById(any()) } returns Unit
        viewModel.runAsyncTest { state ->
            openNew()
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditTransactionViewEvent.TagEvent.SetTags(setOf(merged.id), newName = null))

            viewModel.onEvent(EditTransactionViewEvent.TagEvent.RenameTag(merged.id, "kerja"))

            eventually(5.seconds) { state().transactionAssociatedTags shouldBe listOf(kept.id) }
            coVerify {
                tagRepository.associateTagToEntity(row, kept.id)
                tagRepository.deleteById(merged.id)
            }
        }
    }

    @Test
    fun `a deleted transaction is not replaced by a new one`() {
        val transaction = expense("10.0")
        viewModel.runAsyncTest { state ->
            coEvery { trnByIdAct(transaction.id) } returns null
            viewModel.start(EditTransactionScreen(transaction.id, transaction.type))

            eventually(5.seconds) { state().detail.isGone shouldBe true }
            state().isLoading shouldBe true
        }
    }

    @Test
    fun `another account converts the amount, and without a rate the old one stays`() {
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(rupiah))
            eventually(5.seconds) { state().detail.notice?.isSaveFailed shouldBe false }
            state().account shouldBe dollar
            saved.size shouldBe 0

            coEvery { exchangeRatesLogic.convertAmountOrNull(any(), any(), any(), any()) } returns 15_000.0
            viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(rupiah))
            eventually(5.seconds) { saved.size shouldBe 1 }
            state().amount shouldBe 150_000.0
            state().account shouldBe rupiah
        }
    }

    @Test
    fun `a transfer to a currency without a rate is saved once the rate is typed`() {
        viewModel.runAsyncTest { state ->
            open(expense("10.0"))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.ToTransfer(rupiah))
            eventually(5.seconds) { state().detail.rateAsk shouldBe rupiah }
            viewModel.onEvent(EditTransactionViewEvent.OnDestinationRate(null))
            eventually(5.seconds) { state().detail.rateAsk shouldBe null }
            state().transactionType shouldBe TransactionType.EXPENSE

            viewModel.onEvent(EditTransactionViewEvent.ToTransfer(rupiah))
            eventually(5.seconds) { state().detail.rateAsk shouldBe rupiah }
            viewModel.onEvent(EditTransactionViewEvent.OnDestinationRate(16_000.0))

            eventually(5.seconds) { saved.size shouldBe 1 }
            (saved.single() as Transfer).toValue.amount.value shouldBe 160_000.0
        }
    }

    @Test
    fun `the tags of a transaction that exists are stored at once`() {
        val kept = tag("kept")
        val dropped = tag("dropped")
        val added = tag("added")
        coEvery { tagRepository.findByAssociatedId(any<AssociationId>()) } returns listOf(kept, dropped)
        coEvery { tagRepository.associateTagToEntity(any(), any()) } returns Unit
        coEvery { tagRepository.removeTagAssociation(any(), any()) } returns Unit
        val transaction = expense("10.0")
        viewModel.runAsyncTest { state ->
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(EditTransactionViewEvent.TagEvent.SetTags(setOf(kept.id, added.id), newName = null))

            val id = AssociationId(transaction.id)
            eventually(5.seconds) { coVerify { tagRepository.removeTagAssociation(id, dropped.id) } }
            coVerify { tagRepository.associateTagToEntity(id, added.id) }
            coVerify(exactly = 0) { tagRepository.associateTagToEntity(id, kept.id) }
        }
    }

    @Test
    fun `delete hands back what undoes it and leaves every page of the transaction`() {
        nav.navigateTo(MainScreen)
        viewModel.runAsyncTest { state ->
            val transaction = expense("10.0")
            open(transaction)
            // open() changes the mock that the first load reads
            eventually(5.seconds) { state().isLoading shouldBe false }
            nav.navigateTo(CategoriesScreen)
            open(transaction)
            eventually(5.seconds) { state().isLoading shouldBe false }

            val deleted = CompletableDeferred<UndoToken>()
            viewModel.onEvent(EditTransactionViewEvent.Delete(deleted::complete))

            deleted.await() shouldBe undoToken
            coVerify { deleteTransaction(transaction.id) }
            nav.currentScreen shouldBe CategoriesScreen
            nav.back()
            nav.currentScreen shouldBe MainScreen
        }
    }

    @Test
    fun `an account made from the form is chosen when the form is back`() {
        viewModel.runAsyncTest { state ->
            openNew()
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(
                EditTransactionViewEvent.Refresh(Picked.Account(euro.id), AccountSide.Source)
            )

            eventually(5.seconds) { state().account shouldBe euro }
            state().currency shouldBe "EUR"
        }
    }

    private fun domain(transaction: Transaction) = runBlocking {
        transaction.toDomain(TransactionMapper(accountRepository))!!
    }

    private fun saveAsTemplate(amount: Double) {
        viewModel.onEvent(EditTransactionViewEvent.SaveAsTemplate(amount) { templateResults += it })
    }

    /** What the screen does that a copy opens. */
    private fun startCopy() {
        val screen = nav.currentScreen as EditTransactionScreen
        screen.initialTransactionId shouldBe null
        viewModel.start(screen)
    }

    /** The form on a database, to see what is left there. */
    private fun useDatabase() {
        val fees = TransactionFeeUseCase(database, categoryRepository)
        coEvery { categoryRepository.findById(any()) } returns null
        coEvery { categoryRepository.findMaxOrderNum() } returns 0.0
        coEvery { categoryRepository.save(any()) } returns Unit
        coEvery { transactionRepository.save(any()) } coAnswers { database.save(firstArg()) }
        coEvery { plannedPaymentsLogic.skip(any()) } coAnswers {
            database.skipById(TransactionId(firstArg<UUID>()))
        }
        coEvery { transactionFee.find(any()) } coAnswers {
            fees.find(TransactionId(firstArg<UUID>()))
        }
        coEvery { transactionFee.set(any(), any(), any()) } coAnswers {
            val fee = secondArg<PositiveDouble?>()
            storedFees += StoredFee(firstArg(), fee?.value)
            fees.set(firstArg(), fee, NotBlankTrimmedString.unsafe(thirdArg<String>()))
        }
    }

    private suspend fun store(transaction: Transaction, feeAmount: Double) {
        val parent = transaction.toDomain(TransactionMapper(accountRepository))!!
        database.save(parent)
        transactionFee.set(parent, fee(feeAmount), NotBlankTrimmedString.unsafe("Biaya admin"))
        storedFees.clear()
    }

    private suspend fun feeOf(transaction: Transaction) =
        dao.findById(TransactionId(transaction.id).feeId().value)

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
