package com.ivy.planned.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.Category
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.utils.ioThread
import com.ivy.legacy.utils.ivyMaxTime
import com.ivy.legacy.utils.ivyMinTime
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.launch

@Stable
@HiltViewModel
class PlannedPaymentsViewModel @Inject constructor(
    private val settingsDao: SettingsDao,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val categoriesRepository: CategoryRepository,
    private val accountsAct: AccountsAct,
    private val transactionDao: TransactionDao
) : ComposeViewModel<PlannedPaymentsScreenState, PlannedPaymentsScreenEvent>() {

    private var isLoading by mutableStateOf(true)
    private var nextDueDates by mutableStateOf<ImmutableMap<UUID, Instant>>(persistentMapOf())
    private var currency by mutableStateOf("")
    private var categories by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private var oneTimePlannedPayment by
        mutableStateOf<ImmutableList<PlannedPaymentRule>>(persistentListOf())
    private var recurringPlannedPayment by
        mutableStateOf<ImmutableList<PlannedPaymentRule>>(persistentListOf())
    private var oneTimeIncome by mutableDoubleStateOf(0.0)
    private var oneTimeExpenses by mutableDoubleStateOf(0.0)
    private var recurringIncome by mutableDoubleStateOf(0.0)
    private var recurringExpenses by mutableDoubleStateOf(0.0)
    private var isOneTimePaymentsExpanded by mutableStateOf(true)
    private var isRecurringPaymentsExpanded by mutableStateOf(true)

    @Composable
    override fun uiState(): PlannedPaymentsScreenState {
        LaunchedEffect(Unit) {
            start()
        }

        return PlannedPaymentsScreenState(
            isLoading = isLoading,
            currency = getCurrency(),
            categories = getCategories(),
            accounts = getAccounts(),
            oneTimeIncome = getOneTimeIncome(),
            oneTimeExpenses = getOneTimeExpenses(),
            recurringExpenses = getRecurringExpenses(),
            recurringIncome = getRecurringIncome(),
            recurringPlannedPayment = getRecurringPlannedPayment(),
            oneTimePlannedPayment = getOneTimePlannedPayment(),
            isOneTimePaymentsExpanded = getOneTimePaymentsExpanded(),
            isRecurringPaymentsExpanded = getRecurringPaymentsExpanded(),
            nextDueDates = nextDueDates
        )
    }

    @Composable
    private fun getCurrency(): String {
        return currency
    }

    @Composable
    private fun getCategories(): ImmutableList<Category> {
        return categories
    }

    @Composable
    private fun getAccounts(): ImmutableList<Account> {
        return accounts
    }

    @Composable
    private fun getOneTimePlannedPayment(): ImmutableList<PlannedPaymentRule> {
        return oneTimePlannedPayment
    }

    @Composable
    private fun getRecurringPlannedPayment(): ImmutableList<PlannedPaymentRule> {
        return recurringPlannedPayment
    }

    @Composable
    private fun getOneTimeExpenses(): Double {
        return oneTimeExpenses
    }

    @Composable
    private fun getOneTimeIncome(): Double {
        return oneTimeIncome
    }

    @Composable
    private fun getRecurringExpenses(): Double {
        return recurringExpenses
    }

    @Composable
    private fun getRecurringIncome(): Double {
        return recurringIncome
    }

    @Composable
    private fun getRecurringPaymentsExpanded(): Boolean {
        return isRecurringPaymentsExpanded
    }

    @Composable
    private fun getOneTimePaymentsExpanded(): Boolean {
        return isOneTimePaymentsExpanded
    }

    override fun onEvent(event: PlannedPaymentsScreenEvent) {
        when (event) {
            is PlannedPaymentsScreenEvent.OnOneTimePaymentsExpanded -> {
                isOneTimePaymentsExpanded = event.isExpanded
            }
            is PlannedPaymentsScreenEvent.OnRecurringPaymentsExpanded -> {
                isRecurringPaymentsExpanded = event.isExpanded
            }
        }
    }

    private fun start() {
        viewModelScope.launch {
            val settings = ioThread { settingsDao.findFirst() }
            currency = settings.currency

            categories = categoriesRepository.findAll().toImmutableList()
            accounts = accountsAct(Unit)

            nextDueDates = ioThread { findNextDueDates() }

            oneTimePlannedPayment =
                ioThread { plannedPaymentsLogic.oneTime() }.byNextDueDate()
            oneTimeIncome = ioThread { plannedPaymentsLogic.oneTimeIncome() }
            oneTimeExpenses = ioThread { plannedPaymentsLogic.oneTimeExpenses() }

            recurringPlannedPayment =
                ioThread { plannedPaymentsLogic.recurring() }.byNextDueDate()
            recurringIncome = ioThread { plannedPaymentsLogic.recurringIncome() }
            recurringExpenses = ioThread { plannedPaymentsLogic.recurringExpenses() }
            isLoading = false
        }
    }

    // A paid transaction has no due date and the query sorts by it, so the first one is the next one
    private suspend fun findNextDueDates(): ImmutableMap<UUID, Instant> =
        transactionDao.findAllDueToBetween(startDate = ivyMinTime(), endDate = ivyMaxTime())
            .distinctBy { it.recurringRuleId }
            .mapNotNull { transaction ->
                val ruleId = transaction.recurringRuleId ?: return@mapNotNull null
                transaction.dueDate?.let { ruleId to it }
            }
            .toMap()
            .toImmutableMap()

    private fun List<PlannedPaymentRule>.byNextDueDate(): ImmutableList<PlannedPaymentRule> =
        sortedWith(compareBy(nullsLast()) { nextDueDates[it.id] }).toImmutableList()
}
