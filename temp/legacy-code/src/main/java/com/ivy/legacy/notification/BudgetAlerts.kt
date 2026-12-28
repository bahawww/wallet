package com.ivy.legacy.notification

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.domain.AppStarter
import com.ivy.legacy.domain.action.budget.BudgetLevel
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.action.budget.budgetLevel
import com.ivy.wallet.android.notification.BudgetsGroup
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationContent
import com.ivy.wallet.android.notification.NotificationService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import timber.log.Timber
import java.time.LocalDate
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

internal data class BudgetAlertDecision(val notify: List<BudgetSpent>, val seen: Set<String>)

/**
 * [seen] is null when the budgets were never checked before: their levels are only recorded.
 * What was seen in one of the current [periodStarts] is kept.
 */
internal fun decideBudgetAlerts(
    budgets: List<BudgetSpent>,
    periodStarts: Set<LocalDate>,
    seen: Set<String>?,
): BudgetAlertDecision {
    val starts = periodStarts.map { it.toString() }.toSet()
    val kept = seen.orEmpty().filter { it.substringBefore('/') in starts }.toSet()
    val reached = mutableSetOf<String>()
    val notify = budgets.filter { (budget, spent, period) ->
        val level = budgetLevel(spent, period.limit)
        if (level == null || budget.amount <= 0) return@filter false

        // The amount is part of the entry, so that a changed limit is announced anew. Not what is
        // carried over: a late entry in an old period would announce the same level again
        fun entry(of: BudgetLevel) = "${period.start}/${budget.id}/${budget.amount}/$of"
        val isNew = entry(level) !in kept
        reached += entry(level)
        reached += entry(BudgetLevel.NEAR)
        isNew
    }
    return BudgetAlertDecision(
        notify = if (seen == null) emptyList() else notify,
        seen = kept + reached,
    )
}

@Suppress("LongParameterList")
class BudgetAlerts @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val db: IvyRoomDatabase,
    private val currentBudgetsAct: CurrentBudgetsAct,
    private val notificationService: NotificationService,
    private val sharedPrefs: SharedPrefs,
    private val appStarter: AppStarter,
    private val categoryDao: CategoryDao,
) {
    /** Checks the budgets now and after every change of them or of the transactions. */
    @OptIn(FlowPreview::class)
    suspend fun watch() {
        db.invalidationTracker.createFlow("transactions", "budgets")
            .debounce(2.seconds)
            // The scope has no handler: an exception from the database would end the app
            .catch { Timber.e(it, "Stopped watching the budgets") }
            .collect { check() }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun check() {
        try {
            alert()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Cannot check the budgets")
        }
    }

    private suspend fun alert() {
        // A restore in the onboarding brings budgets: they are recorded, never announced
        val onboarded = sharedPrefs.getBoolean(SharedPrefs.ONBOARDING_COMPLETED, false)
        val current = currentBudgetsAct()
        val decision = decideBudgetAlerts(
            budgets = current.budgets,
            periodStarts = current.periodStarts,
            seen = sharedPrefs.getString(SharedPrefs.BUDGET_ALERTS_SEEN, null)
                ?.takeIf { onboarded }
                ?.split("\n")?.toSet(),
        )

        if (sharedPrefs.isNotifying(SharedPrefs.NOTIF_BUDGET)) {
            decision.notify.forEach { notify(it, current.baseCurrency) }
        }
        // Recorded even when they are off, so that turning them on doesn't bring up old alerts.
        // Not in an onboarding without budgets: it can finish before the restored ones are checked,
        // and that check must still be the first one
        if (onboarded || current.budgets.isNotEmpty()) {
            sharedPrefs.putString(SharedPrefs.BUDGET_ALERTS_SEEN, decision.seen.joinToString("\n"))
        }
    }

    private suspend fun notify(budgetSpent: BudgetSpent, currency: String) {
        val (budget, spent, period) = budgetSpent
        val categoryIds = budget.parseCategoryIds()
        val onlyCategory = categoryIds.singleOrNull()?.let { categoryDao.findById(it) }
        notificationService.show(
            NotificationContent(
                channel = IvyNotificationChannel.BUDGET_ALERT,
                // One per budget: "exceeded" replaces "almost used up"
                number = budget.id.hashCode(),
                text = budgetText(
                    strings = AndroidNotificationStrings(context),
                    budget = BudgetFacts(
                        name = budget.name,
                        spent = spent,
                        limit = period.limit,
                        isOver = budgetLevel(spent, period.limit) == BudgetLevel.EXCEEDED,
                        currency = currency,
                        locale = context.notificationLocale(),
                    ),
                    hideMoney = sharedPrefs.hidesMoney(),
                ),
                contentIntent = appStarter.budgetsStartIntent(),
                picture = budgetPicture(onlyCategory != null, onlyCategory?.icon),
                timeoutMillis = 0,
                group = BudgetsGroup,
                dueDay = null,
                isGroupSummary = false,
                isQuiet = false,
            )
        )
    }
}
