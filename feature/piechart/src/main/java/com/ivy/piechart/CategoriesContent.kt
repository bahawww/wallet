package com.ivy.piechart

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.domain.money.InsightFilter
import com.ivy.legacy.ui.kit.toKit
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.filter.FilterChips
import com.ivy.ui.kit.filter.InsightActions
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.kitFade
import java.util.UUID

/** Below the stacks and between the dents and the first transaction. */
private val AboveRows = 22.dp
private val AboveFirst = 24.dp
private val DentsTop = 8.dp

/** While loading the dents stand where the bottoms of the coins will be. */
private val LoadingDentsTop = 150.dp
private val MessagePadding = 34.dp
private val AboveRetry = 14.dp
private val RetrySide = 16.dp
private val BelowChips = 6.dp
private const val SkeletonCount = 5
private const val FlashFrom = .2f
private const val FlashMillis = 260

/** What the content of the page can do. */
@Immutable
internal class CategoriesContentActions(
    val onEvent: (CategoriesPageEvent) -> Unit,
    val onOpen: (Screen) -> Unit,
    val insight: InsightActions,
    val isAccountPage: Boolean,
)

/** What the big number says: the selected stack or the whole period. Null while it is not known. */
internal fun shownAmount(state: CategoriesPageState): Double? =
    state.data?.let { it.chart.find(state.selectedKey)?.amount ?: it.chart.total }

/** Everything below the choice of the page. It melts into the next one with another period or filter. */
@Composable
internal fun CategoriesContent(state: CategoriesPageState, actions: CategoriesContentActions) {
    AnimatedContent(
        targetState = state,
        contentKey = { it.period to it.data?.filter },
        transitionSpec = {
            fadeIn(kitFade(KitTime.MeltIn, KitTime.MeltInDelay)) togetherWith
                fadeOut(kitFade(KitTime.MeltOut)) using null
        },
        label = "categories"
    ) { shown ->
        Column(Modifier.fillMaxWidth()) {
            CategoriesNumber(shown, actions)
            FilterChips(
                chips = actions.insight.chips,
                onRemove = actions.insight.onRemoveChip,
                modifier = Modifier.padding(bottom = BelowChips)
            )
            CategoriesBody(shown, actions)
        }
    }
}

@Composable
private fun CategoriesNumber(state: CategoriesPageState, actions: CategoriesContentActions) {
    val part = state.data?.chart?.find(state.selectedKey)
    val category = part?.category
    val flash = remember { Animatable(1f) }
    val changes = remember { Changes(state.selectedKey) }
    LaunchedEffect(state.selectedKey) {
        if (changes.isNew(state.selectedKey)) {
            flash.snapTo(FlashFrom)
            flash.animateTo(1f, kitFade(FlashMillis))
        }
    }

    BigNumber(
        value = shownAmount(state),
        label = part?.let { partName(it) } ?: pageLabel(state, actions.isAccountPage),
        modifier = Modifier
            .graphicsLayer { alpha = flash.value }
            .semantics { liveRegion = LiveRegionMode.Polite },
        isIncome = state.type == TransactionType.INCOME,
        onClick = category?.let { picked ->
            {
                actions.onOpen(categoryScreen(picked, state.type, state.data?.accountIds.orEmpty()))
            }
        },
        place = if (actions.isAccountPage) BigPlace.Page else BigPlace.UnderSegment,
        isFailed = state.isFailed
    )
}

/** The last selection, to know when it changes. */
private class Changes(private var last: String?) {
    fun isNew(key: String?): Boolean = (key != last).also { last = key }
}

/**
 * "Pengeluaran", or on the page of an account "Keluar dari BCA" when a transfer is part of it or nothing
 * was recorded yet, else "Pengeluaran BCA".
 */
@Composable
internal fun pageLabel(state: CategoriesPageState, isAccountPage: Boolean): String {
    val isIncome = state.type == TransactionType.INCOME
    val name = state.accountName.takeIf { isAccountPage }
    val data = state.data
    val moves = data != null &&
        (!data.hasTransactions || data.lines.any { it.item.isTransfer && it.amount > 0.0 })
    val word = stringResource(if (isIncome) R.string.k3_common_income else R.string.k3_common_expense)
    return when {
        name == null -> word
        moves -> stringResource(
            if (isIncome) R.string.k3_account_categories_in else R.string.k3_account_categories_out,
            name
        )

        else -> stringResource(
            if (isIncome) R.string.k3_account_categories_income else R.string.k3_common_expense_of,
            name
        )
    }
}

