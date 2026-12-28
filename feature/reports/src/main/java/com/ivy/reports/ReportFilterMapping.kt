package com.ivy.reports

import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Category
import com.ivy.data.model.TagId
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.TransactionFilter
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.kit.toKit
import com.ivy.ui.kit.model.KitPeriod
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * A draft ([toDraft], all selected = empty) as the filter that the rules and the sheet of 3.0 know.
 * [unspecified] = the id of "Unspecified" among the categories, which is "without a category" there.
 */
internal fun ReportFilter.toTransactionFilter(range: DayRange?, unspecified: UUID?): TransactionFilter =
    TransactionFilter(
        range = range,
        types = trnTypes.toCollection(LinkedHashSet()),
        categories = categories.mapTo(LinkedHashSet()) { category ->
            category.id.value.takeIf { it != unspecified }
        },
        accounts = accounts.mapTo(LinkedHashSet()) { it.id },
        minAmount = minAmount?.toBigDecimal(),
        maxAmount = maxAmount?.toBigDecimal(),
        words = includeKeywords,
        withoutWords = excludeKeywords,
        tags = includedTags.mapTo(LinkedHashSet()) { it.value },
        withoutTags = excludedTags.mapTo(LinkedHashSet()) { it.value },
    )

/** The way back: this draft with what [filter] says, in the order in which it was chosen. */
internal fun ReportFilter.with(
    filter: TransactionFilter,
    allAccounts: List<Account>,
    allCategories: List<Category>,
    unspecified: UUID?,
): ReportFilter = copy(
    trnTypes = filter.types.toList(),
    categories = filter.categories.mapNotNull { id ->
        allCategories.find { it.id.value == (id ?: unspecified) }
    },
    accounts = filter.accounts.mapNotNull { id -> allAccounts.find { it.id == id } },
    minAmount = filter.minAmount?.toDouble(),
    maxAmount = filter.maxAmount?.toDouble(),
    includeKeywords = filter.words,
    excludeKeywords = filter.withoutWords,
    includedTags = filter.tags.map(::TagId),
    excludedTags = filter.withoutTags.map(::TagId),
)

/** The days of a period. "Semua" ends tomorrow, as in 2.0: what is planned after that stays out. */
internal fun TimePeriod.dayRange(
    startDay: Int,
    timeConverter: TimeConverter,
    timeProvider: TimeProvider,
): DayRange {
    val kit = toKit(startDay)
    if (kit is KitPeriod.Month) return PeriodRules(startDay).range(kit.name)
    val range = fromToRange ?: toRange(startDay, timeConverter, timeProvider)
    return with(timeConverter) {
        DayRange(range.from?.toLocalDate() ?: LocalDate.MIN, range.to?.toLocalDate() ?: LocalDate.MAX)
    }
}

/** Whether a period can hold rows of several months, so a row has to say which one. */
internal fun hasSeveralMonths(period: KitPeriod, range: DayRange?): Boolean =
    period !is KitPeriod.Month && (range == null || YearMonth.from(range.from) != YearMonth.from(range.to))
