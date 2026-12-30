package com.ivy.transactions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.AccountCard
import com.ivy.ui.kit.benda.CardKind
import com.ivy.ui.kit.benda.CardStat
import com.ivy.ui.kit.benda.rememberCardMetrics
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitButtonKind
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.txDays
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitSymbol
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.TxPlace
import com.ivy.legacy.ui.kit.rememberAccountFace
import kotlinx.collections.immutable.persistentListOf
import java.util.UUID
import kotlin.math.abs

private val ButtonHeight = 50.dp
private val ButtonGap = 10.dp
private val ButtonsTop = 18.dp
private val FirstRowTop = 18.dp
private val EmptyTop = 34.dp
private val TopOfDays = 30.dp

/** The 6 below the folded title lie within the 30 above the first day, as in the design. */
private val TopAfterFold = 24.dp

/** The block of the number is as wide as this while it loads. */
private const val LoadingWidth = "1.000.000"

/** A swipe over the card changes the month from this far on, and only when it is rather flat. */
private val SwipeFar = 44.dp
private const val SwipeFlat = 1.6f

private val EnterFrom = 14.dp
private const val EnterMillis = 300

@Composable
internal fun AccountPage(
    state: TransactionsState,
    actions: PageActions,
    sheets: PageSheetState,
    toasts: PageToasts,
) {
    val content = state.account
    val account = content?.account
    val base = LocalBaseCurrency.current
    val currency = account?.currency ?: base
    val number = content?.number
    val openPeriod = { sheets.openPeriod(state, actions.onEvent) }
    val isNewApp = content?.isNewApp == true
    val period = periodName(state.period, state.startDay, kitNow().toLocalDate(), kitLocale())
    val enter = rememberMonthEnter(state.period)
    val below = Modifier.graphicsLayer {
        alpha = enter.fade.value
        translationX = (1f - enter.fade.value) * EnterFrom.toPx() * enter.direction
    }
    val label = balanceLabel(content, period)

    KitPage(
        bar = {
            KitBar(
                title = account?.name.orEmpty(),
                onBack = actions.onBack,
                mini = number?.let { money(it, currency) },
                subtitle = period.takeUnless { isNewApp },
                onTitle = openPeriod.takeUnless { isNewApp },
                right = {
                    if (account != null) {
                        BarIcon(
                            R.drawable.kit_b_edit,
                            stringResource(R.string.k3_accountedit_title),
                            onClick = { actions.onOpen(EditAccountScreen(account.id)) },
                        )
                    }
                },
            )
        }
    ) {
        item(key = "number") {
            BigNumber(
                value = number,
                label = label,
                currency = currency,
                loadingText = LoadingWidth,
                isLabelLoading = number == null,
            )
        }
        if (content != null) {
            item(key = "card") { Card(state, content, actions, onSwipe = { enter.isSwiped = true }) }
            item(key = "buttons") { Buttons(content, actions, sheets) }
        }
        moved(below) {
            if (state.isLoading) {
                accountSkeleton(hasNext = content?.run { !isNewApp && !isBalanceMissing } != false)
            } else {
                schedule(state, actions, sheets, toasts, hasAccount = false)
                txDays(
                    days = state.history,
                    onClick = { actions.onOpen(EditTransactionScreen(it.id, it.type)) },
                    actions = { actions.txMenu(it) },
                    place = account?.let { TxPlace.Account(it.id) } ?: TxPlace.Anywhere,
                    firstTop = if (state.isFoldedAbove()) TopAfterFold else TopOfDays,
                    selected = { tx ->
                        isPaneSelected { it is EditTransactionScreen && it.initialTransactionId == tx.id }
                    },
                )
                nothing(state, actions)
            }
        }
    }
}

private fun TransactionsState.isFoldedAbove(): Boolean = isNextFoldable && !isNextOpen && next.isNotEmpty()

