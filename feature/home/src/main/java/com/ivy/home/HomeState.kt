package com.ivy.home

import androidx.compose.runtime.Immutable
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID

/** The card "Lainnya": what the accounts have that do not stand in the wallet. Null while loading. */
@Immutable
data class OtherCards(val balance: Double?)

/** A due payment in its sheet, with what is changed for this payment only. [time] null = now. */
@Suppress("DataClassTypedIDs") // the id that the kit and the pages have
@Immutable
data class BillDraft(
    val bill: BillUi,
    val accountId: UUID?,
    val time: LocalDateTime?,
    val note: String?,
)

@Immutable
data class HomeState(
    val period: KitPeriod,
    /** "Awal bulan" */
    val startDay: Int,
    /** Only the accounts and the period are known: no number is shown yet. */
    val isLoading: Boolean,
    val hideBalance: Boolean,
    val hideTotalBalance: Boolean,
    val hideAccountBalances: Boolean,
    val isNewApp: Boolean,
    /** What stands in the wallet, front to back. Without a balance: only the name. */
    val cards: ImmutableList<AccountUi>,
    val others: OtherCards?,
    /** At the end of the shown period, or today when that is not over. */
    val total: Double,
    /** A new app without any balance: the big number is the spending. */
    val hasNoBalance: Boolean,
    val spent: Double,
    val income: Double,
    /** Null without a budget. Below zero: over. */
    val budgetLeft: Double?,
    /** "Biasanya": the usual spending until today. */
    val usual: Double?,
    /** What has to be paid in a period that has not started. */
    val dueInPeriod: Double,
    /** Not paid and due before today, the oldest first. */
    val overdue: ImmutableList<BillUi>,
    val isOverdueExpanded: Boolean,
    /** "Berikutnya" of a period that has not started. */
    val upcoming: ImmutableList<BillUi>,
    val nextBill: BillUi?,
    val history: ImmutableList<DayUi>,
    /** False until the first transaction of the user */
    val hasTransactions: Boolean,
    /** The account of the row "Isi saldo". */
    val accountToFill: AccountUi?,
    val canPickSetup: Boolean,
    val customerJourneyCard: CustomerJourneyCardModel?,
    /** All accounts, for the sheet "Akun". */
    val accounts: ImmutableList<AccountUi>,
    val openBill: BillDraft?,
    /** Of PeriodSheet: the year of the first transaction and the spending per month. */
    val firstYear: Int,
    val monthlySpending: ImmutableMap<YearMonth, Double>,
)