@Composable
private fun CategoriesBody(state: CategoriesPageState, actions: CategoriesContentActions) {
    val data = state.data
    when {
        state.isFailed -> Failed(state, actions)
        data == null -> Skeleton {
            CoinDents(state.dentIcons, Modifier.padding(top = LoadingDentsTop))
            SkeletonRows(SkeletonCount, Modifier.padding(top = AboveRows))
        }

        !data.hasTransactions -> FirstTransaction(state, data, actions)
        data.lines.isNotEmpty() -> Spending(state, data, actions)
        data.income.isEmpty() -> Column(Modifier.fillMaxWidth()) {
            CoinDents(state.dentIcons, Modifier.padding(top = DentsTop))
            val isFiltered = data.filter != InsightFilter()
            Message(if (isFiltered) R.string.k3_common_not_found else R.string.k3_common_no_transactions)
        }
    }
    if (data != null && data.income.isNotEmpty()) Income(state, data, actions)
}

@Composable
private fun Message(text: Int) {
    BasicText(
        text = stringResource(text),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MessagePadding),
        style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.Center)
    )
}

@Composable
private fun Failed(state: CategoriesPageState, actions: CategoriesContentActions) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        CoinDents(state.dentIcons, Modifier.padding(top = DentsTop))
        BasicText(
            text = stringResource(R.string.k3_insight_failed),
            modifier = Modifier.padding(top = MessagePadding, bottom = AboveRetry),
            style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.Center)
        )
        KitPill(
            text = stringResource(R.string.k3_common_retry),
            onClick = { actions.onEvent(CategoriesPageEvent.OnRetry) },
            color = Kit.colors.sel,
            side = RetrySide
        )
    }
}

@Composable
private fun FirstTransaction(
    state: CategoriesPageState,
    data: CategoriesData,
    actions: CategoriesContentActions,
) {
    Column(Modifier.fillMaxWidth()) {
        CoinDents(state.dentIcons, Modifier.padding(top = DentsTop))
        Spacer(Modifier.height(AboveFirst))
        KitRow(
            title = stringResource(R.string.k3_frame_first_transaction),
            tile = { PlainTile(R.drawable.kit_plus) },
            onClick = {
                actions.onOpen(
                    EditTransactionScreen(
                        initialTransactionId = null,
                        type = state.type,
                        accountId = data.accountIds.singleOrNull().takeIf { actions.isAccountPage }
                    )
                )
            }
        )
    }
}

/** The stacks and a row for each category. */
@Composable
private fun Spending(
    state: CategoriesPageState,
    data: CategoriesData,
    actions: CategoriesContentActions,
) {
    val period = state.period.toKit(state.startDay)
    val since = comparedName(period, state.startDay)
    val label = pageLabel(state, actions.isAccountPage)
    Column(Modifier.fillMaxWidth()) {
        if (data.chart.parts.isNotEmpty()) {
            CoinColumns(
                parts = data.chart.parts,
                selectedKey = state.selectedKey,
                label = label,
                isIncome = state.type == TransactionType.INCOME,
                hasDropped = state.coinsDropped,
                onDrop = { actions.onEvent(CategoriesPageEvent.OnCoinsDropped) },
                onSelect = { actions.onEvent(CategoriesPageEvent.OnSelect(it)) }
            )
        }
        Spacer(Modifier.height(AboveRows))
        val selected = data.chart.find(state.selectedKey)
        data.lines.forEachIndexed { index, line ->
            CategoryRow(
                line = line,
                type = state.type,
                since = since.takeIf { index == 0 },
                // On the page of an account money in has no "+"
                hasPlus = false,
                isSelected = selected != null && selected.categories.any { it.key == line.item.key },
                onClick = { actions.onOpen(categoryScreen(line.item, state.type, data.accountIds)) }
            )
        }
    }
}

/** The income of the categories, only on Insight. */
@Composable
private fun Income(
    state: CategoriesPageState,
    data: CategoriesData,
    actions: CategoriesContentActions,
) {
    val period = state.period.toKit(state.startDay)
    val since = comparedName(period, state.startDay)
    Column(Modifier.fillMaxWidth()) {
        DayHeader(stringResource(R.string.k3_common_income))
        data.income.forEachIndexed { index, line ->
            CategoryRow(
                line = line,
                type = TransactionType.INCOME,
                // Only the first row of the whole page names the month
                since = since.takeIf { index == 0 && data.lines.isEmpty() },
                hasPlus = true,
                isSelected = false,
                onClick = {
                    actions.onOpen(categoryScreen(line.item, TransactionType.INCOME, data.accountIds))
                }
            )
        }
    }
}

internal fun categoryScreen(
    item: CategoryAmount,
    type: TransactionType,
    accountIds: List<UUID>,
): TransactionsScreen = TransactionsScreen(
    // The transfers have no category, the list of them is given
    categoryId = item.category?.id?.value.takeUnless { item.isTransfer },
    unspecifiedCategory = item.isCategoryUnspecified,
    transactionType = type,
    accountIdFilterList = accountIds,
    transactions = item.associatedTransactions
)
