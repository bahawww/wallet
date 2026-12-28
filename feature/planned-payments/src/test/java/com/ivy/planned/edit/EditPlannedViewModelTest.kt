package com.ivy.planned.edit

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.model.Expense
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.planned.list.BillWriter
import com.ivy.planned.list.BillsFixture
import com.ivy.planned.list.BillsMemory
import com.ivy.planned.list.WriteResult
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test

class EditPlannedViewModelTest {
    private val youtube = PlannedFixture.rule("YouTube")
    private var refs = PlannedFixture.refs()
    private val loader = mockk<PlannedLoader>()
    private val store = mockk<PlannedStore>(relaxed = true)
    private val billsUseCase = mockk<BillsUseCase>(relaxed = true)
    private val logic = mockk<PlannedPaymentsLogic>(relaxed = true)
    private val writer = mockk<BillWriter>()
    private val memory = BillsMemory(KitClock)
    private val sharedPrefs = mockk<SharedPrefs>()
    private val nav = Navigation()
    private val problems = mutableListOf<PlannedProblem>()

    private lateinit var viewModel: EditPlannedViewModel

    @Before
    fun setup() {
        coEvery { loader.load() } answers { refs }
        coEvery { store.isFirst() } returns false
        every { sharedPrefs.getBoolean(any(), any()) } returns false
        every { writer.write(any(), any()) } answers {
            runBlocking { secondArg<suspend () -> Any?>().invoke() }
            firstArg<(WriteResult) -> Unit>().invoke(WriteResult.Done(null))
        }
        viewModel = EditPlannedViewModel(
            loader = loader,
            store = store,
            billsUseCase = billsUseCase,
            paymentsLogic = logic,
            writer = writer,
            memory = memory,
            sharedPrefs = sharedPrefs,
            dataObserver = DataObserver(),
            timeProvider = KitClock,
            nav = nav,
        )
        nav.navigateTo(MainScreen)
    }

    private fun entry(rule: PlannedPaymentRule = youtube): EditPlannedScreen =
        EditPlannedScreen(rule.id, rule.type)

    private fun open(screen: EditPlannedScreen, vararg below: com.ivy.navigation.Screen) {
        below.forEach { nav.navigateTo(it) }
        nav.navigateTo(screen)
        viewModel.start(screen)
    }

    private fun change(change: PlannedChange) {
        viewModel.onEvent(EditPlannedScreenEvent.OnChange(change) { problems += it })
    }

    private fun save(amount: Double) {
        viewModel.onEvent(EditPlannedScreenEvent.OnSave(amount, canNotify = false) { problems += it })
    }

    private fun date(month: Int, day: Int) = java.time.LocalDate.of(if (month == 1) 2027 else 2026, month, day)

    @Test
    fun `a new price is saved at once, the payments are not made again`() = viewModel.runAsyncTest { state ->
        open(entry(), PlannedPaymentsScreen)
        eventually(5.seconds) { state().isLoading shouldBe false }

        change(PlannedChange.Amount(65_000.0))

        eventually(5.seconds) { coVerify { store.update(match { it.amount == 65_000.0 }) } }
        coVerify(exactly = 0) { store.reschedule(any()) }
        (nav.currentScreen is EditPlannedScreen) shouldBe true
    }

    @Test
    fun `another schedule starts at the next date`() = viewModel.runAsyncTest { state ->
        open(entry(), PlannedPaymentsScreen)
        eventually(5.seconds) { state().date shouldBe date(12, 26) }

        change(PlannedChange.Schedule(null))

        eventually(5.seconds) {
            coVerify {
                store.reschedule(
                    match { it.oneTime && it.intervalN == null && it.startDate == BillsFixture.instant(date(12, 26)) }
                )
            }
        }
    }

    @Test
    fun `an account of another currency takes the price at the rate of today`() {
        refs = PlannedFixture.refs(accounts = KitFixtureDomain.accounts() + PlannedFixture.dollars)
        viewModel.runAsyncTest { state ->
            open(entry(), PlannedPaymentsScreen)
            eventually(5.seconds) { state().isLoading shouldBe false }

            change(PlannedChange.Account(PlannedFixture.dollars.id.value))

            // 59.000 at 16.700
            eventually(5.seconds) { coVerify { store.update(match { it.amount == 3.53 }) } }
        }
    }

