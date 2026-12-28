package com.ivy.reports

import com.ivy.data.model.Transaction
import com.ivy.domain.money.happened
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.time.ZoneId
import java.util.UUID

/** The report of one filter, ready for the page. */
internal class Report(
    val happened: List<Transaction>,
    val upcoming: List<Transaction>,
    val late: List<Transaction>,
    val sums: ReportSums,
    val upcomingSums: ReportSums,
    val lateSums: ReportSums,
    val lines: ImmutableList<ReportLine>,
    val upcomingLines: ImmutableList<ReportLine>,
    val lateLines: ImmutableList<ReportLine>,
    val lateBills: ImmutableList<BillUi>,
)

/** What a report is made of besides the filtered transactions. */
internal class ReportShape(
    /** Of the filter, empty for all of them */
    val accounts: Set<UUID>,
    val countsTransfers: Boolean,
    /** A period that can hold more than one month */
    val severalMonths: Boolean,
    val zone: ZoneId,
)

/** [matching] is all that the filter lets through, also what is planned. */
internal fun ReportData.report(matching: List<Transaction>, shape: ReportShape): Report {
    val happened = matching.filter { it.happened(money.today, money.dayOf) }
        .sortedByDescending { it.time }
    // Planned payments that are not paid yet have their own slips, what is due today is not late
    val (late, upcoming) = matching.filter { !it.settled }
        .sortedBy { it.time }
        .partition { money.dayOf(it.time) < money.today }

    val rules = ReportRules(money, shape.accounts, shape.countsTransfers)
    val sums = rules.sums(happened)
    return Report(
        happened = happened,
        upcoming = upcoming,
        late = late,
        sums = sums,
        upcomingSums = rules.sums(upcoming),
        lateSums = rules.sums(late),
        lines = rules.receipt(happened, names, sums),
        upcomingLines = rules.slip(upcoming, names, shape.severalMonths),
        lateLines = rules.slip(late, names, shape.severalMonths),
        lateBills = late.mapNotNull { billDraft(it.id.value, shape.zone)?.bill }.toImmutableList(),
    )
}

/** Null is a page without a report: there is no account yet. */
internal fun ReportScreenState.with(report: Report?): ReportScreenState = copy(
    total = report?.sums?.total ?: ReportTotal.Nothing,
    income = report?.sums?.income?.toDouble() ?: 0.0,
    expenses = report?.sums?.expenses?.toDouble() ?: 0.0,
    upcomingIncome = report?.upcomingSums?.income?.toDouble() ?: 0.0,
    upcomingExpenses = report?.upcomingSums?.expenses?.toDouble() ?: 0.0,
    overdueIncome = report?.lateSums?.income?.toDouble() ?: 0.0,
    overdueExpenses = report?.lateSums?.expenses?.toDouble() ?: 0.0,
    lines = report?.lines ?: persistentListOf(),
    upcomingLines = report?.upcomingLines ?: persistentListOf(),
    overdueLines = report?.lateLines ?: persistentListOf(),
    overdueBills = report?.lateBills ?: persistentListOf(),
)
