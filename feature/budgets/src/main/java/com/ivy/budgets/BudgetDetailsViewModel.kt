package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.ivy.data.model.IntervalType
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Expense
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.counts
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.wallet.domain.action.transaction.HistoryTrnsAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject

@Stable
@HiltViewModel
@Suppress("LongParameterList")
class BudgetDetailsViewModel @Inject constructor(
    private val store: BudgetStore,
    private val historyTrnsAct: HistoryTrnsAct,
    private val moneyContext: MoneyContextUseCase,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val categoryTypes: CategoryTypesUseCase,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<BudgetDetailsState, BudgetDetailsEvent>() {

    val notes: NoteMemory get() = store.notes

    private val budgetId = mutableStateOf<UUID?>(null)
    private val categories = mutableStateOf<ImmutableList<CategoryUi>>(persistentListOf())
    private val days = mutableStateOf<ImmutableList<DayUi>?>(null)
    private val toRupiah = mutableDoubleStateOf(1.0)
    private var categoriesJob: Job? = null
    private var historyJob: Job? = null

    fun start(id: UUID) {
        budgetId.value = id
    }

    @Composable
    override fun uiState(): BudgetDetailsState {
        LaunchedEffect(Unit) { refreshCategories() }
        val current by store.current.collectAsState()
        val id = budgetId.value
        LaunchedEffect(current, id) {
            val all = current ?: return@LaunchedEffect
            refreshHistory(all, id)
        }
        return stateOf(current, id)
    }

    private fun refreshCategories() {
        categoriesJob?.cancel()
        categoriesJob = viewModelScope.launch {
            // Also after a new category was made
            val types = categoryTypes()
            categories.value = categoryRepository.findAll()
                .map { it.toUi(types[it.id] ?: TransactionType.EXPENSE) }
                .toImmutableList()
        }
    }

    private fun refreshHistory(all: CurrentBudgets, id: UUID?) {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            toRupiah.doubleValue = store.rupiahRate(all.baseCurrency)
            all.budgets.find { it.budget.id == id }?.let { days.value = history(it) }
        }
    }

    private fun stateOf(current: CurrentBudgets?, id: UUID?): BudgetDetailsState {
        val spent = current?.budgets?.find { it.budget.id == id }
        val budget = current?.let(::budgetGroups)
            ?.flatMap { it.budgets }
            ?.find { it.budget.id == id }
        val currency = current?.baseCurrency.orEmpty()
        return BudgetDetailsState(
            isLoading = current == null,
            isGone = current != null && id != null && budget == null,
            budget = budget,
            currency = currency,
            toRupiah = toRupiah.doubleValue,
            seed = id?.let(::noteSeed) ?: 0,
            perDay = if (spent == null || budget == null) {
                0.0
            } else {
                perDay(budget.left, daysLeft(spent), currency, currencyDecimals(currency))
            },
            categories = categories.value,
            days = days.value,
        )
    }

    /** Until the last day of the period, today counted. */
    private fun daysLeft(spent: BudgetSpent): Long {
        val last = with(timeConverter) { spent.range.to().toLocalDate() }
        return ChronoUnit.DAYS.between(timeProvider.localDateNow(), last) + 1
    }

    /** The expenses that the budget counts, the same as what is spent of it. */
    private suspend fun history(spent: BudgetSpent): ImmutableList<DayUi> {
        val money = moneyContext()
        val accounts = accountRepository.findAll().associateBy { it.id }
        val byId = categoryRepository.findAll().associateBy { it.id }
        val rows = historyTrnsAct(spent.range.toCloseTimeRange())
            .filterIsInstance<Expense>()
            .filter { spent.budget.counts(it) }
            .sortedByDescending { it.time }
        val values = rows.associate { it.id.value to money.toBase(it.value)?.negate()?.toDouble() }
        val zone = timeProvider.getZoneId()
        return rows.map { it.toUi(accounts, byId, zone) }
            .toDays { values[it.id] }
            .toImmutableList()
    }

    override fun onEvent(event: BudgetDetailsEvent) {
        when (event) {
            is BudgetDetailsEvent.OnChange ->
                store.edit(event.budget, event.rollover, event.onFailed)

            is BudgetDetailsEvent.OnDelete ->
                store.delete(event.budget, event.onFailed, event.onDone)

            is BudgetDetailsEvent.OnRestore -> store.restore(event.budget, event.onFailed)
        }
    }
}

/** A period of a budget is never anything else than a week or a month. */
internal val IntervalType.isWeek: Boolean get() = this == IntervalType.WEEK
