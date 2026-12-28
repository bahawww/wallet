package com.ivy.savingsgoals

import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.data.model.PositiveValue
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.goal.GoalsUseCase
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.legacy.ui.kit.toUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Nothing of a change is saved. [retry] does the same again. */
internal typealias OnGoalFailed = (retry: () -> Unit) -> Unit

/**
 * The goals of the three goal pages. The changes run in the scope of the app: they are saved also
 * after their page is gone, and [goals] follows them by itself.
 */
@Suppress("LongParameterList")
@Singleton
class GoalStore @Inject constructor(
    db: IvyRoomDatabase,
    private val goalDao: SavingsGoalDao,
    private val goalWriter: WriteSavingsGoalDao,
    private val goalsUseCase: GoalsUseCase,
    private val moneyContext: MoneyContextUseCase,
    private val accountRepository: AccountRepository,
    private val calcAccBalanceAct: CalcAccBalanceAct,
    private val accountOrder: AccountOrder,
    private val sharedPrefs: SharedPrefs,
    private val dispatchers: DispatchersProvider,
    @AppCoroutineScope private val appScope: CoroutineScope,
) {
    /** One change at a time: each one starts from what the last one has saved. */
    private val changes = Mutex()

    /** Null while the goals load. */
    val goals: StateFlow<GoalsData?> = db.invalidationTracker
        .createFlow("savings_goals", "transactions", "accounts", "exchange_rates")
        .map<Set<String>, GoalsData?> { load() }
        // The scope has no handler: an exception from the database would end the app
        .catch { Timber.e(it, "Cannot read the goals") }
        .stateIn(appScope, SharingStarted.WhileSubscribed(), null)

    private suspend fun load(): GoalsData = withContext(dispatchers.default) {
        var goals = goalDao.findAll()
        // Goals of version 2.0: after the update, and after its backup is restored
        if (goals.any { it.saved == null }) {
            goalsUseCase.fillOldGoals()
            goals = goalDao.findAll()
        }
        val money = moneyContext()
        val all = accountRepository.findAll()
        val accounts = accountOrder.sorted(all, balances = null, newApp = hasUnfilled()).map {
            val balance = calcAccBalanceAct(CalcAccBalanceAct.Input(account = it)).balance
            val value = money.toBase(PositiveValue(PositiveDouble.unsafe(1.0), it.asset))
            val converted = value?.multiply(balance)?.toDouble()
            it.toUi(balance.toDouble(), converted) to value
        }
        val rates = accounts.mapNotNull { (account, rate) ->
            rate?.let { account.currency to it }
        } + (money.base.code to BigDecimal.ONE)
        val known = accounts.map { (account, _) -> account.id }.toSet()
        GoalsData(
            goals = goals.filter { it.accountId in known }.toImmutableList(),
            accounts = accounts.map { (account, _) -> account }.toImmutableList(),
            base = money.base.code,
            rates = rates.toMap().toImmutableMap(),
        )
    }

    private fun hasUnfilled(): Boolean =
        !sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").isNullOrBlank()

    /** The jar of a new goal comes after all others. */
    internal fun add(goal: SavingsGoalEntity, onFailed: OnGoalFailed, onDone: () -> Unit) {
        write(onFailed, onDone) {
            val last = goalDao.findAll().maxOfOrNull { it.orderNum } ?: 0
            goalWriter.save(goal.copy(saved = 0.0, orderNum = last + 1))
        }
    }

    internal fun change(
        id: UUID,
        onFailed: OnGoalFailed,
        transform: (SavingsGoalEntity) -> SavingsGoalEntity,
    ) {
        write(onFailed) {
            goalDao.findAll().find { it.id == id }?.let { goalWriter.save(transform(it)) }
        }
    }

    internal fun delete(goal: SavingsGoalEntity, onFailed: OnGoalFailed, onDone: () -> Unit) {
        write(onFailed, onDone) { goalWriter.deleteById(goal.id) }
    }

    /** "Batalin": the same row. */
    internal fun restore(goal: SavingsGoalEntity, onFailed: OnGoalFailed) {
        write(onFailed) { goalWriter.save(goal) }
    }

    private fun write(
        onFailed: OnGoalFailed,
        onDone: () -> Unit = {},
        change: suspend () -> Unit,
    ) {
        appScope.launch {
            val isSaved = try {
                changes.withLock { change() }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e, "Cannot change the goals")
                false
            }
            withContext(dispatchers.main) {
                if (isSaved) onDone() else onFailed { write(onFailed, onDone, change) }
            }
        }
    }
}
