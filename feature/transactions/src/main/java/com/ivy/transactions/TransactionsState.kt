package com.ivy.transactions

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID

/** One account or one category, its [screen] says which. */
@Immutable
data class TransactionsState(
    val screen: TransactionsScreen,
    val period: KitPeriod,
    val startDay: Int,
    val isLoading: Boolean,
    /** Null on the page of a category. */
    val account: AccountContent?,
    /** Null on the page of an account. */
    val category: CategoryContent?,
    val late: ImmutableList<BillUi>,
    val next: ImmutableList<BillUi>,
    val isNextFoldable: Boolean,
    val isNextOpen: Boolean,
    val history: ImmutableList<DayUi>,
    /** For the sheet of a bill. */
    val accounts: ImmutableList<AccountUi>,
    /** The bill of the open sheet, null = closed. */
    val openBill: BillDraft?,
    val firstYear: Int,
    val monthlySpending: ImmutableMap<YearMonth, Double>,
)

/** What the label above the big number of an account says. */
enum class BalanceLabel {
    /** The balance is not said yet: the number is what the account spent. */
    Spending,
    EndOfMonth,
    EndOfDay,

    /** The number in the currency of the app. */
    Foreign,

    /** The account is not part of the total. */
    Outside,

    /** The period did not start yet. */
    Today,
    Balance,
}

@Immutable
data class AccountContent(
    val account: AccountUi,
    /** Null while loading and the balance is not known. */
    val number: Double?,
    val label: BalanceLabel,
    /** The last day of the period. */
    val end: LocalDate,
    /** [number] in the currency of the app, only for another currency with a rate. */
    val converted: Double?,
    /** What the account has now, the period changes nothing here. */
    val balance: Double,
    val income: Double,
    val expense: Double,
    /** Without them the rows of transfers are no part of the totals. */
    val countsTransfers: Boolean,
    val isBalanceMissing: Boolean,
    val isNewApp: Boolean,
    /** In no period at all. */
    val hasNoTransactions: Boolean,
    /** Today is in the period. */
    val isCurrent: Boolean,
    /** The account "Transfer" starts with on the other side, null when this is the only one. */
    val transferTo: UUID?,
)

enum class CategoryKind {
    Normal,
    Unspecified,
    Transfer,
}

@Immutable
data class CategoryContent(
    val kind: CategoryKind,
    /** Null unless [CategoryKind.Normal]. */
    val name: String?,
    val icon: String?,
    val type: TransactionType,
    /** Null while loading. */
    val total: Double?,
    val income: Double,
    val expense: Double,
)

/** The sheet of one bill: what "Catat bayar" will save. */
@Suppress("DataClassTypedIDs") // the id that the kit and the pages have
@Immutable
data class BillDraft(
    val bill: BillUi,
    val accountId: UUID?,
    /** Null = now. */
    val time: LocalDateTime?,
    val note: String?,
)