    @Test
    fun `without a rate the account stays`() {
        val yen = PlannedFixture.dollars.copy(asset = com.ivy.data.model.primitive.AssetCode.unsafe("JPY"))
        refs = PlannedFixture.refs(accounts = KitFixtureDomain.accounts() + yen)
        viewModel.runAsyncTest { state ->
            open(entry(), PlannedPaymentsScreen)
            eventually(5.seconds) { state().isLoading shouldBe false }

            change(PlannedChange.Account(yen.id.value))

            problems shouldBe listOf(PlannedProblem.NoRate)
            state().account?.name shouldBe "GoPay"
            coVerify(exactly = 0) { store.update(any()) }
        }
    }

    @Test
    fun `a change that cannot be saved is taken back`() {
        coEvery { store.update(any()) } throws IllegalStateException("disk full")
        viewModel.runAsyncTest { state ->
            open(entry(), PlannedPaymentsScreen)
            eventually(5.seconds) { state().isLoading shouldBe false }

            change(PlannedChange.Title("Youtube Premium"))

            eventually(5.seconds) { problems.size shouldBe 1 }
            (problems.single() is PlannedProblem.NotSaved) shouldBe true
            eventually(5.seconds) { state().title shouldBe "YouTube" }
        }
    }

    @Test
    fun `a new one starts with the first account and the film category`() = viewModel.runAsyncTest { state ->
        open(EditPlannedScreen(null, TransactionType.EXPENSE))

        eventually(5.seconds) { state().account?.name shouldBe "BCA" }
        state().category?.name shouldBe "Hiburan"
        state().date shouldBe date(12, 28)
        state().isChanged shouldBe false
    }

    @Test
    fun `a double tap on save makes one subscription and goes to Langganan`() {
        coEvery { store.isFirst() } returns true
        coEvery { store.create(any(), any()) } coAnswers { delay(200) }
        viewModel.runAsyncTest { state ->
            open(EditPlannedScreen(null, TransactionType.EXPENSE), PlannedPaymentsScreen)
            eventually(5.seconds) { state().isLoading shouldBe false }
            change(PlannedChange.Title("Apple Music "))

            save(55_000.0)
            save(55_000.0)

            eventually(5.seconds) { nav.currentScreen shouldBe PlannedPaymentsScreen }
            delay(300)
            coVerify(exactly = 1) {
                store.create(match { it.title == "Apple Music" && it.amount == 55_000.0 }, emptySet())
            }
            memory.day shouldBe date(12, 28)
            memory.asksNotification shouldBe true
            nav.back()
            nav.currentScreen shouldBe MainScreen
        }
    }

    @Test
    fun `saved from Ulangi the new transaction is gone too`() = viewModel.runAsyncTest { state ->
        val tag = PlannedFixture.tag("Bulanan")
        val screen = EditPlannedScreen(
            plannedPaymentRuleId = null,
            type = TransactionType.EXPENSE,
            title = "Kos",
            startDate = date(1, 5),
            tagIds = listOf(tag),
            fromEntry = true
        )
        open(screen, EditTransactionScreen(null, TransactionType.EXPENSE))
        eventually(5.seconds) { state().isLoading shouldBe false }
        // A transaction without a category stays without one
        state().category shouldBe null

        save(1_500_000.0)

        eventually(5.seconds) { nav.currentScreen shouldBe PlannedPaymentsScreen }
        coVerify { store.create(match { it.startDate == BillsFixture.instant(date(1, 5)) }, setOf(tag)) }
        nav.back()
        nav.currentScreen shouldBe MainScreen
    }

