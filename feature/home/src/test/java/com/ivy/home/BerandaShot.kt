package com.ivy.home

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.Account
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFixtureStates
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** The pictures `beranda-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class BerandaShot : KitShot() {

    private fun home(
        picture: String,
        frame: KitFrame,
        state: HomeState,
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
        navigationBar: Int = 18,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.Home),
        open = open,
        fontScale = fontScale,
        navigationBar = navigationBar,
    ) { Screen(state) }

    @Composable
    private fun Screen(state: HomeState) {
        HomeUi(state, onEvent = {})
    }

    @Test
    fun beranda(@TestParameter("L", "D", "K") frame: KitFrame): Unit = home("beranda", frame, HomeFixture.state())

    @Test
    fun mini(): Unit = home("beranda-mini", KitFrame.L, HomeFixture.state(), KitOpen(scroll = 500))

    @Test
    fun hide(): Unit = home("beranda-hide", KitFrame.L, HomeFixture.state().copy(hideBalance = true))

    @Test
    fun hugeFont(): Unit = home("beranda-huruf160", KitFrame.L, HomeFixture.state(), fontScale = 1.6f)

    @Test
    fun threeButtons(): Unit = home("tombol3-beranda", KitFrame.L, HomeFixture.state(), navigationBar = 48)

    @Test
    fun overdueOpen(@TestParameter("L", "D") frame: KitFrame): Unit =
        home("beranda-telat", frame, HomeFixture.state().copy(isOverdueExpanded = true))

    @Test
    fun threeOverdue() {
        val iuran = HomeFixture.bill("Iuran RT")
        val more = listOf(
            HomeFixture.due(
                iuran.copy(name = "Arisan", amount = 200_000, due = LocalDate.of(2026, 12, 18))
            ),
            HomeFixture.due(
                iuran.copy(name = "Les", amount = 150_000, account = "bca", due = LocalDate.of(2026, 12, 21))
            ),
        )
        val state = HomeFixture.state(
            transactions = HomeFixture.history() + HomeFixture.unpaid(late = true) + more,
        )
        home("beranda-telat3", KitFrame.L, state.copy(isOverdueExpanded = true))
    }

    @Test
    fun subscriptions(): Unit = home(
        "beranda-langganan",
        KitFrame.L,
        HomeFixture.state(
            transactions = HomeFixture.history() + HomeFixture.unpaid(late = false),
            tip = CustomerJourneyCardsProvider.WidgetCard,
        ),
    )

    @Test
    fun tips(): Unit = home(
        "beranda-tips",
        KitFrame.L,
        HomeFixture.state(
            transactions = HomeFixture.history(),
            tip = CustomerJourneyCardsProvider.PlannedPaymentCard,
        ),
    )

    @Test
    fun usual(): Unit = home("beranda-biasanya", KitFrame.L, HomeFixture.state(hasBudgets = false))

    @Test
    fun payday(): Unit = home(
        "beranda-gajian",
        KitFrame.L,
        HomeFixture.state(startDay = 25, hasBudgets = false),
    )

    @Test
    fun manyAccounts(@TestParameter("L", "D") frame: KitFrame) {
        val ovo = HomeFixture.extra(KitFixtureStates.Ovo, order = 4)
        val jago = HomeFixture.extra(KitFixtureStates.Jago, order = 5)
        val state = HomeFixture.state(
            accounts = KitFixtureDomain.accounts() + ovo + jago,
            transactions = HomeFixture.history() + HomeFixture.unpaid(late = true) +
                HomeFixture.opening(ovo, 300_000) + HomeFixture.opening(jago, 250_000),
        )
        home("beranda-banyak", frame, state)
    }

    @Test
    fun longName() {
        val long = HomeFixture.extra(KitFixtureStates.LongName, order = 4)
        val state = HomeFixture.state(
            accounts = KitFixtureDomain.accounts() + long,
            transactions = HomeFixture.history() + HomeFixture.unpaid(late = true) +
                HomeFixture.opening(long, 123_456_789),
        )
        home("beranda-panjang", KitFrame.K, state)
    }

    @Test
    fun belowZero() {
        val bca = HomeFixture.account("bca")
        val cash = HomeFixture.account("tunai")
        val state = HomeFixture.state(
            transactions = HomeFixture.history() + HomeFixture.unpaid(late = true) +
                HomeFixture.opening(cash, -500_000 - KitFixture.account("tunai").balance) +
                HomeFixture.opening(bca, -123_456_789_012 - KitFixture.account("bca").balance),
        )
        home("beranda-minus", KitFrame.K, state)
    }

    @Test
    fun october(): Unit = home(
        "beranda-oktober",
        KitFrame.L,
        HomeFixture.state(period = KitPeriod.Month(YearMonth.of(2026, 10))),
    )

    @Test
    fun january() {
        val monthly = listOf("Netflix", "Spotify", "Telkomsel", "Listrik PLN", "IndiHome", "Gaji", "Iuran RT") +
            listOf("YouTube", "ChatGPT", "Gym")
        val next = monthly.map(HomeFixture::bill).map { HomeFixture.due(it, it.due.plusMonths(1)) } +
            HomeFixture.due(HomeFixture.bill("Pajak motor"))
        val state = HomeFixture.state(
            transactions = HomeFixture.history() + HomeFixture.unpaid(late = true) + next,
            period = KitPeriod.Month(YearMonth.of(2027, 1)),
        )
        home("beranda-januari", KitFrame.L, state)
    }

    @Test
    fun nothingThen(): Unit = home(
        "beranda-hampa",
        KitFrame.L,
        HomeFixture.state(period = KitPeriod.Month(YearMonth.of(2025, 4))),
    )

    @Test
    fun newApp(@TestParameter("L", "D", "K") frame: KitFrame) {
        val cash = HomeFixture.account("tunai")
        home("beranda-kosong", frame, fresh(listOf(cash), canPickSetup = true))
    }

    @Test
    fun newAppWithAccounts() {
        val accounts = listOf("bca", "gopay", "tunai").map(HomeFixture::account)
        home("beranda-kosong-isi", KitFrame.L, fresh(accounts))
    }

    @Test
    fun newAppWithoutAccount(): Unit = home("beranda-kosong-nol", KitFrame.L, fresh(emptyList()))

    @Test
    fun firstFill() {
        val bca = HomeFixture.account("bca")
        val cash = HomeFixture.account("tunai")
        val coffee = KitFixture.December.first().copy(
            title = "Kopi",
            category = "makan",
            account = "tunai",
            amount = -20_000,
        )
        val state = HomeFixture.state(
            accounts = listOf(bca, cash),
            transactions = listOf(HomeFixture.opening(cash, 500_000)) + HomeFixture.history(listOf(coffee)),
            unfilled = setOf(bca.id.value),
            isNewApp = true,
            hasBudgets = false,
            canPickSetup = true,
        )
        home("beranda-pertama-isi", KitFrame.L, state)
    }

    private fun fresh(
        accounts: List<Account>,
        canPickSetup: Boolean = false,
    ): HomeState = HomeFixture.state(
        accounts = accounts,
        transactions = emptyList(),
        unfilled = accounts.map { it.id.value }.toSet(),
        isNewApp = true,
        hasBudgets = false,
        canPickSetup = canPickSetup,
    )

    @Test
    fun billSheet() {
        val state = HomeFixture.state()
        val bill = state.overdue.first()
        home(
            "lembar-bayar-telat",
            KitFrame.D,
            state.copy(
                openBill = BillDraft(bill, HomeFixture.accountId("tunai"), time = null, note = null),
            ),
        )
    }

    @Test
    fun loading(@TestParameter("L", "D") frame: KitFrame): Unit =
        home("beranda-muat", frame, HomeFixture.loading())
}
