package com.ivy.categories

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.Entry
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.entries
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.domain.features.Features
import com.ivy.legacy.IvyWalletCtx
import com.ivy.wallet.domain.data.SortOrder
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.days
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryTypes: CategoryTypesUseCase,
    private val sortedCategories: SortedCategoriesAct,
    private val moneyContext: MoneyContextUseCase,
    private val monthlySpending: MonthlySpendingUseCase,
    private val ivyContext: IvyWalletCtx,
    private val sharedPrefs: SharedPrefs,
    private val memory: CategoriesMemory,
    private val dataObserver: DataObserver,
    private val features: Features,
) : ComposeViewModel<CategoriesScreenState, CategoriesScreenEvent>() {

    private var state by mutableStateOf(
        CategoriesScreenState(
            isLoading = true,
            type = memory.type,
            period = ivyContext.selectedPeriod.toKit(ivyContext.startDayOfMonth),
            startDay = ivyContext.startDayOfMonth,
            baseCurrency = "",
            total = 0.0,
            used = persistentListOf(),
            unused = persistentListOf(),
            own = persistentListOf(),
            sortOrder = SortOrder.DEFAULT,
            isCompact = false,
            isSearchOn = false,
            query = "",
            firstYear = 0,
            spending = persistentMapOf(),
        )
    )
    private var loading: Job? = null

    @Composable
    override fun uiState(): CategoriesScreenState {
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange || event is DataWriteEvent.CategoryChange) {
                    load()
                }
            }
        }
        return state.copy(
            isCompact = features.compactCategoriesMode.asEnabledState(),
            isSearchOn = features.showCategorySearchBar.asEnabledState(),
        )
    }

    override fun onEvent(event: CategoriesScreenEvent) {
        when (event) {
            CategoriesScreenEvent.Start -> start()
            is CategoriesScreenEvent.SetType -> {
                memory.show(event.type)
                load()
            }

            is CategoriesScreenEvent.SetQuery -> state = state.copy(query = event.query)
            is CategoriesScreenEvent.SetSortOrder -> {
                storeSortOrder(event.sortOrder)
                load()
            }

            is CategoriesScreenEvent.Reorder -> reorder(event.ids)
            is CategoriesScreenEvent.SetPeriod -> select(event.period)
            is CategoriesScreenEvent.LoadSpending -> loadSpending(event.year)
        }
    }

    private fun start() {
        if (memory.takeSaved()) state = state.copy(query = "")
        load()
    }

    private fun select(period: KitPeriod) {
        ivyContext.updateSelectedPeriodInMemory(period.toTimePeriod(state.startDay))
        load()
    }

    private fun storeSortOrder(sortOrder: SortOrder) {
        sharedPrefs.putInt(SharedPrefs.CATEGORY_SORT_ORDER, sortOrder.orderNum)
    }

    /** Only the last call counts. */
    private fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val type = memory.type
            if (state.isLoading || state.type != type) showNames(type)
            state = withContext(Dispatchers.Default) { loaded(type) }
        }
    }

    /** Before the amounts are there, the names of the type stand in one grid. */
    private suspend fun showNames(type: TransactionType) {
        val categories = withContext(Dispatchers.Default) {
            val types = categoryTypes()
            categoryRepository.findAll()
                .filter { types[it.id] == type }
                .sortedBy { it.orderNum }
                .map { CategoryData(it, expenses = 0.0, income = 0.0) }
                .toImmutableList()
        }
        state = state.copy(
            isLoading = true,
            type = type,
            used = categories,
            unused = persistentListOf(),
            own = categories,
        )
    }

    private suspend fun loaded(type: TransactionType): CategoriesScreenState {
        val context = moneyContext()
        val startDay = ivyContext.startDayOfMonth
        val all = entries(context)
        val period = ivyContext.selectedPeriod.toKit(startDay)
        val range = period.days(startDay, context.today, all.minOfOrNull { it.day })
        val entries = all.filter { it.day in range }
        val byCategory = entries.groupBy { it.category }
        val types = categoryTypes()

        fun data(category: Category): CategoryData {
            val (income, expenses) = byCategory[category.id.value].orEmpty().partition { it.isIncome }
            return CategoryData(category, expenses = expenses.total(), income = income.total())
        }

        val sorted = sortedCategories(type).map(::data)
        val (used, unused) = sorted.partition { it.expenses != 0.0 || it.income != 0.0 }
        val isIncome = type == TransactionType.INCOME
        return state.copy(
            isLoading = false,
            type = type,
            period = period,
            startDay = startDay,
            baseCurrency = context.base.code,
            // Also what has no category counts for its direction
            total = entries.filter { entry ->
                entry.isIncome == isIncome &&
                    entry.category.let { it == null || types[CategoryId(it)] == type }
            }.total(),
            used = used.toImmutableList(),
            unused = unused.toImmutableList(),
            own = sorted.sortedBy { it.category.orderNum }.toImmutableList(),
            sortOrder = SortOrder.from(
                sharedPrefs.getInt(SharedPrefs.CATEGORY_SORT_ORDER, SortOrder.DEFAULT.orderNum)
            ),
            firstYear = state.firstYear.takeIf { it > 0 } ?: context.today.year,
        )
    }

    private suspend fun entries(context: MoneyContext): List<Entry> =
        transactionRepository.findAll().entries(
            today = context.today,
            knownCategories = context.knownCategories,
            dayOf = context.dayOf,
            toBase = context.toBase,
        )

    private fun List<Entry>.total(): Double = fold(BigDecimal.ZERO) { sum, entry -> sum + entry.amount }.toDouble()

    /** The order numbers of all categories are written again: the dragged type first, the other one as it was. */
    private fun reorder(ids: List<CategoryId>) {
        loading?.cancel()
        viewModelScope.launch {
            withContext(Dispatchers.Default) {
                val all = categoryRepository.findAll().sortedBy { it.orderNum }
                val byId = all.associateBy { it.id }
                val moved = ids.mapNotNull(byId::get)
                val ordered = (moved + all.filter { it.id !in ids })
                    .mapIndexed { index, category -> category.copy(orderNum = index.toDouble()) }
                storeSortOrder(SortOrder.DEFAULT)
                categoryRepository.saveMany(ordered)
            }
            load()
        }
    }

    private fun loadSpending(year: Int) {
        viewModelScope.launch {
            val spending = withContext(Dispatchers.Default) { monthlySpending(year) }
            state = state.copy(
                firstYear = spending.firstYear,
                spending = (state.spending + spending.months).toImmutableMap(),
            )
        }
    }
}
