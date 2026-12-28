package com.ivy.budgets

import arrow.core.Some
import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.dao.write.WriteBudgetDao
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.deprecated.logic.BudgetCreator
import com.ivy.wallet.domain.deprecated.logic.model.CreateBudgetData
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.wallet.domain.pure.exchange.exchange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Nothing of a change is saved. [retry] does the same again. */
internal typealias OnBudgetFailed = (retry: () -> Unit) -> Unit

private const val Rupiah = "IDR"

/** What was on each envelope when it was last seen: what is left and the limit, in rupiah. */
class NoteMemory {
    private val seen = mutableMapOf<UUID, Pair<Double, Double>>()

    /** Keeps [amounts] and gives the ones that were there before. */
    fun see(id: UUID, amounts: Pair<Double, Double>): Pair<Double, Double>? = seen.put(id, amounts)
}

/**
 * The budgets of the three budget pages. The changes run in the scope of the app: they are saved
 * also after their page is gone, and [current] follows them by itself.
 */
@Singleton
class BudgetStore @Inject constructor(
    db: IvyRoomDatabase,
    currentBudgetsAct: CurrentBudgetsAct,
    private val budgetCreator: BudgetCreator,
    private val budgetWriter: WriteBudgetDao,
    private val exchangeRatesDao: ExchangeRatesDao,
    private val dispatchers: DispatchersProvider,
    @AppCoroutineScope private val appScope: CoroutineScope,
) {
    /** Null while the budgets load. */
    val current: StateFlow<CurrentBudgets?> = db.invalidationTracker
        .createFlow("budgets", "transactions", "accounts", "exchange_rates")
        .map<Set<String>, CurrentBudgets?> { currentBudgetsAct() }
        // The scope has no handler: an exception from the database would end the app
        .catch { Timber.e(it, "Cannot read the budgets") }
        .stateIn(appScope, SharingStarted.WhileSubscribed(), null)

    val notes = NoteMemory()

    /** How many rupiah one [currency] is, for the paper money. 1 without a rate. */
    suspend fun rupiahRate(currency: String): Double = exchange(
        data = ExchangeData(
            baseCurrency = currency,
            fromCurrency = Some(currency),
            toCurrency = Rupiah,
        ),
        amount = BigDecimal.ONE,
        getExchangeRate = { from, to ->
            exchangeRatesDao.findByBaseCurrencyAndCurrency(from, to)?.toLegacyDomain()
        },
    ).orNull()?.toDouble() ?: 1.0

    internal fun create(data: CreateBudgetData, onFailed: OnBudgetFailed, onDone: () -> Unit) {
        write(onFailed, onDone) { budgetCreator.createBudget(data) }
    }

    internal fun edit(budget: Budget, rollover: Boolean, onFailed: OnBudgetFailed) {
        write(onFailed) { budgetCreator.editBudget(budget, rollover) }
    }

    internal fun delete(budget: Budget, onFailed: OnBudgetFailed, onDone: () -> Unit) {
        write(onFailed, onDone) { budgetCreator.deleteBudget(budget) }
    }

    /** "Batalin": the same id, order and carried rest. */
    internal fun restore(budget: Budget, onFailed: OnBudgetFailed) {
        write(onFailed) { budgetWriter.save(budget.toEntity()) }
    }

    internal fun reorder(newOrder: List<UUID>, onFailed: OnBudgetFailed) {
        val all = current.value?.budgets?.map { it.budget } ?: return
        write(onFailed) {
            budgetWriter.saveMany(reordered(all, newOrder).map { it.toEntity() })
        }
    }

    private fun write(
        onFailed: OnBudgetFailed,
        onDone: () -> Unit = {},
        change: suspend () -> Unit,
    ) {
        appScope.launch {
            val isSaved = try {
                change()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e, "Cannot change the budgets")
                false
            }
            withContext(dispatchers.main) {
                if (isSaved) onDone() else onFailed { write(onFailed, onDone, change) }
            }
        }
    }
}
