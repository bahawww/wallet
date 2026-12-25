package com.ivy.planned.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.design.system.income
import com.ivy.design.system.numberLabel
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.ui.component.listItemMotion
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.utils.format
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import kotlin.math.absoluteValue
import kotlinx.collections.immutable.ImmutableList

@Composable
fun PlannedPaymentsLazyColumn(
    innerPadding: PaddingValues,
    state: PlannedPaymentsScreenState,
    onEvent: (PlannedPaymentsScreenEvent) -> Unit,
    onAdd: () -> Unit,
    listState: LazyListState,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        if (!state.hasPayments) {
            item(key = "empty_state") {
                Box(listItemMotion()) {
                    EmptyState(
                        icon = R.drawable.ic_planned_payments,
                        title = stringResource(R.string.no_planned_payments),
                        text = ""
                    ) {
                        PrimaryButton(text = stringResource(R.string.add_payment), onClick = onAdd)
                    }
                }
            }
        } else {
            item(key = "per_month") {
                NumberHeader(
                    modifier = Modifier.padding(top = 8.dp),
                    label = stringResource(R.string.planned_out_per_month),
                    number = state.recurringExpenses.absoluteValue.format(state.currency)
                )
            }
        }

        if (state.recurringPlannedPayment.isNotEmpty()) {
            item(key = "recurring_header") {
                SectionTitle(
                    modifier = listItemMotion(),
                    title = stringResource(R.string.recurring_payments),
                    expanded = state.isRecurringPaymentsExpanded,
                    setExpanded = {
                        onEvent(PlannedPaymentsScreenEvent.OnRecurringPaymentsExpanded(it))
                    },
                    currency = state.currency,
                    income = state.recurringIncome,
                    // What goes out is the number at the top
                    expenses = 0.0
                )
            }
            if (state.isRecurringPaymentsExpanded) {
                paymentRows(state.recurringPlannedPayment, state)
            }
        }

        if (state.oneTimePlannedPayment.isNotEmpty()) {
            item(key = "one_time_header") {
                SectionTitle(
                    modifier = listItemMotion(),
                    title = stringResource(R.string.one_time_payments),
                    expanded = state.isOneTimePaymentsExpanded,
                    setExpanded = {
                        onEvent(PlannedPaymentsScreenEvent.OnOneTimePaymentsExpanded(it))
                    },
                    currency = state.currency,
                    income = state.oneTimeIncome,
                    expenses = state.oneTimeExpenses.absoluteValue
                )
            }
            if (state.isOneTimePaymentsExpanded) {
                paymentRows(state.oneTimePlannedPayment, state)
            }
        }
    }
}

/** The title of a card with what it adds up to. A tap folds the card away. */
@Composable
private fun SectionTitle(
    title: String,
    expanded: Boolean,
    setExpanded: (Boolean) -> Unit,
    currency: String,
    income: Double,
    expenses: Double,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { setExpanded(!expanded) }
            .semantics {
                heading()
                if (expanded) {
                    collapse {
                        setExpanded(false)
                        true
                    }
                } else {
                    expand {
                        setExpanded(true)
                        true
                    }
                }
            }
            .padding(start = 8.dp, top = 10.dp, end = 8.dp, bottom = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag("upcoming_title"),
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = if (expanded) 0f else -90f },
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val style = MaterialTheme.typography.numberLabel.tabularNumbers()
        if (expenses > 0) {
            Text(
                modifier = Modifier.testTag("upcoming_expense"),
                text = Minus + expenses.format(currency),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (income > 0) {
            Text(
                modifier = Modifier.testTag("upcoming_income"),
                text = "+" + income.format(currency),
                style = style,
                color = MaterialTheme.colorScheme.income
            )
        }
    }
}

private fun LazyListScope.paymentRows(
    rules: ImmutableList<PlannedPaymentRule>,
    state: PlannedPaymentsScreenState,
) {
    itemsIndexed(
        items = rules,
        key = { _, rule -> rule.id },
        contentType = { _, _ -> "payment" }
    ) { index, rule ->
        val nav = navigation()
        PlannedPaymentCard(
            modifier = listItemMotion(),
            index = index,
            count = rules.size,
            baseCurrency = state.currency,
            category = state.categories.find { it.id.value == rule.categoryId },
            account = state.accounts.find { it.id == rule.accountId },
            plannedPayment = rule,
            nextDueDate = state.nextDueDates[rule.id],
        ) {
            nav.navigateTo(
                EditPlannedScreen(
                    plannedPaymentRuleId = rule.id,
                    type = rule.type
                )
            )
        }
    }
}
