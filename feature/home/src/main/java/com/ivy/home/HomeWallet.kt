package com.ivy.home

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.ivy.legacy.ui.kit.rememberAccountFace
import com.ivy.navigation.AccountsScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.benda.AmountText
import com.ivy.ui.kit.benda.CardMetrics
import com.ivy.ui.kit.benda.PocketText
import com.ivy.ui.kit.benda.WalletObject
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalKitFly
import com.ivy.ui.kit.frame.heroKey
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitTween
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.UUID

private const val OtherKey = "lain"
private const val NewAppCards = 4
private const val PocketAway = 300
private const val PocketBack = 440
private val OthersColor = Color(0xFF6B6C73) // kit-ok: the card "Lainnya" of 05a

/** Only the place that the big number takes while it loads. */
private const val LoadingNumber = "12.450.000"

internal fun bigValue(state: HomeState, shown: HomeShown): Double =
    if (shown.big == BigKind.Spending) state.spent else state.total

/** "Oktober", in another year "Apr 2025". */
@Composable
internal fun monthName(month: YearMonth, today: LocalDate): String {
    val pattern = if (month.year == today.year) "MMMM" else "MMM yyyy"
    return month.format(DateTimeFormatter.ofPattern(pattern, kitLocale()))
}

@Composable
private fun bigLabel(shown: HomeShown): String = when (shown.big) {
    BigKind.Total -> stringResource(R.string.k3_common_total_balance)
    BigKind.Today -> stringResource(R.string.k3_home_balance_today)
    BigKind.EndOfMonth -> stringResource(
        R.string.k3_common_balance_end_of,
        monthName(YearMonth.from(shown.days.to), shown.today)
    )

    BigKind.EndOfDay -> stringResource(
        R.string.k3_home_balance_on,
        kitDate(shown.days.to, shown.today, kitLocale())
    )

    BigKind.Spending -> stringResource(R.string.k3_common_expense)
}

@Composable
internal fun HomeNumber(
    state: HomeState,
    shown: HomeShown,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = bigLabel(shown)
    val value = bigValue(state, shown)
    val opens = shown.opensAccounts && !state.isLoading
    val hideTotal = state.hideBalance || (shown.big != BigKind.Spending && state.hideTotalBalance)
    CompositionLocalProvider(LocalAmountsHidden provides hideTotal) {
        BigNumber(
            value = value.takeUnless { state.isLoading },
            label = label,
            modifier = modifier,
            onClick = if (opens) {
                { onEvent(HomeEvent.Open(AccountsScreen)) }
            } else {
                null
            },
            opens = if (opens) KitOpens.Page else KitOpens.Nothing,
            loadingText = LoadingNumber,
            isLabelLoading = state.isLoading,
            // Never fly the unhidden total from Accounts onto a hidden Home total
            flyKey = if (opens && !hideTotal) heroKey(label, value, LocalBaseCurrency.current) else null,
        )
    }
}

@Composable
internal fun HomeWallet(
    state: HomeState,
    shown: HomeShown,
    onEvent: (HomeEvent) -> Unit,
    metrics: CardMetrics,
    fade: () -> Float,
    modifier: Modifier = Modifier,
) {
    val hideCards = state.hideBalance || state.hideAccountBalances
    // Back to front
    val cards = walletCardFaces(state, hideCards)
    val canAdd = !state.isLoading &&
        (state.accounts.isEmpty() || state.isNewApp && state.accounts.size < NewAppCards)
    // The pocket opens only on the way to "Akun"
    var toAccounts by rememberSaveable { mutableStateOf(false) }
    val pocketOut = pocketOut(toAccounts)
    val hiddenSpoken = stringResource(R.string.k3_common_hidden)
    val text: AmountText = { amount, style ->
        BasicText(
            text = amount,
            modifier = Modifier
                .graphicsLayer { alpha = fade() }
                .then(
                    if (amount == HiddenDots) {
                        Modifier.clearAndSetSemantics { contentDescription = hiddenSpoken }
                    } else {
                        Modifier
                    }
                ),
            style = style,
            softWrap = false,
            maxLines = 1,
        )
    }
    val open: (HomeEvent) -> Unit = {
        toAccounts = it == HomeEvent.Open(AccountsScreen)
        onEvent(it)
    }
    val (left, right) = pocketTexts(state, shown, onEvent)

    WalletObject(
        cards = cards,
        left = left,
        right = right,
        m = metrics,
        dark = Kit.colors.isDark,
        font = Kit.type.font,
        onCard = { face ->
            val screen = if (face.key == OtherKey) {
                AccountsScreen
            } else {
                TransactionsScreen(accountId = UUID.fromString(face.key))
            }
            open(HomeEvent.Open(screen))
        },
        modifier = modifier,
        addLabel = stringResource(R.string.k3_common_account).takeIf { canAdd },
        addIcon = painterResource(R.drawable.kit_plus),
        onAdd = { open(HomeEvent.Open(EditAccountScreen(null))) },
        amount = text,
        pocketOut = { pocketOut?.value ?: 0f },
        cardModifier = { face ->
            val lifted = isPaneSelected {
                it is TransactionsScreen && it.accountId?.toString() == face.key
            }
            // Never fly an unhidden card from Accounts onto a hidden Home card
            val fly = if (hideCards) Modifier else Modifier.sharedFly("cd-${face.key}", above = false)
            fly.then(if (lifted) Modifier.offset(y = (-4).dp) else Modifier)
        },
    )
}