    @Test
    fun `a one time payment without an interval can be saved`() = viewModel.runAsyncTest { state ->
        open(EditPlannedScreen(null, TransactionType.EXPENSE, title = "Kado", oneTime = true))
        eventually(5.seconds) { state().isLoading shouldBe false }

        save(20_000.0)

        eventually(3.seconds) {
            coVerify { store.create(match { it.oneTime && it.intervalN == null && it.amount == 20_000.0 }, any()) }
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
        val load = CompletableDeferred<Unit>()
        coEvery { loader.load() } coAnswers {
            load.await()
            refs
        }
        viewModel.runAsyncTest { state ->
            open(EditPlannedScreen(null, TransactionType.EXPENSE, amount = 7.0))
            state().amount shouldBe 7.0
            change(PlannedChange.Type(TransactionType.INCOME))

            load.complete(Unit)

            eventually(5.seconds) { state().isLoading shouldBe false }
            state().amount shouldBe 7.0
            state().type shouldBe TransactionType.INCOME
            state().category?.name shouldBe "Gaji"
        }
    }

    @Test
    fun `stop goes back to Langganan and stops the rule`() = viewModel.runAsyncTest { state ->
        open(entry(), PlannedPaymentsScreen)
        eventually(5.seconds) { state().isLoading shouldBe false }

        viewModel.onEvent(EditPlannedScreenEvent.OnStop {})

        nav.currentScreen shouldBe PlannedPaymentsScreen
        coVerify { billsUseCase.stop(youtube.id) }
    }

    @Test
    fun `stopped from Beranda it goes to Langganan`() = viewModel.runAsyncTest { state ->
        open(entry())
        eventually(5.seconds) { state().isLoading shouldBe false }

        viewModel.onEvent(EditPlannedScreenEvent.OnStop {})

        nav.currentScreen shouldBe PlannedPaymentsScreen
        nav.back()
        nav.currentScreen shouldBe MainScreen
    }

    @Test
    fun `a payment that is not made yet is saved before it is paid`() {
        refs = PlannedFixture.refs(transactions = PlannedFixture.history())
        val saved = slot<Transaction>()
        coEvery { store.save(capture(saved)) } returns Unit
        viewModel.runAsyncTest { state ->
            open(entry(), PlannedPaymentsScreen)
            eventually(5.seconds) { state().date shouldBe date(12, 26) }
            val id: UUID = checkNotNull(state().bill).id

            viewModel.onEvent(EditPlannedScreenEvent.OnOpenBill)
            viewModel.onEvent(EditPlannedScreenEvent.OnBill(PayChange.Amount(61_000.0)) {})
            viewModel.onEvent(EditPlannedScreenEvent.OnPay {})

            saved.captured.id shouldBe TransactionId(id)
            saved.captured.time shouldBe BillsFixture.instant(date(12, 26))
            saved.captured.settled shouldBe false
            coVerifyOrder {
                store.save(any())
                billsUseCase.pay(id, any())
            }
            val paid = slot<(Transaction) -> Transaction>()
            coVerify { billsUseCase.pay(id, capture(paid)) }
            (paid.captured(saved.captured) as Expense).value.amount.value shouldBe 61_000.0
            // The price of the subscription stays
            state().amount shouldBe 59_000.0
        }
    }

    @Test
    fun `a copy starts at the next date and keeps the tags`() {
        val tag = PlannedFixture.tag("Kerja")
        refs = refs.copy(tagged = mapOf(youtube.id to setOf(tag)))
        viewModel.runAsyncTest { state ->
            open(entry(), PlannedPaymentsScreen)
            eventually(5.seconds) { state().date shouldBe date(12, 26) }

            viewModel.onEvent(EditPlannedScreenEvent.OnCopy)

            val copy = nav.currentScreen as EditPlannedScreen
            copy.plannedPaymentRuleId shouldBe null
            copy.startDate shouldBe date(12, 26)
            copy.tagIds shouldBe listOf(tag)
            copy.amount shouldBe 59_000.0
            copy.title shouldBe "YouTube"
            copy.accountId shouldBe KitFixtureDomain.accountId("gopay")
            KitFixture.Today.isBefore(copy.startDate) shouldBe true
        }
    }
}