@Composable
private fun balanceLabel(content: AccountContent?, period: String): String = when (content?.label) {
    null, BalanceLabel.Balance -> stringResource(R.string.k3_common_balance)
    BalanceLabel.Spending -> stringResource(R.string.k3_common_expense)
    BalanceLabel.EndOfMonth -> stringResource(R.string.k3_common_balance_end_of, period)
    BalanceLabel.EndOfDay -> stringResource(
        R.string.k3_home_balance_on,
        kitDate(content.end, kitNow().toLocalDate(), kitLocale()),
    )
    BalanceLabel.Foreign -> foreignLabel(content)
    BalanceLabel.Outside -> stringResource(R.string.k3_account_outside)
    BalanceLabel.Today -> stringResource(R.string.k3_home_balance_today)
}

/** The number of another currency in the one of the app. */
@Composable
private fun foreignLabel(content: AccountContent): String {
    val converted = content.converted
    val value = if (converted == null) {
        stringResource(R.string.k3_common_no_rate)
    } else {
        "${kitSymbol(LocalBaseCurrency.current)} ${money(converted)}"
    }
    return if (content.account.isInTotal) {
        value
    } else {
        stringResource(R.string.k3_account_outside_suffix, value)
    }
}

@Composable
private fun Card(
    state: TransactionsState,
    content: AccountContent,
    actions: PageActions,
    onSwipe: () -> Unit,
) {
    val account = content.account
    val window = Kit.window.size
    val isMonth = state.period is KitPeriod.Month
    val move = { months: Long ->
        onSwipe()
        actions.onEvent(TransactionsEvent.MoveMonth(months))
    }
    val next = stringResource(R.string.k3_input_date_next_month)
    val previous = stringResource(R.string.k3_input_date_prev_month)
    var modifier = Modifier.sharedFly("cd-${account.id}", above = false)
    if (isMonth) {
        modifier = modifier
            .pointerInput(account.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                    } ?: return@awaitEachGesture
                    var end = start.position
                    horizontalDrag(start.id) {
                        end = it.position
                        it.consume()
                    }
                    val moved = end - down.position
                    if (abs(moved.x) > SwipeFar.toPx() && abs(moved.x) > SwipeFlat * abs(moved.y)) {
                        move(if (moved.x < 0) 1L else -1L)
                    }
                }
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(next) {
                        move(1L)
                        true
                    },
                    CustomAccessibilityAction(previous) {
                        move(-1L)
                        true
                    },
                )
            }
    }
    AccountCard(
        face = rememberAccountFace(account),
        m = rememberCardMetrics(window.width, window.height),
        kind = CardKind.Page,
        dark = Kit.colors.isDark,
        font = Kit.type.font,
        modifier = modifier,
        // The numbers come all at once
        stats = if (state.isLoading) emptyList() else stats(content, actions),
    )
}

@Composable
private fun stats(content: AccountContent, actions: PageActions): List<CardStat> {
    val incomeLabel = stringResource(R.string.k3_common_in)
    // Without the transfers it is what was spent
    val expenseLabel = stringResource(
        if (content.countsTransfers) R.string.k3_common_out else R.string.k3_common_expense
    )
    val currency = content.account.currency
    // The card says its currency already
    val income = money(content.income, currency, isIncome = true).removePrefix("$currency ")
    val expense = money(content.expense, currency).removePrefix("$currency ")
    val open = { type: TransactionType ->
        actions.onOpen(
            PieChartStatisticScreen(
                type = type,
                filterExcluded = false,
                accountList = persistentListOf(content.account.id),
                treatTransfersAsIncomeExpense = content.countsTransfers,
            )
        )
    }
    return listOf(
        CardStat(incomeLabel, income, stringResource(R.string.k3_account_stat_a11y, incomeLabel, income)) {
            open(TransactionType.INCOME)
        },
        CardStat(expenseLabel, expense, stringResource(R.string.k3_account_stat_a11y, expenseLabel, expense)) {
            open(TransactionType.EXPENSE)
        },
    )
}

