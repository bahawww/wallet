package com.ivy.main

import com.ivy.base.model.TransactionType
import com.ivy.home.HomeState
import com.ivy.home.OtherCards
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.transaction.DetailData
import com.ivy.transaction.EditTransactionViewState
import com.ivy.transaction.NewEntryData
import com.ivy.transaction.OtherEntry
import com.ivy.transactions.AccountContent
import com.ivy.transactions.BalanceLabel
import com.ivy.transactions.TransactionsState
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.TxUi
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.wallet.domain.data.CustomExchangeRateState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID

/** The states behind the pictures `tablet-*`: the fixtures of the feature modules are not visible here. */
internal object TabletFixture {
    private val December = KitPeriod.Month(YearMonth.of(2026, 12))
    private const val Meal = 28_000.0

    private val accounts: List<AccountUi> = KitFixture.Accounts.map {
        AccountUi(
            id = KitFixtureDomain.accountId(it.id),
            name = it.name,
            currency = KitFixture.Currency,
            color = it.color.toInt(),
            icon = it.icon,
            balance = it.balance.toDouble(),
        )
    }

    private fun days(rows: List<TxUi>): List<DayUi> = rows.toDays { tx ->
        when (tx.type) {
            TransactionType.EXPENSE -> -tx.amount
            TransactionType.INCOME -> tx.amount
            TransactionType.TRANSFER -> null
        }
    }

    private fun rows(): List<TxUi> {
        val byId = KitFixtureDomain.accounts().associateBy { it.id }
        val categories = KitFixtureDomain.categories().associateBy { it.id }
        return KitFixtureDomain.transactions(KitFixture.December)
            .map { it.toUi(byId, categories, KitFixture.Zone) }
    }

    fun home(): HomeState {
        val late = KitFixture.unpaid(late = true).map { bill ->
            BillUi(
                id = KitFixtureDomain.billId(bill),
                ruleId = KitFixtureDomain.billId(bill),
                name = bill.name,
                due = bill.due,
                amount = bill.amount.toDouble(),
                currency = KitFixture.Currency,
                account = KitFixture.account(bill.account).name,
            )
        }.toImmutableList()
        return HomeState(
            period = December,
            startDay = 1,
            isLoading = false,
            hideBalance = false,
            hideTotalBalance = false,
            hideAccountBalances = false,
            isNewApp = false,
            cards = accounts.toImmutableList(),
            others = null as OtherCards?,
            total = KitFixture.Accounts.sumOf { it.balance }.toDouble(),
            hasNoBalance = false,
            spent = 4_260_000.0,
            income = 10_000_000.0,
            budgetLeft = 490_000.0,
            usual = null,
            dueInPeriod = 0.0,
            overdue = late,
            isOverdueExpanded = false,
            upcoming = persistentListOf(),
            nextBill = null,
            history = days(rows()).toImmutableList(),
            hasTransactions = true,
            accountToFill = null,
            canPickSetup = false,
            customerJourneyCard = null,
            accounts = accounts.toImmutableList(),
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    /** The page of BCA behind "Edit akun". */
    fun bca(): TransactionsState {
        val account = accounts.first { it.name == "BCA" }
        val own = rows().filter { it.account == account.name || it.toAccount == account.name }
        return TransactionsState(
            screen = com.ivy.navigation.TransactionsScreen(accountId = account.id),
            period = December,
            startDay = 1,
            isLoading = false,
            account = AccountContent(
                account = account,
                number = account.balance,
                label = BalanceLabel.Balance,
                end = KitFixture.Today,
                converted = null,
                balance = requireNotNull(account.balance),
                income = 10_000_000.0,
                expense = 1_870_000.0,
                countsTransfers = true,
                isBalanceMissing = false,
                isNewApp = false,
                hasNoTransactions = false,
                isCurrent = true,
                transferTo = accounts.first { it.name != account.name }.id,
            ),
            category = null,
            late = persistentListOf(),
            next = persistentListOf(),
            isNextFoldable = false,
            isNextOpen = false,
            history = days(own).toImmutableList(),
            accounts = accounts.toImmutableList(),
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    private val legacy = KitFixtureDomain.legacyAccounts()
    private val goPay: Account = legacy.first { it.id == KitFixtureDomain.accountId("gopay") }

    private fun at(day: Int): Instant = LocalDateTime.of(2026, 12, day, 12, 0).atZone(KitFixture.Zone).toInstant()

    private fun similar(day: Int, amount: Double): OtherEntry =
        OtherEntry(UUID(1, day.toLong()), TransactionType.EXPENSE, amount, KitFixture.Currency, at(day))

    private fun entry(): EditTransactionViewState {
        val categories = KitFixtureDomain.categories()
        val spending = KitFixture.Categories.filter { !it.income }.map { KitFixtureDomain.categoryId(it.id) }
        val balances = KitFixture.Accounts.associate {
            KitFixtureDomain.accountId(it.id) to it.balance.toDouble()
        }
        return EditTransactionViewState(
            isLoading = false,
            transactionType = TransactionType.EXPENSE,
            title = null,
            titleSuggestions = persistentSetOf(),
            currency = KitFixture.Currency,
            baseCurrency = KitFixture.Currency,
            description = null,
            dateTime = null,
            dueDate = null,
            accounts = legacy.toImmutableList(),
            categories = categories.filter { it.id.value in spending }.toImmutableList(),
            account = goPay,
            toAccount = null,
            category = categories.first { it.id.value == KitFixtureDomain.categoryId("makan") },
            amount = Meal,
            fee = null,
            canHaveFee = true,
            hasUnsavedInput = false,
            others = persistentListOf(),
            templates = persistentListOf(),
            customExchangeRateState = CustomExchangeRateState(),
            tags = KitFixtureDomain.tags().toImmutableList(),
            transactionAssociatedTags = persistentListOf(),
            entry = NewEntryData.Empty.copy(balances = balances.toImmutableMap()),
            detail = DetailData.Empty,
        )
    }

    fun newEntry(): EditTransactionViewState = entry()

    fun meal(): EditTransactionViewState = entry().copy(
        title = "Warung Bu Sri",
        dateTime = at(KitFixture.Today.dayOfMonth),
        others = persistentListOf(similar(17, Meal), similar(16, Meal), similar(14, 26_000.0)),
    )
}
