package com.ivy.planned.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.ui.component.listItemMotion
import com.ivy.legacy.ui.component.transaction.SectionDivider
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.motion.ContainerKeys
import kotlin.math.absoluteValue
import kotlinx.collections.immutable.ImmutableList

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        // Room under the FAB
        contentPadding = innerPadding + PaddingValues(bottom = 96.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        if (!state.hasPayments) {
            item(key = "empty_state") {
                Box(listItemMotion()) {
                    EmptyState(
                        icon = R.drawable.ic_planned_payments,
                        title = stringResource(R.string.no_planned_payments),
                        text = stringResource(R.string.no_planned_payments_hint)
                    ) {
                        Button(onClick = onAdd, shapes = ButtonDefaults.shapes()) {
                            Text(text = stringResource(R.string.add_payment))
                        }
                    }
                }
            }
        }

        if (state.oneTimePlannedPayment.isNotEmpty()) {
            item(key = "one_time_header") {
                SectionDivider(
                    modifier = listItemMotion(),
                    expanded = state.isOneTimePaymentsExpanded,
                    setExpanded = {
                        onEvent(PlannedPaymentsScreenEvent.OnOneTimePaymentsExpanded(it))
                    },
                    title = stringResource(R.string.one_time_payments),
                    titleColor = MaterialTheme.colorScheme.primary,
                    baseCurrency = state.currency,
                    income = state.oneTimeIncome,
                    expenses = state.oneTimeExpenses.absoluteValue
                )
            }
            if (state.isOneTimePaymentsExpanded) {
                paymentRows(state.oneTimePlannedPayment, state)
            }
        }

        if (state.recurringPlannedPayment.isNotEmpty()) {
            item(key = "recurring_header") {
                SectionDivider(
                    modifier = listItemMotion(),
                    expanded = state.isRecurringPaymentsExpanded,
                    setExpanded = {
                        onEvent(PlannedPaymentsScreenEvent.OnRecurringPaymentsExpanded(it))
                    },
                    title = stringResource(R.string.recurring_payments),
                    titleColor = MaterialTheme.colorScheme.primary,
                    baseCurrency = state.currency,
                    income = state.recurringIncome,
                    expenses = state.recurringExpenses.absoluteValue,
                    amountNote = stringResource(R.string.per_month)
                )
            }
            if (state.isRecurringPaymentsExpanded) {
                paymentRows(state.recurringPlannedPayment, state)
            }
        }
    }
}

private fun LazyListScope.paymentRows(
    rules: ImmutableList<PlannedPaymentRule>,
    state: PlannedPaymentsScreenState,
) {
    itemsIndexed(
        items = rules,
        key = { _, rule -> rule.id }
    ) { index, rule ->
        val nav = navigation()
        PlannedPaymentCard(
            modifier = listItemMotion(),
            containerKey = ContainerKeys.plannedPayment(rule.id),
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