@Composable
private fun pocketOut(toAccounts: Boolean): State<Float>? {
    val transition = LocalKitFly.current?.visibility?.transition ?: return null
    return transition.animateFloat(
        transitionSpec = {
            kitTween(if (targetState == EnterExitState.Visible) PocketBack else PocketAway)
        },
        label = "pocket",
    ) {
        if (it == EnterExitState.Visible || !toAccounts) 0f else 1f
    }
}

@Composable
private fun walletCardFaces(state: HomeState, hideCards: Boolean): List<AccountFace> {
    var othersFace: AccountFace? = null
    val cardFaces = ArrayList<AccountFace>(state.cards.size)
    CompositionLocalProvider(LocalAmountsHidden provides hideCards) {
        state.others?.let { othersFace = otherFace(it) }
        state.cards.asReversed().forEach { cardFaces.add(rememberAccountFace(it)) }
    }
    return buildList(cardFaces.size + if (othersFace != null) 1 else 0) {
        othersFace?.let(::add)
        addAll(cardFaces)
    }
}

@Composable
private fun otherFace(others: OtherCards): AccountFace = AccountFace(
    key = OtherKey,
    name = stringResource(R.string.k3_common_more),
    amount = others.balance?.let { money(it) },
    color = OthersColor,
    icon = painterResource(R.drawable.kit_card),
)

/** The two halves of the pocket. Only one of them with a tap: the whole pocket is one button. */
@Composable
private fun pocketTexts(
    state: HomeState,
    shown: HomeShown,
    onEvent: (HomeEvent) -> Unit,
): Pair<PocketText?, PocketText?> {
    val spending = stringResource(R.string.k3_common_expense)
    if (state.isLoading) return PocketText(spending, "") to null

    val trend = { onEvent(HomeEvent.OpenSpendingTrend) }
    val isNoBalance = shown.big == BigKind.Spending
    val kind = shown.pocket
    val isBudget = kind == PocketKind.BudgetLeft || kind == PocketKind.BudgetOver
    val right = kind?.let {
        val (label, value) = pocketRight(it, state, shown)
        PocketText(
            label = label,
            amount = value,
            onClick = when {
                isBudget -> {
                    { onEvent(HomeEvent.Open(BudgetScreen)) }
                }

                isNoBalance -> trend
                else -> null
            },
        )
    }
    // The spending is the big number already
    val left = if (isNoBalance) null else PocketText(spending, money(state.spent), trend)
    return left to right
}

@Composable
private fun pocketRight(kind: PocketKind, state: HomeState, shown: HomeShown): Pair<String, String> =
    when (kind) {
        PocketKind.ToPay -> stringResource(R.string.k3_common_to_pay) to money(state.dueInPeriod)
        PocketKind.Income -> stringResource(R.string.k3_common_income) to money(state.income)
        PocketKind.BudgetLeft ->
            stringResource(R.string.k3_home_budget_left) to money(state.budgetLeft ?: 0.0)

        PocketKind.BudgetOver ->
            stringResource(R.string.k3_home_budget_over) to money(-(state.budgetLeft ?: 0.0))

        PocketKind.Payday -> stringResource(R.string.k3_common_payday) to payday(shown.daysToPayday)
        PocketKind.Usual -> stringResource(R.string.k3_common_usual) to money(state.usual ?: 0.0)
    }

@Composable
private fun payday(days: Int): String = if (days == 1) {
    stringResource(R.string.k3_common_tomorrow)
} else {
    pluralStringResource(R.plurals.k3_home_payday_days, days, days)
}
