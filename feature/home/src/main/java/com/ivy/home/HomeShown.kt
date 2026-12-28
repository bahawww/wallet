package com.ivy.home

import com.ivy.domain.money.DayRange
import com.ivy.domain.money.PeriodRules
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.days
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the big number is. */
internal enum class BigKind { Total, Today, EndOfMonth, EndOfDay, Spending }

/** The right side of the pocket. */
internal enum class PocketKind { ToPay, Income, BudgetLeft, BudgetOver, Payday, Usual }

/** The rows between the wallet and the list: one door, and at most one invitation beside it. */
internal sealed interface Door {
    data object Summary : Door
    data object Overdue : Door
    data class Fill(val account: AccountUi) : Door
    data object PickSetup : Door
    data object AddSubscription : Door
    data class Subscriptions(val next: BillUi?) : Door
    data object Widget : Door
    data object FirstTransaction : Door
}

/** What follows from the state and the day, the same for every part of the screen. */
internal class HomeShown(private val state: HomeState, val today: LocalDate) {
    val days: DayRange = state.period.days(state.startDay, today, LocalDate.of(state.firstYear, 1, 1))
    private val rules = PeriodRules(state.startDay)

    val isNotStarted: Boolean = days.from > today
    val isRunning: Boolean = today in days
    private val isPast: Boolean = days.to < today

    /** The current month. Any other choice has its own pocket. */
    private val isCurrent: Boolean = state.period == KitPeriod.Month(rules.monthOf(today))

    val big: BigKind = when {
        state.hasNoBalance -> BigKind.Spending
        isRunning -> BigKind.Total
        isNotStarted -> BigKind.Today
        state.period is KitPeriod.Month && state.startDay == 1 -> BigKind.EndOfMonth
        else -> BigKind.EndOfDay
    }

    val opensAccounts: Boolean = big == BigKind.Total || big == BigKind.Today

    val pocket: PocketKind? = when {
        state.hasNoBalance -> PocketKind.Income
        !isCurrent -> if (isNotStarted) PocketKind.ToPay else PocketKind.Income
        state.budgetLeft != null ->
            if (state.budgetLeft < 0) PocketKind.BudgetOver else PocketKind.BudgetLeft

        state.startDay != 1 -> PocketKind.Payday
        state.usual != null && state.usual != 0.0 -> PocketKind.Usual
        else -> null
    }

    /** Days until the next month of the user begins. */
    val daysToPayday: Int =
        ChronoUnit.DAYS.between(today, rules.range(rules.monthOf(today)).to).toInt() + 1

    /** Without any transaction the invitations stand in place of the list. */
    val isFirstRun: Boolean = !state.hasTransactions && state.overdue.isEmpty() && isRunning

    val doors: ImmutableList<Door> = when {
        state.isLoading -> emptyList()
        isFirstRun -> firstRows()
        else -> doorRows()
    }.toImmutableList()

    private val canPick: Boolean get() = state.isNewApp && state.canPickSetup

    private fun firstRows(): List<Door> = listOfNotNull(
        Door.FirstTransaction,
        state.accountToFill?.let(Door::Fill),
        Door.PickSetup.takeIf { canPick },
    ).take(MaxInvitations)

    private fun doorRows(): List<Door> {
        val isPastMonth = state.period is KitPeriod.Month && isPast
        return when {
            isPastMonth -> listOfNotNull(Door.Summary.takeIf { state.history.isNotEmpty() })
            !isRunning -> emptyList()
            else -> runningRows()
        }
    }

    private fun runningRows(): List<Door> {
        val main = if (state.overdue.isNotEmpty()) Door.Overdue else state.accountToFill?.let(Door::Fill)
        return when {
            main != null -> listOfNotNull(main, Door.PickSetup.takeIf { canPick })
            canPick -> listOf(Door.PickSetup)
            else -> subscriptionRows()
        }
    }

    private fun subscriptionRows(): List<Door> {
        val tip = state.customerJourneyCard?.id
        return if (tip == CustomerJourneyCardsProvider.PlannedPaymentCard.id) {
            listOf(Door.AddSubscription)
        } else {
            listOfNotNull(
                Door.Subscriptions(state.nextBill),
                Door.Widget.takeIf { tip == CustomerJourneyCardsProvider.WidgetCard.id },
            )
        }
    }

    private companion object {
        const val MaxInvitations = 2
    }
}
