package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.repository.AccountRepository
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import com.ivy.data.model.Account as DomainAccount

@Stable
@HiltViewModel
class SavingsGoalsViewModel @Inject constructor(
    private val goalDao: SavingsGoalDao,
    private val goalWriter: WriteSavingsGoalDao,
    private val accountRepository: AccountRepository,
    private val calcAccBalanceAct: CalcAccBalanceAct,
    private val shouldHideBalanceAct: ShouldHideBalanceAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val accountCreator: AccountCreator,
    private val timeProvider: TimeProvider,
    private val dataObserver: DataObserver,
) : ComposeViewModel<SavingsGoalsState, SavingsGoalsEvent>() {
    private var goals by mutableStateOf<ImmutableList<SavingsGoalItem>?>(null)
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private var hideBalance by mutableStateOf(false)
    private var editing by mutableStateOf<SavingsGoalEdit?>(null)
    private var baseCurrency by mutableStateOf("")
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.AccountChange) load()
            }
        }
    }

    @Composable
    override fun uiState(): SavingsGoalsState {
        LaunchedEffect(Unit) {
            load()
        }
        DisposableEffect(Unit) {
            // This viewModel outlives the screen: a later visit must not start with old
            // balances, or show them after "hide balance" was turned on
            onDispose {
                loadJob?.cancel()
                goals = null
            }
        }

        return SavingsGoalsState(
            goals = goals,
            accounts = accounts,
            hideBalance = hideBalance,
            editing = editing,
            baseCurrency = baseCurrency,
        )
    }

    override fun onEvent(event: SavingsGoalsEvent) {
        when (event) {
            is SavingsGoalsEvent.Edit -> editing = SavingsGoalEdit(event.goal)
            SavingsGoalsEvent.Dismiss -> editing = null
            is SavingsGoalsEvent.Save -> save(event.previousAccountId, event.goal)
            is SavingsGoalsEvent.Delete -> delete(event.accountId)
            is SavingsGoalsEvent.CreateAccount -> createAccount(event.data)
        }
    }

    private fun save(previousAccountId: UUID?, goal: SavingsGoalEntity) {
        viewModelScope.launch {
            // The new one first: a crash in between leaves two goals and never none
            goalWriter.save(goal)
            if (previousAccountId != null && previousAccountId != goal.accountId) {
                goalWriter.deleteByAccountId(previousAccountId)
            }
            load()
        }
    }

    private fun delete(accountId: UUID) {
        viewModelScope.launch {
            goalWriter.deleteByAccountId(accountId)
            load()
        }
    }

    private fun createAccount(data: CreateAccountData) {
        viewModelScope.launch {
            accountCreator.createAccount(data) { load() }
        }
    }

    private fun load() {
        // A slower earlier load must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val domainAccounts = accountRepository.findAll()
            val items = withContext(Dispatchers.Default) { items(domainAccounts) }
            hideBalance = shouldHideBalanceAct(Unit)
            baseCurrency = baseCurrencyAct(Unit)
            accounts = domainAccounts.map { it.toStripAccount() }.toImmutableList()
            goals = items
        }
    }

    private suspend fun items(accounts: List<DomainAccount>): ImmutableList<SavingsGoalItem> {
        val byId = accounts.associateBy { it.id.value }
        val today = timeProvider.localDateNow()
        return goalDao.findAll().mapNotNull { goal ->
            byId[goal.accountId]?.let { item(goal, it, today) }
        }.toImmutableList()
    }

    private suspend fun item(
        goal: SavingsGoalEntity,
        account: DomainAccount,
        today: LocalDate,
    ): SavingsGoalItem {
        val saved = calcAccBalanceAct(CalcAccBalanceAct.Input(account = account)).balance
        val deadline = goal.deadlineEpochDay?.let(LocalDate::ofEpochDay)
        return SavingsGoalItem(
            accountId = goal.accountId,
            name = goal.name,
            accountName = account.name.value,
            currency = account.asset.code,
            target = goal.amount,
            saved = saved.toDouble(),
            deadline = deadline,
            perMonth = deadline?.let {
                monthlySaving(BigDecimal.valueOf(goal.amount), saved, it, today)?.toDouble()
            },
        )
    }

    private fun DomainAccount.toStripAccount(): Account = Account(
        name = name.value,
        color = color.value,
        currency = asset.code,
        icon = icon?.id,
        orderNum = orderNum,
        includeInBalance = includeInBalance,
        id = id.value,
    )
}
