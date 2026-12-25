package com.ivy.home

import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account as LegacyAccount
import com.ivy.legacy.ui.component.partsOfTotal
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The wallet of the mockup, so that a screenshot can be laid next to it. */
internal object HomeFixture {
    val Today: LocalDate = LocalDate.of(2026, 12, 24)
    private val FirstDay = Today.withDayOfMonth(1)

    /** What each day of the month until [Today] costs */
    val MockupDays: Map<LocalDate, Double> = listOf(
        144_000, 46_000, 98_000, 100_000, 171_000, 261_000, 77_000, 145_000, 43_000, 378_000, 89_500, 503_000,
        331_000, 90_100, 409_000, 268_000, 49_000, 136_000, 153_000, 460_500, 32_000, 144_000, 86_400, 45_500
    ).mapIndexed { index, amount -> FirstDay.plusDays(index.toLong()) to amount.toDouble() }.toMap()

    const val MockupAverage = 15_550_000.0 / 3

    private val Bca = account("BCA")
    private val Emergency = account("Dana darurat")
    private val GoPay = account("GoPay")
    private val Cash = account("Tunai")

    private val Food = category("Makan & minum", "restaurant")
    private val Transport = category("Transportasi", "transport")
    private val Shopping = category("Belanja", "shopping")
    private val Fun = category("Hiburan", "atom")
    private val Salary = category("Gaji", "cash")

    fun home(
        accounts: List<Pair<Account, Double>> = listOf(
            Bca to 8_465_500.0,
            Emergency to 2_000_000.0,
            GoPay to 1_284_500.0,
            Cash to 700_000.0
        ),
        spending: Spending = spending(),
        history: ImmutableList<TransactionHistoryItem> = December,
        overdue: ImmutableList<Transaction> = persistentListOf(),
    ): HomeState {
        val parts = partsOfTotal(
            accounts = accounts.map { (account, balance) ->
                AccountData(
                    account = account,
                    balance = balance,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 0.0,
                    monthlyIncome = 0.0
                )
            },
            baseCurrency = "IDR"
        )
        return HomeState(
            isLoading = false,
            hasTransactions = true,
            period = TimePeriod(month = Month.fromMonthValue(12), year = 2026),
            baseData = AppBaseData(
                baseCurrency = "IDR",
                accounts = (accounts.map { it.first } + Emergency).distinct().map { account ->
                    LegacyAccount(id = account.id.value, name = account.name.value, color = 0, currency = "IDR")
                }.toImmutableList(),
                categories = persistentListOf(Food, Transport, Shopping, Fun, Salary)
            ),
            balance = parts.sumOf { it.amount },
            parts = parts,
            hideBalance = false,
            spending = spending,
            history = history,
            overdue = LegacyDueSection(
                trns = overdue,
                expanded = true,
                stats = IncomeExpensePair(
                    income = 0.toBigDecimal(),
                    expense = overdue.sumOf { it.amount }
                )
            ),
            customerJourneyCard = null,
            shouldShowAccountSpecificColorInTransactions = false
        )
    }

    fun emptyHome(): HomeState = home(
        accounts = listOf(Cash to 0.0),
        spending = spending(days = emptyMap(), average = null, planned = 0.0),
        history = persistentListOf()
    ).copy(hasTransactions = false)

    fun sixAccounts(): List<Pair<Account, Double>> = listOf(
        Bca to 8_465_500.0,
        Emergency to 2_000_000.0,
        GoPay to 1_284_500.0,
        Cash to 700_000.0,
        account("Dana") to 215_000.0,
        account("Kartu kredit") to -350_000.0
    )

    fun longAmounts(): HomeState = home(
        accounts = listOf(
            Bca to 128_465_500_250.0,
            account("Tabungan pendidikan anak") to 92_000_000_000.0,
            GoPay to 11_284_500_000.0,
            Cash to -7_700_000_000.0
        ),
        spending = spending(
            days = MockupDays.mapValues { it.value * 10_000 },
            average = MockupAverage * 10_000,
            planned = 0.0
        )
    )

    fun spending(
        days: Map<LocalDate, Double> = MockupDays,
        average: Double? = MockupAverage,
        planned: Double = 500_000.0,
        today: LocalDate = Today,
    ): Spending = spendingOf(
        from = FirstDay,
        to = FirstDay.plusMonths(1).minusDays(1),
        today = today,
        spentPerDay = days,
        average = average,
        planned = planned,
        currency = "IDR"
    )

    val Overdue: ImmutableList<Transaction> = persistentListOf(
        Transaction(
            accountId = Bca.id.value,
            type = TransactionType.EXPENSE,
            amount = 150_000.toBigDecimal(),
            title = "Internet",
            categoryId = Shopping.id.value,
            dueDate = Today.minusDays(2).noon(),
            id = uuid("overdue")
        )
    )

    private val December: ImmutableList<TransactionHistoryItem> = listOf(
        divider(24, expenses = 45_500.0),
        expense(24, "Warung Bu Sri", Food, GoPay, 28_000),
        expense(24, "Gojek", Transport, GoPay, 17_500),
        divider(23, expenses = 86_400.0, income = 10_000_000.0),
        expense(23, "Indomaret", Shopping, Cash, 86_400),
        Transaction(
            accountId = Bca.id.value,
            toAccountId = Emergency.id.value,
            type = TransactionType.TRANSFER,
            amount = 1_750_000.toBigDecimal(),
            title = "Simpan ke Dana darurat",
            dateTime = Today.minusDays(1).noon(),
            id = uuid("saved")
        ),
        Transaction(
            accountId = Bca.id.value,
            type = TransactionType.INCOME,
            amount = 10_000_000.toBigDecimal(),
            title = "Gaji Desember",
            categoryId = Salary.id.value,
            dateTime = Today.minusDays(1).noon(),
            id = uuid("salary")
        ),
        divider(22, expenses = 144_000.0),
        expense(22, "CGV", Fun, Bca, 120_000),
        expense(22, "Kopi Kenangan", Food, GoPay, 24_000),
        divider(20, expenses = 460_500.0),
        expense(20, "Superindo", Shopping, Bca, 312_500),
        expense(20, "Bakmi GM", Food, Bca, 148_000)
    ).toImmutableList()

    private fun divider(day: Int, expenses: Double, income: Double = 0.0) =
        TransactionHistoryDateDivider(date = Today.withDayOfMonth(day), income = income, expenses = expenses)

    private fun expense(day: Int, title: String, category: Category, account: Account, amount: Int) = Transaction(
        accountId = account.id.value,
        type = TransactionType.EXPENSE,
        amount = amount.toBigDecimal(),
        title = title,
        categoryId = category.id.value,
        dateTime = Today.withDayOfMonth(day).noon(),
        id = uuid("$day $title")
    )

    private fun account(name: String) = Account(
        id = AccountId(uuid(name)),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("IDR"),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0
    )

    private fun category(name: String, icon: String) = Category(
        id = CategoryId(uuid(name)),
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = IconAsset.unsafe(icon),
        orderNum = 0.0
    )

    private fun uuid(name: String): UUID = UUID.nameUUIDFromBytes(name.toByteArray())

    private fun LocalDate.noon(): Instant = atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC)

    object Clock : TimeProvider {
        override fun getZoneId(): ZoneId = ZoneOffset.UTC
        override fun utcNow(): Instant = Today.noon()
        override fun localNow(): LocalDateTime = Today.atTime(LocalTime.NOON)
        override fun localDateNow(): LocalDate = Today
        override fun localTimeNow(): LocalTime = LocalTime.NOON
    }
}
