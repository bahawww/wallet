package com.ivy.settings

import com.ivy.base.model.TransactionType
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.home.HomeState
import com.ivy.legacy.ui.kit.toBill
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The Beranda of the miniatures: the story of [KitFixture] as the pictures of Beranda show it. */
internal object SettingsHomeFixture {
    private val zone = KitFixture.Zone
    private val accounts = KitFixtureDomain.accounts().associateBy { it.id }
    private val categories = KitFixtureDomain.categories().associateBy { it.id }

    fun state(startDay: Int): HomeState {
        val isPayday = startDay > 1
        val from = if (isPayday) LocalDate.of(2026, 11, startDay) else KitFixture.dec(1)
        val cards = KitFixture.Accounts.sortedByDescending { it.balance }.map { fx ->
            accounts.values.first { it.id.value == KitFixtureDomain.accountId(fx.id) }
                .toUi(balance = fx.balance.toDouble())
        }.toImmutableList()
        val bills = (KitFixture.unpaid(late = true) + KitFixture.unpaid(late = false))
            .sortedBy { it.due }
            .map { bill ->
                due(bill).toBill(every = null, accounts = accounts, categories = categories, zone = zone)
            }
        // A later row of a day is earlier that day
        val rows = KitFixture.All.mapIndexed { index, tx ->
            tx.copy(time = LocalTime.of(23, 0).minusSeconds(index.toLong()))
        }.filter { it.date in from..KitFixture.Today }
        val history = KitFixtureDomain.transactions(rows)
            .sortedByDescending { it.time }
            .map { it.toUi(accounts, categories, zone) }
            .toDays { row ->
                when (row.type) {
                    TransactionType.INCOME -> row.amount
                    TransactionType.EXPENSE -> -row.amount
                    TransactionType.TRANSFER -> null
                }
            }.toImmutableList()

        return HomeState(
            period = KitPeriod.Month(YearMonth.of(2026, 12)),
            startDay = startDay,
            isLoading = false,
            hideBalance = false,
            hideTotalBalance = false,
            hideAccountBalances = false,
            isNewApp = false,
            cards = cards,
            others = null,
            total = KitFixture.Total.toDouble(),
            hasNoBalance = false,
            spent = if (isPayday) 5_165_000.0 else 4_260_000.0,
            income = 0.0,
            budgetLeft = if (isPayday) -300_000.0 else 490_000.0,
            usual = if (isPayday) null else KitFixture.usualUntil(24).toDouble(),
            dueInPeriod = 0.0,
            overdue = bills.filter { it.due < KitFixture.Today }.toImmutableList(),
            isOverdueExpanded = false,
            upcoming = emptyList<BillUi>().toImmutableList(),
            nextBill = bills.firstOrNull { it.due >= KitFixture.Today },
            history = history,
            hasTransactions = true,
            accountToFill = null,
            canPickSetup = false,
            customerJourneyCard = null,
            accounts = cards,
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    /** A subscription that is not paid yet. */
    private fun due(bill: FxBill): Transaction = Expense(
        id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}".toByteArray())),
        title = NotBlankTrimmedString.unsafe(bill.name),
        description = null,
        category = CategoryId(KitFixtureDomain.categoryId(bill.category)),
        time = bill.due.atStartOfDay(zone).toInstant(),
        settled = false,
        metadata = TransactionMetadata(
            recurringRuleId = KitFixtureDomain.billId(bill),
            paidForDateTime = null,
            loanRecordId = null,
        ),
        tags = emptyList(),
        value = PositiveValue(
            amount = PositiveDouble.unsafe(bill.amount.toDouble()),
            asset = AssetCode.unsafe(KitFixture.Currency),
        ),
        account = AccountId(KitFixtureDomain.accountId(bill.account)),
    )
}
