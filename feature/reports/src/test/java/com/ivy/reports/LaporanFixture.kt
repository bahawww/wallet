package com.ivy.reports

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Tag
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.matching
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.tidied
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.FxCycle
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The data of docs/wallet-3/gambar: KitFixture, and what Laporan adds to it. */
internal object LaporanFixture {
    private val Rupiah = AssetCode.unsafe(KitFixture.Currency)
    private val Dollar = AssetCode.unsafe("USD")
    private val DollarRate = BigDecimal(16_700)
    val December: YearMonth = YearMonth.of(2026, 12)

    /** "USD 1,05", which is Rp17.500 */
    const val GojekDollars = 1.047904191616766

    private val Unspecified = Category(
        id = CategoryId(UUID(1L, 1L)),
        name = NotBlankTrimmedString.unsafe("-"),
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
    )

    val Money = MoneyContext(
        today = KitFixture.Today,
        base = Rupiah,
        decimals = 0,
        knownCategories = KitFixtureDomain.categories().map { it.id.value }.toSet(),
        dayOf = { it.atZone(KitFixture.Zone).toLocalDate() },
        toBase = {
            val amount = it.amount.value.toBigDecimal()
            if (it.asset == Rupiah) amount else (amount * DollarRate).setScale(0, RoundingMode.HALF_UP)
        },
    )

    /** Telat and Berikutnya of December. */
    fun planned(): List<Transaction> =
        (KitFixture.unpaid(late = true) + KitFixture.unpaid(late = false)).map { planned(it, it.due) }

    /** The same bills a month later, and the one that is due then. */
    fun january(): List<Transaction> = KitFixture.Bills
        .filter { it.cycle == FxCycle.Month }
        .map { planned(it, it.due.plusMonths(1)) } +
        KitFixture.Bills.filter { it.due.year == 2027 }.map { planned(it, it.due) }

    fun planned(bill: FxBill, due: LocalDate): Transaction {
        val id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}".toByteArray()))
        val time = due.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant()
        val value = value(bill.amount.toDouble(), Rupiah)
        val metadata = TransactionMetadata(
            recurringRuleId = KitFixtureDomain.billId(bill),
            paidForDateTime = null,
            loanRecordId = null,
        )
        val account = AccountId(KitFixtureDomain.accountId(bill.account))
        val category = CategoryId(KitFixtureDomain.categoryId(bill.category))
        val title = NotBlankTrimmedString.unsafe(bill.name)
        return if (bill.income) {
            Income(id, title, null, category, time, false, metadata, emptyList(), value, account)
        } else {
            Expense(id, title, null, category, time, false, metadata, emptyList(), value, account)
        }
    }

    fun value(amount: Double, asset: AssetCode): PositiveValue =
        PositiveValue(PositiveDouble.unsafe(amount), asset)

    fun dollars(amount: Double): PositiveValue = value(amount, Dollar)

    /** The pictures have their own order within a day, so the times are made to give it. */
    fun history(from: List<FxTx> = KitFixture.December): List<Transaction> =
        KitFixtureDomain.transactions(from).mapIndexed { index, transaction ->
            val time = from[index].date.atTime(LocalTime.NOON).minusSeconds(index.toLong())
                .atZone(KitFixture.Zone).toInstant()
            when (transaction) {
                is Expense -> transaction.copy(time = time)
                is Income -> transaction.copy(time = time)
                is Transfer -> transaction.copy(time = time)
            }
        }

    fun data(transactions: List<Transaction>): ReportData {
        val categories = KitFixtureDomain.categories()
        val accounts = KitFixtureDomain.accounts()
        val tags: List<Tag> = KitFixtureDomain.tags()
        return ReportData(
            money = Money,
            transactions = transactions,
            accounts = KitFixtureDomain.legacyAccounts().toImmutableList(),
            domainAccounts = accounts,
            choices = FilterChoices(
                categories = categories.mapIndexed { index, category ->
                    val income = KitFixture.Categories[index].income
                    category.toUi(if (income) TransactionType.INCOME else TransactionType.EXPENSE)
                },
                accounts = accounts.map { it.toUi() },
                tags = tags.map { it.toUi(0) },
            ),
            names = ReportNames(
                categories = categories.associate { it.id.value to it.name.value },
                tags = tags.associate { it.id.value to it.name.value },
            ),
            categoriesById = categories.associateBy { it.id },
            intervals = KitFixtureDomain.rules().associate {
                it.id to kitInterval(it.intervalN, it.intervalType, it.oneTime)
            },
        )
    }

    /** The page as the ViewModel makes it, with the slips closed. */
    fun state(
        transactions: List<Transaction> = history() + planned(),
        period: KitPeriod = KitPeriod.Month(December),
        change: (ReportFilter) -> ReportFilter = { it },
    ): ReportScreenState {
        val data = data(transactions)
        val categories = (KitFixtureDomain.categories() + Unspecified).toImmutableList()
        val unspecified = Unspecified.id.value
        val filter = change(
            ReportFilter.emptyFilter(Rupiah.code).copy(
                trnTypes = TransactionType.entries,
                accounts = data.accounts,
                categories = categories,
            )
        )
        // "Semua" ends tomorrow
        val range = (period as? KitPeriod.Month)?.let { PeriodRules(1).range(it.name) }
            ?: DayRange(LocalDate.MIN, KitFixture.Today.plusDays(1))
        val criteria = filter.toDraft(data.accounts, categories)
            .toTransactionFilter(range, unspecified)
            .tidied(data.choices)
        val matching = data.transactions.matching(
            filter = criteria,
            knownCategories = Money.knownCategories,
            dayOf = Money.dayOf,
            toBase = Money.toBase,
            decimals = Money.decimals,
        )
        val shape = ReportShape(
            accounts = criteria.accounts,
            countsTransfers = filter.countsTransfers,
            severalMonths = hasSeveralMonths(period, criteria.range),
            zone = KitFixture.Zone,
        )
        val state = ReportScreenState(
            baseCurrency = Rupiah.code,
            categories = categories,
            accounts = data.accounts,
            choices = data.choices,
            filter = filter,
            period = period,
            unspecified = unspecified,
            hasTransactions = transactions.isNotEmpty(),
        ).with(data.report(matching, shape))
        // Without a receipt the slips are open
        return state.copy(upcomingExpanded = state.lines.isEmpty(), overdueExpanded = state.lines.isEmpty())
    }
}
