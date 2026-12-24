package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.ivy.base.Toaster
import com.ivy.base.legacy.SharedPrefs
import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.db.dao.write.WriteBudgetDao
import com.ivy.data.model.Category
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.deprecated.logic.BudgetCreator
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@Stable
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val sharedPrefs: SharedPrefs,
    private val budgetWriter: WriteBudgetDao,
    private val budgetCreator: BudgetCreator,
    private val ivyContext: com.ivy.legacy.IvyWalletCtx,
    private val categoryRepository: CategoryRepository,
    private val currentBudgetsAct: CurrentBudgetsAct,
    private val toaster: Toaster,
) : ComposeViewModel<BudgetScreenState, BudgetScreenEvent>() {

    private val baseCurrency = mutableStateOf("")
    private val timeRange = mutableStateOf<FromToTimeRange?>(null)
    private val groups = mutableStateOf<ImmutableList<BudgetGroup>>(persistentListOf())
    private val categories = mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private val accounts = mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private val reorderModalVisible = mutableStateOf(false)
    private val budgetModalData = mutableStateOf<BudgetModalData?>(null)

    @Composable
    override fun uiState(): BudgetScreenState {
        LaunchedEffect(Unit) {
            start()
        }

        return BudgetScreenState(
            baseCurrency = getBaseCurrency(),
            categories = getCategories(),
            accounts = getAccounts(),
            groups = getGroups(),
            timeRange = getTimeRange(),
            reorderModalVisible = getReorderModalVisible(),
            budgetModalData = getBudgetModalData()
        )
    }

    @Composable
    private fun getBaseCurrency(): String {
        return baseCurrency.value
    }

    @Composable
    private fun getTimeRange(): FromToTimeRange? {
        return timeRange.value
    }

    @Composable
    private fun getCategories(): ImmutableList<Category> {
        return categories.value
    }

    @Composable
    private fun getAccounts(): ImmutableList<Account> {
        return accounts.value
    }

    @Composable
    private fun getGroups(): ImmutableList<BudgetGroup> {
        return groups.value
    }

    @Composable
    private fun getReorderModalVisible(): Boolean {
        return reorderModalVisible.value
    }

    @Composable
    private fun getBudgetModalData(): BudgetModalData? {
        return budgetModalData.value
    }

    override fun onEvent(event: BudgetScreenEvent) {
        when (event) {
            is BudgetScreenEvent.OnCreateBudget -> change {
                budgetCreator.createBudget(event.budgetData)
            }

            is BudgetScreenEvent.OnEditBudget -> change {
                budgetCreator.editBudget(event.budget, event.rollover)
            }

            is BudgetScreenEvent.OnDeleteBudget -> change {
                budgetCreator.deleteBudget(event.budget)
            }

            is BudgetScreenEvent.OnReorder -> change {
                reorder(event.newOrder)
            }

            is BudgetScreenEvent.OnReorderModalVisible -> {
                reorderModalVisible.value = event.visible
            }

            is BudgetScreenEvent.OnBudgetModalData -> {
                budgetModalData.value = event.budgetModalData
            }
        }
    }

    private fun start() {
        viewModelScope.launch {
            categories.value = categoryRepository.findAll().toImmutableList()
            // Other screens read the start day from memory
            ivyContext.initStartDayOfMonthInMemory(sharedPrefs = sharedPrefs)
            val current = currentBudgetsAct()
            val newGroups = ioThread { budgetGroups(current) }

            groups.value = newGroups
            accounts.value = current.accounts
            baseCurrency.value = current.baseCurrency
            timeRange.value = newGroups.singleOrNull()?.range ?: current.month
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun change(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                start()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Cannot change the budgets")
                toaster.show(R.string.budget_change_failed)
            }
        }
    }

    private suspend fun reorder(newOrder: List<DisplayBudget>) {
        ioThread {
            newOrder.forEachIndexed { index, item ->
                budgetWriter.save(
                    item.budget.toEntity().copy(
                        orderId = index.toDouble(),
                        isSynced = false
                    )
                )
            }
        }
    }
}
