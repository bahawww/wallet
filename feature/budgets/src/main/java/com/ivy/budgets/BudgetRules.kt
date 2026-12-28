package com.ivy.budgets

import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.legacy.datamodel.Budget
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

/** The longest name of a budget. */
internal const val NameMax = 24

private const val Rupiah = "IDR"
private const val RupiahStep = 100
private const val Loose = 4
private const val MostNames = 2

internal val DisplayBudget.isForAll: Boolean
    get() = budget.parseCategoryIds().isEmpty()

internal val DisplayBudget.left: Double
    get() = (limit.toBigDecimal() - spentAmount.toBigDecimal()).toDouble()

/** "Semua pengeluaran" first, the others in the order of the user. */
internal fun gridOrder(budgets: List<DisplayBudget>): List<DisplayBudget> =
    budgets.sortedWith(compareBy({ !it.isForAll }, { it.budget.orderId }))

internal enum class EnvelopeWidth { Big, Middle, Column }

/** The rows of one grid (layar/budget.md, "Ukuran amplop"). */
internal fun gridRows(count: Int, hasAll: Boolean, hasOtherGroup: Boolean): List<List<EnvelopeWidth>> {
    fun columns(of: Int) = List(of) { EnvelopeWidth.Column }.chunked(2)
    val alone = listOf(EnvelopeWidth.Middle)
    return when {
        count == 0 -> emptyList()
        count == 1 -> listOf(if (hasOtherGroup) alone else listOf(EnvelopeWidth.Big))
        hasAll -> listOf(listOf(EnvelopeWidth.Big)) + columns(count - 1)
        count == 2 -> if (hasOtherGroup) columns(count) else listOf(alone, alone)
        count % 2 == 1 -> listOf(alone) + columns(count - 1)
        else -> columns(count)
    }
}

/** Four of a kind stand further apart. */
internal fun isLooseGrid(count: Int, hasAll: Boolean): Boolean = count == Loose && !hasAll

/**
 * [all] budgets in their order, with the ones of [newOrder] in that order, in the places they had.
 * Each gets its place in the list as order.
 */
internal fun reordered(all: List<Budget>, newOrder: List<UUID>): List<Budget> {
    val byId = all.associateBy { it.id }
    val next = newOrder.mapNotNull(byId::get).iterator()
    val moved = newOrder.toSet()
    return all
        .map { if (it.id in moved && next.hasNext()) next.next() else it }
        .mapIndexed { index, budget -> budget.copy(orderId = index.toDouble(), isSynced = false) }
}

/** The name of a budget without one of its own. [many] is "%1$s +%2$d". */
internal fun autoName(categories: List<String>, forAll: String, many: String): String = when {
    categories.isEmpty() -> forAll
    categories.size <= MostNames -> categories.joinToString().take(NameMax).trim()
    else -> many.format(categories.first(), categories.size - 1).take(NameMax)
}

/** Rounded down to hundreds of rupiah, or to the smallest unit of another currency. */
internal fun perDay(left: Double, daysLeft: Long, currency: String, decimals: Int): Double {
    val step = if (currency == Rupiah) {
        BigDecimal(RupiahStep)
    } else {
        BigDecimal.ONE.movePointLeft(decimals)
    }
    val steps = left.toBigDecimal()
        .divide(step * BigDecimal(daysLeft.coerceAtLeast(1)), 0, RoundingMode.FLOOR)
    return (steps.max(BigDecimal.ZERO) * step).toDouble()
}

/** The rows of "Hitungan". [limit] is without what is [carried]. [split] 0 = no row. */
internal data class Calculation(
    val limit: Double,
    val carried: Double,
    val split: Double,
    val spent: Double,
    val left: Double,
)

private fun List<Double>.total(): Double = sumOf { it.toBigDecimal() }.toDouble()

internal fun calculationOf(budget: DisplayBudget): Calculation = Calculation(
    limit = budget.budget.amount,
    carried = budget.carried,
    split = 0.0,
    spent = budget.spentAmount,
    left = budget.left,
)

/** Of the big number: the largest budget for everything, without one all of the group. */
internal fun calculationOf(group: BudgetGroup): Calculation {
    val forAll = group.budgets.filter { it.isForAll }.maxByOrNull { it.limit }
    val counted = forAll?.let(::listOf) ?: group.budgets
    val others = group.budgets.filterNot { it.isForAll }
    return Calculation(
        limit = counted.map { it.limit - it.carried }.total(),
        carried = counted.map { it.carried }.total(),
        split = if (forAll == null) 0.0 else others.map { it.limit }.total(),
        spent = group.total.spent,
        left = (group.total.limit.toBigDecimal() - group.total.spent.toBigDecimal()).toDouble(),
    )
}
