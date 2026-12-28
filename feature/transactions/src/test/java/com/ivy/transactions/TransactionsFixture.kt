package com.ivy.transactions

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.openingTransaction
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.FxCycle
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.math.MathContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The pages of the pictures, calculated by the code of the screen from the story of [KitFixture]. */
internal object TransactionsFixture {
    val December: KitPeriod = month(2026, 12)

    private const val DollarRate = 16_700

    private val Rupiah = AssetCode.unsafe(KitFixture.Currency)
    private val Dollar = AssetCode.unsafe("USD")
    private const val Purple = 0xFF6350E0.toInt()

    fun month(year: Int, month: Int): KitPeriod = KitPeriod.Month(YearMonth.of(year, month))

    fun accountId(id: String): UUID = KitFixtureDomain.accountId(id)

    fun categoryId(id: String): UUID = KitFixtureDomain.categoryId(id)

    fun account(id: String): Account =
        KitFixtureDomain.accounts().first { it.id.value == accountId(id) }

    /** The same order as on the screen: a later row of a day is earlier that day. */
    fun history(rows: List<FxTx> = KitFixture.All): List<Transaction> = KitFixtureDomain.transactions(
        rows.mapIndexed { index, tx -> tx.copy(time = LocalTime.of(23, 0).minusSeconds(index.toLong())) }
    )

    /** A row on top of the story, the last one of its day. */
    fun row(day: Int, title: String, category: String, account: String, amount: Long): FxTx = FxTx(
        id = 9_000 + day,
        date = KitFixture.dec(day),
        time = LocalTime.NOON,
        title = title,
        category = category,
        account = account,
        amount = amount,
        to = null,
    )

    /** A subscription that is not paid yet. */
    fun due(bill: FxBill, date: LocalDate = bill.due): Transaction {
        val id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}".toByteArray()))
        val value = PositiveValue(PositiveDouble.unsafe(bill.amount.toDouble()), Rupiah)
        val account = AccountId(accountId(bill.account))
        val category = CategoryId(categoryId(bill.category))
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

    fun unpaid(): List<Transaction> =
        (KitFixture.unpaid(late = true) + KitFixture.unpaid(late = false)).map { due(it) }

    /** The dollar account of `satu-akun-usd`: not part of the total. */
    val Jenius = Account(
        id = AccountId(accountId("jenius")),
        name = NotBlankTrimmedString.unsafe("Jenius USD"),
        asset = Dollar,
        color = ColorInt(Purple),
        icon = IconAsset.unsafe("bank"),
        includeInBalance = false,
        orderNum = 9.0,
    )

    fun jeniusRows(): List<Transaction> = listOf(
        requireNotNull(
            openingTransaction(
                account = Jenius,
                amount = BigDecimal("1200.5"),
                title = NotBlankTrimmedString.unsafe("Saldo awal"),
                time = instant(LocalDate.of(2025, 9, 1)),
            )
        ),
        Expense(
            id = TransactionId(UUID(1L, 1L)),
            title = NotBlankTrimmedString.unsafe("Google One"),
            description = null,
            category = CategoryId(categoryId("tagihan")),
            time = instant(KitFixture.dec(23)),
            settled = true,
            metadata = NoMetadata,
            tags = emptyList(),
            value = PositiveValue(PositiveDouble.unsafe(2.99), Dollar),
            account = Jenius.id,
        ),
        Income(
            id = TransactionId(UUID(1L, 2L)),
            title = NotBlankTrimmedString.unsafe("Freelance"),
            description = null,
            category = CategoryId(categoryId("gaji")),
            time = instant(KitFixture.dec(22)),
            settled = true,
            metadata = NoMetadata,
            tags = emptyList(),
            value = PositiveValue(PositiveDouble.unsafe(150.0), Dollar),
            account = Jenius.id,
        ),
    )

    /** The category of `satu-kategori-kosong`. */
    val Kucing = Category(
        id = CategoryId(categoryId("kucing")),
        name = NotBlankTrimmedString.unsafe("Kucing"),
        color = ColorInt(Purple),
        icon = IconAsset.unsafe("kit_cat_cat"),
        orderNum = 9.0,
    )

    private val NoMetadata: TransactionMetadata
        get() = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null)

    private fun instant(date: LocalDate): Instant =
        date.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant()

    fun data(
        accounts: List<Account> = KitFixtureDomain.accounts(),
        transactions: List<Transaction> = history() + unpaid(),
        categories: List<Category> = KitFixtureDomain.categories(),
        unfilled: Set<UUID> = emptySet(),
        countsTransfers: Boolean = true,
    ): PageData = PageData(
        accounts = accounts,
        categories = categories,
        categoryTypes = KitFixture.Categories.associate {
            CategoryId(categoryId(it.id)) to
                if (it.income) TransactionType.INCOME else TransactionType.EXPENSE
        },
        transactions = transactions,
        money = MoneyContext(
            today = KitFixture.Today,
            base = Rupiah,
            decimals = 0,
            knownCategories = categories.map { it.id.value }.toSet(),
            dayOf = { it.atZone(KitFixture.Zone).toLocalDate() },
            toBase = { value ->
                val amount = value.amount.value.toBigDecimal()
                if (value.asset == Rupiah) {
                    amount
                } else {
                    amount.multiply(DollarRate.toBigDecimal(), MathContext.DECIMAL64)
                }
            },
        ),
        zone = KitFixture.Zone,
        intervals = KitFixture.Bills.associate { bill ->
            KitFixtureDomain.billId(bill) to when (bill.cycle) {
                FxCycle.Once -> null
                FxCycle.Month -> KitInterval(1, KitUnit.Month)
                FxCycle.Year -> KitInterval(1, KitUnit.Year)
            }
        },
        unfilled = unfilled,
        countsTransfers = countsTransfers,
    )

    fun accountScreen(id: String): TransactionsScreen = TransactionsScreen(accountId = accountId(id))

    fun categoryScreen(id: String): TransactionsScreen = TransactionsScreen(categoryId = categoryId(id))

    /** What the viewModel makes of [screen] after it read [data]. */
    fun state(
        screen: TransactionsScreen,
        data: PageData = data(),
        period: KitPeriod = December,
    ): TransactionsState {
        val page = requireNotNull(data.page(screen, period, startDay = 1))
        return TransactionsState(
            screen = screen,
            period = period,
            startDay = 1,
            isLoading = false,
            account = page.account,
            category = page.category,
            late = page.late,
            next = page.next,
            isNextFoldable = page.isNextFoldable,
            isNextOpen = false,
            history = page.history,
            accounts = data.accounts.map { it.toUi() }.toImmutableList(),
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    /** The page before anything is read: no numbers yet. */
    fun loading(screen: TransactionsScreen): TransactionsState {
        val state = state(screen)
        return state.copy(
            isLoading = true,
            account = state.account?.copy(number = null),
            category = state.category?.copy(total = null, income = 0.0, expense = 0.0),
            late = persistentListOf(),
            next = persistentListOf(),
            history = persistentListOf(),
        )
    }
}
