package com.ivy.planned.edit

import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.IntervalType
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test

class EditPlannedViewModelTest {
    private val cash = Account(name = "Cash", color = 0, currency = "USD")
    private val rule = PlannedPaymentRule(
        startDate = Instant.EPOCH,
        intervalN = 1,
        intervalType = IntervalType.MONTH,
        oneTime = false,
        type = TransactionType.EXPENSE,
        accountId = cash.id,
        amount = 10.0,
    )
    private val log = CopyOnWriteArrayList<String>()
    private val ruleDao = mockk<PlannedPaymentRuleDao>()
    private val ruleWriter = mockk<WritePlannedPaymentRuleDao>(relaxed = true)
    private val accountsAct = mockk<AccountsAct>()
    private val generator = mockk<PlannedPaymentsGenerator>()
    private val nav = Navigation()
    private val converter: TimeConverter = TestTimeConverter()

    private lateinit var viewModel: EditPlannedViewModel

    @Before
    fun setup() {
        val accountDao = mockk<AccountDao>()
        coEvery { accountDao.findById(cash.id) } returns cash.toEntity()
        coEvery { accountsAct(Unit) } returns persistentListOf(cash)
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "IDR", 0.0, "")
        val categoryRepository = mockk<CategoryRepository>()
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { ruleDao.findById(rule.id) } returns rule.toEntity()
        coEvery { generator.generate(any()) } coAnswers {
            log += "start"
            delay(200)
            log += "end"
        }
        viewModel = EditPlannedViewModel(
            accountDao = accountDao,
            categoryRepository = categoryRepository,
            settingsDao = settingsDao,
            nav = nav,
            plannedPaymentRuleDao = ruleDao,
            plannedPaymentsGenerator = generator,
            categoryCreator = mockk(),
            accountCreator = mockk(),
            accountsAct = accountsAct,
            plannedPaymentRuleWriter = ruleWriter,
            timeConverter = converter,
            toaster = mockk(relaxed = true),
        )
        val screen = EditPlannedScreen(rule.id, TransactionType.EXPENSE)
        nav.navigateTo(MainScreen)
        nav.navigateTo(PlannedPaymentsScreen)
        nav.navigateTo(screen)
    }

    private fun start() = viewModel.start(EditPlannedScreen(rule.id, TransactionType.EXPENSE))

    @Test
    fun `an edit followed by save does not generate the payments twice at once`() {
        viewModel.runAsyncTest { state ->
            start()
            eventually(5.seconds) { state().amount shouldBe 10.0 }

            viewModel.onEvent(EditPlannedScreenEvent.OnTitleChanged("Rent"))
            viewModel.onEvent(EditPlannedScreenEvent.OnSave(20.0))

            eventually(5.seconds) { log.size shouldBe 4 }
            log shouldBe listOf("start", "end", "start", "end")
        }
    }

    @Test
    fun `delete waits for the running generation`() {
        coEvery { generator.deleteUnpaid(any()) } answers {
            log += "delete"
        }
        viewModel.runAsyncTest { state ->
            start()
            eventually(5.seconds) { state().amount shouldBe 10.0 }

            viewModel.onEvent(EditPlannedScreenEvent.OnTitleChanged("Rent"))
            viewModel.onEvent(EditPlannedScreenEvent.OnDelete)

            eventually(5.seconds) { log.size shouldBe 3 }
            log shouldBe listOf("start", "end", "delete")
        }
    }

    @Test
    fun `double tap on save closes only the edit screen`() {
        viewModel.runAsyncTest { state ->
            start()
            eventually(5.seconds) { state().amount shouldBe 10.0 }

            viewModel.onEvent(EditPlannedScreenEvent.OnSave(20.0))
            viewModel.onEvent(EditPlannedScreenEvent.OnSave(20.0))
            eventually(5.seconds) { log.count { it == "end" } shouldBe 1 }
            delay(200)

            log.count { it == "end" } shouldBe 1
            nav.currentScreen shouldBe PlannedPaymentsScreen
        }
    }

    @Test
    fun `a one time payment without an interval can be saved`() {
        coEvery { ruleDao.findById(rule.id) } returns
            rule.copy(oneTime = true, intervalN = null, intervalType = null).toEntity()
        viewModel.runAsyncTest { state ->
            start()
            eventually(5.seconds) { state().amount shouldBe 10.0 }

            viewModel.onEvent(EditPlannedScreenEvent.OnSave(20.0))

            eventually(3.seconds) {
                coVerify { ruleWriter.save(match { it.amount == 20.0 }) }
            }
        }
    }

    @Test
    fun `the same kind of entry can be opened again`() = viewModel.runAsyncTest {
        repeat(2) {
            val screen = EditPlannedScreen(null, TransactionType.EXPENSE)
            viewModel.start(screen)
            viewModel.isShowing(screen) shouldBe true
        }
    }

    @Test
    fun `a type entered while a new payment loads is kept`() {
        val accountsLoad = CompletableDeferred<Unit>()
        coEvery { accountsAct(Unit) } coAnswers {
            accountsLoad.await()
            persistentListOf(cash)
        }
        viewModel.runAsyncTest { state ->
            viewModel.start(EditPlannedScreen(null, TransactionType.EXPENSE, amount = 7.0))
            state().amount shouldBe 7.0
            viewModel.onEvent(EditPlannedScreenEvent.OnSetTransactionType(TransactionType.INCOME))

            accountsLoad.complete(Unit)

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().amount shouldBe 7.0
            state().transactionType shouldBe TransactionType.INCOME
        }
    }

    @Test
    fun `the typed amount of an existing payment is saved once and closes the screen`() {
        viewModel.runAsyncTest { state ->
            start()
            eventually(5.seconds) { state().amount shouldBe 10.0 }

            viewModel.onEvent(EditPlannedScreenEvent.OnSave(25.0))

            eventually(5.seconds) { nav.currentScreen shouldBe PlannedPaymentsScreen }
            coVerify(exactly = 1) { ruleWriter.save(any()) }
            coVerify { ruleWriter.save(match { it.amount == 25.0 }) }
        }
    }
}
