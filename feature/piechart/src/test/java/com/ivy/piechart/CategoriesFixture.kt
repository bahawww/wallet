@file:Suppress("MagicNumber", "LongParameterList")

package com.ivy.piechart

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.PeriodRules
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.piechart.action.TransferCategoryId
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The amounts of the data of the mockup, as the page reads them. */
internal object CategoriesFixture {
    private val December: YearMonth = YearMonth.of(2026, 12)

    /** What a picture adds to the data: an expense of 20 December from BCA in a new category. */
    class Extra(val id: String, val name: String, val icon: String, val amount: Long)

    fun nine(sedekah: String = "Sedekah"): List<Extra> = listOf(
        Extra("kos", "Kos", "kit_cat_house", 1_200_000),
        Extra("pulsa", "Pulsa", "kit_cat_device_mobile", 150_000),
        Extra("kopi", "Kopi", "kit_cat_kopi", 210_000),
        Extra("sedekah", sedekah, "kit_cat_hand_heart", 50_000),
    )

    val Icons = KitFixture.Categories.filterNot { it.income }.map { it.icon }.toImmutableList()

    fun state(
        type: TransactionType = TransactionType.EXPENSE,
        period: TimePeriod = month(December),
        account: String? = null,
        filter: InsightFilter = InsightFilter(),
        selected: String? = null,
        extras: List<Extra> = emptyList(),
        startDay: Int = 1,
    ): CategoriesPageState = CategoriesPageState(
        type = type,
        period = period,
        startDay = startDay,
        accountName = account?.let { KitFixture.account(it).name },
        data = data(type, daysOf(period, startDay), account, filter, extras, PeriodRules(startDay)),
        isFailed = false,
        selectedKey = selected,
        hasPeriod = true,
        dentIcons = Icons,
        coinsDropped = true,
        firstYear = 2025,
        monthlySpending = persistentMapOf(),
    )

    fun month(month: YearMonth): TimePeriod =
        TimePeriod(month = Month(month.monthValue, month.month.name), year = month.year)

    /** Days of December. */
    fun days(from: Int, to: Int): TimePeriod = TimePeriod(
        fromToRange = FromToTimeRange(
            from = KitFixture.dec(from).atStartOfDay(KitFixture.Zone).toInstant(),
            to = KitFixture.dec(to).atTime(LocalTime.MAX).atZone(KitFixture.Zone).toInstant(),
        )
    )

    private fun daysOf(period: TimePeriod, startDay: Int): DayRange {
        val month: Month? = period.month
        val range = period.fromToRange
        return if (month != null) {
            PeriodRules(startDay).range(YearMonth.of(period.year!!, month.monthValue))
        } else {
            DayRange(dayOf(range!!.from!!), dayOf(range.to!!))
        }
    }

    private fun dayOf(time: Instant): LocalDate = time.atZone(KitFixture.Zone).toLocalDate()

    private fun data(
        type: TransactionType,
        days: DayRange,
        account: String?,
        filter: InsightFilter,
        extras: List<Extra>,
        rules: PeriodRules,
    ): CategoriesData {
        val accounts = account?.let { listOf(KitFixtureDomain.accountId(it)) } ?: filter.accounts.toList()
        val month = rules.monthOf(days.from)
        val isMonth = days == rules.range(month)
        val earlier = rules.comparison(month, KitFixture.Today)
            ?.takeIf { isMonth && amounts(it, account = null, extras).any() }
        val shown = DayRange(days.from, minOf(days.to, KitFixture.Today))

        fun totals(of: TransactionType, range: DayRange) =
            totals(of, range, account, accounts.toSet(), extras).shownWith(filter.categories, order(extras))
        fun income(range: DayRange) =
            if (account == null) totals(TransactionType.INCOME, range) else CategoryTotals.Nothing

        val chart = totals(type, shown)
        return CategoriesData(
            chart = chart.toChart(),
            lines = chart.lines(earlier?.let { totals(type, it) }),
            income = income(shown).lines(earlier?.let { income(it) }),
            filter = filter,
            accountIds = accounts.toImmutableList(),
            hasTransactions = true,
        )
    }

    private fun amounts(days: DayRange, account: String?, extras: List<Extra>): List<FxTx> {
        val added = extras.mapIndexed { index, extra ->
            FxTx(
                id = 9_000 + index,
                date = KitFixture.dec(20),
                time = LocalTime.NOON,
                title = extra.name,
                category = extra.id,
                account = "bca",
                amount = -extra.amount,
                to = null,
            )
        }
        return (KitFixture.All + added).filter {
            it.date in days && (account == null || it.account == account || it.to == account)
        }
    }

    private fun totals(
        type: TransactionType,
        days: DayRange,
        account: String?,
        accounts: Set<UUID>,
        extras: List<Extra>,
    ): CategoryTotals {
        val isIncome = type == TransactionType.INCOME
        val all = amounts(days, account, extras)
        val own = all.filter {
            !it.isTransfer && (it.amount > 0) == isIncome &&
                (accounts.isEmpty() || KitFixtureDomain.accountId(it.account) in accounts)
        }
        val categories = categories(extras)
        val amounts = own.groupBy { it.category }.map { (id, list) ->
            CategoryAmount(
                category = categories.getValue(id),
                amount = list.sumOf { kotlin.math.abs(it.amount) }.toDouble(),
            )
        } + listOfNotNull(account?.let { transfers(isIncome, all, it) })
        val sorted = amounts.sortedByDescending { it.amount }.toImmutableList()
        return CategoryTotals(total = sorted.sumOf { it.amount }, categories = sorted)
    }

    private fun transfers(isIncome: Boolean, all: List<FxTx>, account: String): CategoryAmount? {
        val moved = all.filter { it.isTransfer && (if (isIncome) it.to else it.account) == account }
        return moved.takeIf { it.isNotEmpty() }?.let {
            CategoryAmount(
                category = category(TransferCategoryId, "Transfer", "transfer", 0),
                amount = it.sumOf { tx -> tx.amount }.toDouble(),
                associatedTransactions = KitFixtureDomain.legacyTransactions(it),
                isCategoryUnspecified = true,
            )
        }
    }

    private fun categories(extras: List<Extra>): Map<String, Category> =
        KitFixture.Categories.map { it.id }.zip(KitFixtureDomain.categories()).toMap() +
            extras.mapIndexed { index, extra ->
                val id = CategoryId(KitFixtureDomain.categoryId(extra.id))
                extra.id to category(id, extra.name, extra.icon, 6 + index)
            }

    private fun order(extras: List<Extra>): Map<UUID, Int> =
        categories(extras).values.withIndex().associate { it.value.id.value to it.index }

    private fun category(id: CategoryId, name: String, icon: String, order: Int): Category = Category(
        id = id,
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = IconAsset.unsafe(icon),
        orderNum = order.toDouble(),
    )
}
