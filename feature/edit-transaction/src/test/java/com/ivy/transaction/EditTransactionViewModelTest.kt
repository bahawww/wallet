package com.ivy.transaction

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
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.datamodel.Account
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountByIdAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.TrnByIdAct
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
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Before
import org.junit.Test
import com.ivy.data.model.Account as DomainAccount
import com.ivy.data.model.Transaction as DomainTransaction

class EditTransactionViewModelTest {
    private val rupiah = Account(name = "Rupiah", color = 0, currency = "IDR")
    private val dollar = Account(name = "Dollar", color = 0, currency = "USD")
    private val saved = CopyOnWriteArrayList<DomainTransaction>()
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
        every { refreshWidget(any()) } returns Unit
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(rupiah, dollar)
        val accountByIdAct = mockk<AccountByIdAct>()
        coEvery { accountByIdAct(rupiah.id) } returns rupiah
        coEvery { accountByIdAct(dollar.id) } returns dollar
        val accountRepository = mockk<AccountRepository>()
        coEvery { accountRepository.findById(AccountId(rupiah.id)) } returns rupiah.toDomain()
        coEvery { accountRepository.findById(AccountId(dollar.id)) } returns dollar.toDomain()
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findByText(any()) } returns emptyList()
        coEvery { tagRepository.findByIds(any()) } returns emptyList()
        coEvery { tagRepository.findByAssociatedId(any<AssociationId>()) } returns emptyList()
        val transactionRepository = mockk<TransactionRepository>()
        coEvery { transactionRepository.save(any()) } answers {
            saved += firstArg<DomainTransaction>()
        }
        val loanDao = mockk<LoanDao>()
        coEvery { loanDao.findById(any()) } returns null
        coEvery {
            loanTransactionsLogic.updateAssociatedLoanData(any(), any(), any(), any())
        } returns Unit
        viewModel = EditTransactionViewModel(
            context = mockk(),
            toaster = mockk(relaxed = true),
            loanDao = loanDao,
            settingsDao = settingsDao,
            nav = nav,
            sharedPrefs = mockk<SharedPrefs>(relaxed = true),
            exchangeRatesLogic = mockk<ExchangeRatesLogic>(),
            categoryCreator = mockk(),
            accountCreator = mockk(),
            plannedPaymentsLogic = mockk(),
            smartTitleSuggestionsLogic = titleSuggestionsLogic,
            loanTransactionsLogic = loanTransactionsLogic,
            accountsAct = accountsAct,
            categoryRepository = categoryRepository,
            trnByIdAct = trnByIdAct,
            accountByIdAct = accountByIdAct,
            transactionRepo = transactionRepository,
            transactionMapper = TransactionMapper(accountRepository),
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
            eventually(5.seconds) { state().amount shouldBe 10.0 }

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
            eventually(5.seconds) { state().amount shouldBe 10.0 }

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
            eventually(5.seconds) { state().amount shouldBe 10.0 }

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
            eventually(5.seconds) { state().amount shouldBe 10.0 }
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
            eventually(5.seconds) { state().amount shouldBe 10.0 }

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
        asset = AssetCode.unsafe(requireNotNull(currency)),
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
            eventually(5.seconds) { state().amount shouldBe 10.0 }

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

    private fun openNew() {
        val screen = EditTransactionScreen(null, TransactionType.EXPENSE, accountId = dollar.id)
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
