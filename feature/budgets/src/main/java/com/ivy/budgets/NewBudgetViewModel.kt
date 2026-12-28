package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import com.ivy.base.model.TransactionType
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.wallet.domain.deprecated.logic.model.CreateBudgetData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import java.util.UUID
import javax.inject.Inject

@Immutable
data class NewBudgetState(
    val isLoading: Boolean,
    val currency: String,
    val toRupiah: Double,
    /** The categories for expenses, in the order of the user. */
    val categories: ImmutableList<CategoryUi>,
    /** The categories that have a budget. */
    val taken: ImmutableSet<UUID>,
)

sealed interface NewBudgetEvent {
    data class OnSave(
        val data: CreateBudgetData,
        val onFailed: (retry: () -> Unit) -> Unit,
        val onDone: () -> Unit,
    ) : NewBudgetEvent
}

/** The categories that a budget can count. */
internal fun List<CategoryUi>.expenses(): ImmutableList<CategoryUi> =
    filter { it.type == TransactionType.EXPENSE }.toImmutableList()

@Stable
@HiltViewModel
class NewBudgetViewModel @Inject constructor(
    private val store: BudgetStore,
    private val categoryRepository: CategoryRepository,
    private val categoryTypes: CategoryTypesUseCase,
) : ComposeViewModel<NewBudgetState, NewBudgetEvent>() {

    private val categories = mutableStateOf<ImmutableList<CategoryUi>?>(null)
    private val toRupiah = mutableDoubleStateOf(1.0)

    @Composable
    override fun uiState(): NewBudgetState {
        LaunchedEffect(Unit) {
            // Also after a new category was made
            val types = categoryTypes()
            categories.value = categoryRepository.findAll()
                .map { it.toUi(types[it.id] ?: TransactionType.EXPENSE) }
                .expenses()
        }
        val current by store.current.collectAsState()
        LaunchedEffect(current) {
            current?.let { toRupiah.doubleValue = store.rupiahRate(it.baseCurrency) }
        }
        return NewBudgetState(
            isLoading = current == null || categories.value == null,
            currency = current?.baseCurrency.orEmpty(),
            toRupiah = toRupiah.doubleValue,
            categories = categories.value ?: persistentListOf(),
            taken = current?.budgets.orEmpty()
                .flatMap { it.budget.parseCategoryIds() }
                .toImmutableSet(),
        )
    }

    override fun onEvent(event: NewBudgetEvent) {
        when (event) {
            is NewBudgetEvent.OnSave -> store.create(event.data, event.onFailed, event.onDone)
        }
    }
}
