package com.ivy.reports

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.model.FileJob
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID

/** How many rows a receipt shows before "Lihat lagi", and how many more each tap adds. */
internal const val RowsPerPage = 120

/** The bill that the sheet shows, with the changes for this payment only. */
@Immutable
@Suppress("DataClassTypedIDs") // the id that the kit and the pages have
data class BillDraft(
    val bill: BillUi,
    val accountId: UUID?,
    val time: LocalDateTime?,
    val note: String?,
)

@Suppress("DataClassDefaultValues")
data class ReportScreenState(
    val baseCurrency: String = "",
    val total: ReportTotal = ReportTotal.Nothing,
    val income: Double = 0.0,
    val expenses: Double = 0.0,
    val upcomingIncome: Double = 0.0,
    val upcomingExpenses: Double = 0.0,
    val overdueIncome: Double = 0.0,
    val overdueExpenses: Double = 0.0,
    val upcomingTransactions: ImmutableList<com.ivy.base.legacy.Transaction> = persistentListOf(),
    val overdueTransactions: ImmutableList<com.ivy.base.legacy.Transaction> = persistentListOf(),
    val categories: ImmutableList<Category> = persistentListOf(),
    val accounts: ImmutableList<Account> = persistentListOf(),
    val upcomingExpanded: Boolean = false,
    val overdueExpanded: Boolean = false,
    /** Null until the first report */
    val filter: ReportFilter? = null,
    /** False before the user records the first one */
    val hasTransactions: Boolean = true,
    /** Only until the first report */
    val loading: Boolean = false,
    val failed: Boolean = false,
    val transactions: ImmutableList<com.ivy.base.legacy.Transaction> = persistentListOf(),
    val filterSheetVisible: Boolean = false,
    /** What the filter sheet edits. The report follows when the user applies it */
    val draft: ReportFilter? = null,
    /** How many transactions that happened the draft lets through */
    val matches: Int = 0,
    /** And how many that are only planned */
    val matchesPlanned: Int = 0,
    val period: KitPeriod = KitPeriod.All,
    /** "Awal bulan" */
    val startDay: Int = 1,
    /** The receipt, all of it. */
    val lines: ImmutableList<ReportLine> = persistentListOf(),
    val upcomingLines: ImmutableList<ReportLine> = persistentListOf(),
    val overdueLines: ImmutableList<ReportLine> = persistentListOf(),
    /** The late payments, for "Skip semua" */
    val overdueBills: ImmutableList<BillUi> = persistentListOf(),
    val shownRows: Int = RowsPerPage,
    /** A new number for each receipt of another filter or period: the printer puts it out. */
    val receipt: Int = 0,
    val choices: FilterChoices = FilterChoices(emptyList(), emptyList()),
    /** The id of "Unspecified" among [categories] */
    val unspecified: UUID? = null,
    val export: FileJob? = null,
    val openBill: BillDraft? = null,
    /** Of PeriodSheet */
    val firstYear: Int = 0,
    val spending: ImmutableMap<YearMonth, Double> = persistentMapOf(),
)
