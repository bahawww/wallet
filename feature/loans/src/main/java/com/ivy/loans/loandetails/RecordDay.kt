package com.ivy.loans.loandetails

import com.ivy.loans.loan.data.DisplayLoanRecord
import java.time.Instant
import java.time.LocalDate

/** A row of the list. Without a [record] it is the start of the loan. */
internal data class RecordEntry(val record: DisplayLoanRecord?)

/** The rows of one day, which are one card. */
internal data class RecordDay(val date: LocalDate?, val entries: List<RecordEntry>)

/** The [records] by day, in their order. The start of the loan, on [startDate], is always last. */
internal fun recordDays(
    records: List<DisplayLoanRecord>,
    startDate: LocalDate?,
    dayOf: (Instant) -> LocalDate,
): List<RecordDay> {
    val dated = records.map { dayOf(it.loanRecord.dateTime) to RecordEntry(it) } +
        (startDate to RecordEntry(record = null))
    // The dates of the records are newest first, and the start can fall between them
    return dated.groupBy({ it.first }, { it.second }).map { (date, entries) -> RecordDay(date, entries) }
}
