package com.ivy.home

import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.isOpening
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.openingTransaction
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.FxCycle
import com.ivy.ui.testing.kit.FxExtraAccount
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The states of the pictures, calculated by the code of the screen from the story of [KitFixture]. */
internal object HomeFixture {
    val December: KitPeriod = KitPeriod.Month(YearMonth.of(2026, 12))

    /** The same order as on the screen: a later row of a day is earlier that day. */
    fun inScreenOrder(rows: List<FxTx>): List<FxTx> =
        rows.mapIndexed { index, tx -> tx.copy(time = LocalTime.of(23, 0).minusSeconds(index.toLong())) }

    fun history(rows: List<FxTx> = KitFixture.All): List<Transaction> =
        KitFixtureDomain.transactions(inScreenOrder(rows))

    fun accountId(id: String): UUID = KitFixtureDomain.accountId(id)

    fun account(id: String): Account =
        KitFixtureDomain.accounts().first { it.id.value == accountId(id) }

    fun extra(of: FxExtraAccount, order: Int): Account = Account(
        id = AccountId(accountId(of.name)),
        name = NotBlankTrimmedString.unsafe(of.name),
        asset = AssetCode.unsafe(of.currency),
        color = ColorInt(of.color.toInt()),
        icon = IconAsset.unsafe(of.icon),
        includeInBalance = true,
        orderNum = order.toDouble(),
    )

    fun opening(account: Account, amount: Long): Transaction = requireNotNull(
        openingTransaction(
            account = account,
            amount = amount.toBigDecimal(),
            title = NotBlankTrimmedString.unsafe("Saldo awal"),
            time = instant(LocalDate.of(2025, 9, 1)),
        )
    )

    /** A subscription that is not paid yet. */
    fun due(bill: FxBill, date: LocalDate = bill.due): Transaction {
        val id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}".toByteArray()))
        val value = value(bill.amount)
        val account = AccountId(accountId(bill.account))
        val category = CategoryId(KitFixtureDomain.categoryId(bill.category))
        val metadata = TransactionMetadata(
            recurringRuleId = KitFixtureDomain.billId(bill),
            paidForDateTime = null,
            loanRecordId = null,
        )
        val title = NotBlankTrimmedString.unsafe(bill.name)
        return if (bill.income) {
            Income(
                id = id, title = title, description = null, category = category, time = instant(date),
                settled = false, metadata = metadata, tags = emptyList(), value = value, account = account,
            )
        } else {
            Expense(
                id = id, title = title, description = null, category = category, time = instant(date),
                settled = false, metadata = metadata, tags = emptyList(), value = value, account = account,
            )
        }
    }

    fun unpaid(late: Boolean): List<Transaction> = KitFixture.unpaid(late).map { due(it) }

    fun bill(name: String): FxBill = KitFixture.Bills.first { it.name == name }

    private fun value(amount: Long): PositiveValue = PositiveValue(
        PositiveDouble.unsafe(amount.toDouble()),
        AssetCode.unsafe(KitFixture.Currency),
    )

    private fun instant(date: LocalDate): Instant =
        date.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant()

    fun data(accounts: List<Account>, transactions: List<Transaction>): HomeData = HomeData(
        accounts = accounts,
        categories = KitFixtureDomain.categories(),
        transactions = transactions,
        money = MoneyContext(
            today = KitFixture.Today,
            base = AssetCode.unsafe(KitFixture.Currency),
            decimals = 0,
            knownCategories = KitFixtureDomain.categories().map { it.id.value }.toSet(),
            dayOf = { it.atZone(KitFixture.Zone).toLocalDate() },
            toBase = { value -> value.amount.value.toBigDecimal() },
        ),
        zone = KitFixture.Zone,
        intervals = KitFixture.Bills.associate { bill ->
            KitFixtureDomain.billId(bill) to when (bill.cycle) {
                FxCycle.Once -> null
                FxCycle.Month -> KitInterval(1, KitUnit.Month)
                FxCycle.Year -> KitInterval(1, KitUnit.Year)
            }
        },
    )

    fun state(
        accounts: List<Account> = KitFixtureDomain.accounts(),
        transactions: List<Transaction> = history() + unpaid(late = true) + unpaid(late = false),
        period: KitPeriod = December,
        startDay: Int = 1,
        unfilled: Set<UUID> = emptySet(),
        isNewApp: Boolean = false,
        hasBudgets: Boolean = true,
        canPickSetup: Boolean = false,
        tip: CustomerJourneyCardModel? = null,
    ): HomeState {
        val data = data(accounts, transactions)
        val numbers = data.numbers(period, startDay)
        val order = AccountOrder(mockk<SharedPrefs>(relaxed = true))
        val wallet = data.wallet(order, unfilled, isNewApp, numbers.days.to, balances = true)
        val isCurrent = period == December && startDay == 1
        val recorded = transactions.count { it.settled && !it.id.isOpening }
        val next = transactions.filter { !it.settled && data.money.dayOf(it.time) >= KitFixture.Today }
            .minByOrNull { it.time }
        return HomeState(
            period = period,
            startDay = startDay,
            isLoading = false,
            hideBalance = false,
            hideTotalBalance = false,
            hideAccountBalances = false,
            isNewApp = isNewApp,
            cards = wallet.cards,
            others = wallet.others,
            total = wallet.total,
            hasNoBalance = wallet.hasNoBalance,
            spent = numbers.spent,
            income = numbers.income,
            budgetLeft = KitFixture.Budgets.sumOf { KitFixture.left(it) }.toDouble()
                .takeIf { hasBudgets && isCurrent },
            usual = numbers.usual,
            dueInPeriod = numbers.dueInPeriod,
            overdue = numbers.overdue,
            isOverdueExpanded = false,
            upcoming = numbers.upcoming,
            nextBill = next?.let(data::bill),
            history = numbers.history,
            hasTransactions = recorded > 0,
            accountToFill = wallet.accountToFill,
            canPickSetup = canPickSetup,
            customerJourneyCard = tip,
            accounts = wallet.accounts,
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    fun loading(): HomeState {
        val state = state()
        return state.copy(
            isLoading = true,
            cards = data(KitFixtureDomain.accounts(), emptyList())
                .wallet(
                    order = AccountOrder(mockk<SharedPrefs>(relaxed = true)),
                    unfilled = emptySet(),
                    isNewApp = false,
                    end = KitFixture.Today,
                    balances = false,
                ).cards,
            history = persistentListOf(),
            overdue = persistentListOf(),
        )
    }
}
