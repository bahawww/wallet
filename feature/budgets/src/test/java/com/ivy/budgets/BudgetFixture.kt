package com.ivy.budgets

import com.ivy.base.model.TransactionType
import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.model.Expense
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.testing.kit.FxEnvelope
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import java.util.UUID

/** The states behind the pictures of the three budget pages. */
internal object BudgetFixture {
    val categories: ImmutableList<CategoryUi> = KitFixture.Categories.map {
        CategoryUi(
            id = KitFixtureDomain.categoryId(it.id),
            name = it.name,
            icon = it.icon,
            type = if (it.income) TransactionType.INCOME else TransactionType.EXPENSE,
        )
    }.toImmutableList()

    fun id(envelope: FxEnvelope): UUID = UUID.nameUUIDFromBytes(envelope.name.toByteArray())

    fun budget(envelope: FxEnvelope, order: Int = 0): DisplayBudget = DisplayBudget(
        budget = Budget(
            name = envelope.name,
            amount = envelope.limit.toDouble(),
            categoryIdsSerialized = Budget.serialize(
                envelope.categories.map(KitFixtureDomain::categoryId)
            ),
            accountIdsSerialized = null,
            orderId = order.toDouble(),
            period = if (envelope.isWeekly) IntervalType.WEEK else IntervalType.MONTH,
            rolloverSince = if (envelope.carried > 0) 1L else null,
            rolloverBase = 0.0,
            id = id(envelope),
        ),
        spentAmount = envelope.spent.toDouble(),
        limit = (envelope.limit + envelope.carried).toDouble(),
        carried = envelope.carried.toDouble(),
        dates = null,
    )

    private fun group(period: IntervalType, budgets: List<DisplayBudget>): BudgetGroup? {
        if (budgets.isEmpty()) return null
        val (forCategories, forAll) = budgets.partition { !it.isForAll }
        return BudgetGroup(
            period = period,
            range = FromToTimeRange(from = null, to = null),
            budgets = budgets.toImmutableList(),
            total = periodBudget(budgets),
            categoryBudgetsTotal = forCategories.sumOf { it.limit },
            appBudgetMax = forAll.maxOfOrNull { it.limit } ?: 0.0,
        )
    }

    fun list(envelopes: List<FxEnvelope>): BudgetScreenState {
        val budgets = envelopes.mapIndexed { index, envelope -> budget(envelope, index) }
        val (weekly, monthly) = budgets.partition { it.budget.period == IntervalType.WEEK }
        return BudgetScreenState(
            isLoading = false,
            currency = KitFixture.Currency,
            toRupiah = 1.0,
            groups = listOfNotNull(
                group(IntervalType.MONTH, monthly),
                group(IntervalType.WEEK, weekly),
            ).toImmutableList(),
            categories = categories,
            seeds = envelopes.associate { id(it) to it.seed }.toImmutableMap(),
            week = KitFixture.dec(21) to KitFixture.dec(27),
        )
    }

    /** The expenses of December of the categories of the [envelope], all of them without one. */
    private fun days(envelope: FxEnvelope): ImmutableList<DayUi> {
        val accounts = KitFixtureDomain.accounts().associateBy { it.id }
        val byId = KitFixtureDomain.categories().associateBy { it.id }
        val counted = envelope.categories.map(KitFixtureDomain::categoryId).toSet()
        return KitFixtureDomain.transactions()
            .filterIsInstance<Expense>()
            .filter { expense -> counted.isEmpty() || expense.category?.value in counted }
            .sortedByDescending { it.time }
            .map { it.toUi(accounts, byId, KitFixture.Zone) }
            .toDays { -it.amount }
            .toImmutableList()
    }

    fun detail(envelope: FxEnvelope): BudgetDetailsState = BudgetDetailsState(
        isLoading = false,
        isGone = false,
        budget = budget(envelope),
        currency = KitFixture.Currency,
        toRupiah = 1.0,
        seed = envelope.seed,
        perDay = envelope.perDay.toDouble(),
        categories = categories,
        days = days(envelope),
    )

    val new: NewBudgetState = NewBudgetState(
        isLoading = false,
        currency = KitFixture.Currency,
        toRupiah = 1.0,
        categories = categories.expenses(),
        taken = listOf("makan", "belanja", "transport", "hiburan")
            .map(KitFixtureDomain::categoryId)
            .toImmutableSet(),
    )

    val loading: BudgetScreenState = BudgetScreenState(
        isLoading = true,
        currency = KitFixture.Currency,
        toRupiah = 1.0,
        groups = persistentListOf(),
        categories = persistentListOf(),
        seeds = emptyMap<UUID, Int>().toImmutableMap(),
        week = null,
    )
}
