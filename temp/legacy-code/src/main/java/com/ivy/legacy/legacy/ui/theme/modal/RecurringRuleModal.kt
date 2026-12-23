package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.IntervalType
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.forDisplay
import com.ivy.legacy.ivyWalletCtx
import com.ivy.ui.component.ConnectedChoice
import com.ivy.legacy.utils.capitalizeLocal
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.onScreenStart
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.groupedListItemColors
import com.ivy.ui.time.TimeFormatter
import java.time.LocalDateTime
import java.util.UUID

private const val IntervalDigits = 5

@Deprecated("Old design system. Use `:ivy-design` and Material3")
data class RecurringRuleModalData(
    val initialStartDate: LocalDateTime?,
    val initialIntervalN: Int?,
    val initialIntervalType: IntervalType?,
    val initialOneTime: Boolean = false,
    val id: UUID = UUID.randomUUID()
)

@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.RecurringRuleModal(
    modal: RecurringRuleModalData?,

    dismiss: () -> Unit,
    onRuleChanged: (LocalDateTime, oneTime: Boolean, Int?, IntervalType?) -> Unit,
) {
    val timeProvider = LocalTimeProvider.current
    var startDate by remember(modal) {
        mutableStateOf(modal?.initialStartDate ?: timeProvider.localNow())
    }
    var oneTime by remember(modal) {
        mutableStateOf(modal?.initialOneTime ?: false)
    }
    var intervalN by remember(modal) {
        mutableStateOf((modal?.initialIntervalN ?: 1).toString())
    }
    var intervalType by remember(modal) {
        mutableStateOf(modal?.initialIntervalType ?: IntervalType.MONTH)
    }
    val interval = intervalN.toIntOrNull()?.takeIf { it > 0 }

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSet(
                modifier = Modifier.testTag("recurringModalSet"),
                enabled = oneTime || interval != null,
                onClick = {
                    dismiss()
                    onRuleChanged(startDate, oneTime, interval ?: 1, intervalType)
                }
            )
        }
    ) {
        val rootView = LocalView.current
        onScreenStart {
            hideKeyboard(rootView)
        }

        ModalTitle(text = stringResource(R.string.plan_for))
        Spacer(Modifier.height(24.dp))

        val ivyContext = ivyWalletCtx()
        RecurringRuleFields(
            startDate = startDate,
            oneTime = oneTime,
            intervalN = intervalN,
            intervalType = intervalType,
            onOneTimeChange = { oneTime = it },
            onPickDate = {
                ivyContext.datePicker(initialDate = startDate.toLocalDate()) {
                    startDate = it.atTime(12, 0)
                }
            },
            onIntervalNChange = { intervalN = it },
            onIntervalTypeChange = { intervalType = it }
        )
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RecurringRuleFields(
    startDate: LocalDateTime,
    oneTime: Boolean,
    intervalN: String,
    intervalType: IntervalType,
    onOneTimeChange: (Boolean) -> Unit,
    onPickDate: () -> Unit,
    onIntervalNChange: (String) -> Unit,
    onIntervalTypeChange: (IntervalType) -> Unit,
) {
    val count = intervalN.toIntOrNull() ?: 1
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ConnectedChoice(
            options = listOf(false, true),
            selected = oneTime,
            onSelect = onOneTimeChange,
            label = { stringResource(if (it) R.string.one_time else R.string.multiple_times) }
        )

        GroupedListItem(
            modifier = Modifier.testTag("recurring_modal_pick_date"),
            index = 0,
            count = 1,
            onClick = onPickDate,
            colors = groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
            leading = {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = null
                )
            },
            overline = {
                Text(stringResource(if (oneTime) R.string.planned_for else R.string.starts_on))
            }
        ) {
            Text(
                text = with(LocalTimeFormatter.current) {
                    startDate.format(TimeFormatter.Style.DateOnly(includeWeekDay = true))
                },
                style = MaterialTheme.typography.bodyLargeEmphasized
            )
        }

        if (!oneTime) {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = intervalN,
                onValueChange = { text ->
                    onIntervalNChange(text.filter { it.isDigit() }.take(IntervalDigits))
                },
                label = { Text(text = stringResource(R.string.repeats_every_text)) },
                suffix = { Text(text = intervalType.forDisplay(count)) },
                isError = count == 0 || intervalN.isEmpty(),
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.tabularNumbers(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                )
            )
            ConnectedChoice(
                options = IntervalType.entries,
                selected = intervalType,
                onSelect = onIntervalTypeChange,
                label = { it.forDisplay(count).capitalizeLocal() }
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Preview
@Composable
private fun Preview_oneTime() {
    IvyWalletPreview {
        BoxWithConstraints(Modifier.padding(bottom = 48.dp)) {
            RecurringRuleModal(
                modal = RecurringRuleModalData(
                    initialStartDate = null,
                    initialIntervalN = null,
                    initialIntervalType = null,
                    initialOneTime = true
                ),
                dismiss = {},
                onRuleChanged = { _, _, _, _ -> }
            )
        }
    }
}

@Preview
@Composable
private fun Preview_multipleTimes() {
    IvyWalletPreview {
        BoxWithConstraints(Modifier.padding(bottom = 48.dp)) {
            RecurringRuleModal(
                modal = RecurringRuleModalData(
                    initialStartDate = null,
                    initialIntervalN = null,
                    initialIntervalType = null,
                    initialOneTime = false
                ),
                dismiss = {},
                onRuleChanged = { _, _, _, _ -> }
            )
        }
    }
}