@Composable
private fun Buttons(content: AccountContent, actions: PageActions, sheets: PageSheetState) {
    val account = content.account
    // The amount comes with the code of its currency, said with its symbol instead
    val amount = money(content.balance, account.currency).removePrefix("${account.currency} ")
    val said = stringResource(
        R.string.k3_account_edit_balance_a11y,
        account.name,
        "${kitSymbol(account.currency)} $amount",
    )
    Row(
        Modifier.fillMaxWidth().padding(top = ButtonsTop),
        horizontalArrangement = Arrangement.spacedBy(ButtonGap),
    ) {
        KitButton(
            text = stringResource(R.string.k3_common_transfer),
            onClick = {
                actions.onOpen(
                    EditTransactionScreen(
                        initialTransactionId = null,
                        type = TransactionType.TRANSFER,
                        accountId = account.id,
                        toAccountId = content.transferTo,
                    )
                )
            },
            modifier = Modifier.weight(1f),
            kind = KitButtonKind.Alt,
            height = ButtonHeight,
        )
        KitButton(
            text = stringResource(
                if (content.isBalanceMissing) {
                    R.string.k3_account_set_balance
                } else {
                    R.string.k3_account_edit_balance
                }
            ),
            onClick = { sheets.open = PageSheet.Balance },
            modifier = Modifier
                .weight(1f)
                .then(
                    if (content.isBalanceMissing) {
                        Modifier
                    } else {
                        Modifier.semantics { contentDescription = said }
                    }
                ),
            kind = KitButtonKind.Alt,
            height = ButtonHeight,
        )
    }
}

/** No rows and no bills: the way to the first transaction, or only a word. */
private fun LazyListScope.nothing(state: TransactionsState, actions: PageActions) {
    val content = state.account ?: return
    if (state.history.isNotEmpty()) return
    if (content.hasNoTransactions && (content.isCurrent || content.isNewApp)) {
        item(key = "first") { FirstTransaction(content.account.id, actions) }
    } else if (state.late.isEmpty() && state.next.isEmpty()) {
        item(key = "empty") {
            BasicText(
                text = stringResource(R.string.k3_common_no_transactions),
                modifier = Modifier.fillMaxWidth().padding(top = EmptyTop),
                style = Kit.type.label.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
            )
        }
    }
}

@Composable
private fun FirstTransaction(account: UUID, actions: PageActions) {
    KitRow(
        title = stringResource(R.string.k3_frame_first_transaction),
        modifier = Modifier.padding(top = FirstRowTop),
        tile = { PlainTile(R.drawable.kit_plus) },
        onClick = {
            actions.onOpen(
                EditTransactionScreen(
                    initialTransactionId = null,
                    type = TransactionType.EXPENSE,
                    accountId = account,
                )
            )
        },
    )
}

/** [direction] 1 = what comes is the next month, it comes from the right. */
@Stable
private class MonthEnter {
    var isSwiped = false
    var direction by mutableFloatStateOf(1f)
    var fade by mutableStateOf(Animatable(1f, Float.VectorConverter))
}

/** What is below the buttons slides in when a swipe brought another month. */
@Composable
private fun rememberMonthEnter(period: KitPeriod): MonthEnter {
    val enter = remember { MonthEnter() }
    val last = remember { mutableStateOf(period) }
    val old = last.value
    if (old != period) {
        if (enter.isSwiped && old is KitPeriod.Month && period is KitPeriod.Month) {
            enter.direction = if (period.name < old.name) -1f else 1f
            enter.fade = Animatable(0f, Float.VectorConverter)
        }
        enter.isSwiped = false
        last.value = period
    }
    LaunchedEffect(enter.fade) {
        enter.fade.animateTo(1f, kitTween(EnterMillis))
    }
    return enter
}
