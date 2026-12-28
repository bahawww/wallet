package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.model.CategoryUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** The notes of an envelope lie the same way on every visit. */
internal fun noteSeed(id: UUID): Int = id.hashCode() and SeedMask

private const val SeedMask = 63

@Stable
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val store: BudgetStore,
    private val sharedPrefs: SharedPrefs,
    private val ivyContext: IvyWalletCtx,
    private val categoryRepository: CategoryRepository,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<BudgetScreenState, BudgetScreenEvent>() {

    val notes: NoteMemory get() = store.notes

    private val categories = mutableStateOf<ImmutableList<CategoryUi>>(persistentListOf())
    private val toRupiah = mutableDoubleStateOf(1.0)

    @Composable
    override fun uiState(): BudgetScreenState {
        LaunchedEffect(Unit) {
            start()
        }
        val current by store.current.collectAsState()
        LaunchedEffect(current) {
            current?.let { toRupiah.doubleValue = store.rupiahRate(it.baseCurrency) }
        }
        return remember(current, categories.value, toRupiah.doubleValue) { stateOf(current) }
    }

    private fun stateOf(current: CurrentBudgets?): BudgetScreenState = BudgetScreenState(
        isLoading = current == null,
        currency = current?.baseCurrency.orEmpty(),
        toRupiah = toRupiah.doubleValue,
        groups = current?.let(::budgetGroups) ?: persistentListOf(),
        categories = categories.value,
        seeds = current?.budgets.orEmpty()
            .associate { it.budget.id to noteSeed(it.budget.id) }
            .toImmutableMap(),
        week = current?.week?.let {
            with(timeConverter) { it.from().toLocalDate() to it.to().toLocalDate() }
        },
    )

    override fun onEvent(event: BudgetScreenEvent) {
        when (event) {
            is BudgetScreenEvent.OnReorder -> store.reorder(event.newOrder, event.onFailed)
        }
    }

    private fun start() {
        viewModelScope.launch {
            categories.value = categoryRepository.findAll()
                .map { it.toUi(TransactionType.EXPENSE) }
                .toImmutableList()
            // Other screens read the start day from memory
            ivyContext.initStartDayOfMonthInMemory(sharedPrefs = sharedPrefs)
        }
    }
}
