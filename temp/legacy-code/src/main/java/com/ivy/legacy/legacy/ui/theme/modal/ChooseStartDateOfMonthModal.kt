package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.IvyWalletPreview
import com.ivy.ui.R

private const val DAYS = 31
private const val DaysInRow = 7

@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.ChooseStartDateOfMonthModal(
    visible: Boolean,
    selectedStartDateOfMonth: Int,

    dismiss: () -> Unit,
    onStartDateOfMonthSelected: (Int) -> Unit,
) {
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = { }
    ) {
        ModalTitle(text = stringResource(R.string.choose_start_date_of_month))
        DayGrid(
            selectedDay = selectedStartDateOfMonth,
            onSelect = {
                onStartDateOfMonthSelected(it)
                dismiss()
            }
        )
    }
}

@Composable
internal fun DayGrid(
    selectedDay: Int,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 16.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        (1..DAYS).chunked(DaysInRow).forEach { days ->
            Row(modifier = Modifier.fillMaxWidth()) {
                days.forEach { day ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        DayCell(
                            day = day,
                            selected = day == selectedDay,
                            onClick = { onSelect(day) }
                        )
                    }
                }
                repeat(DaysInRow - days.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayCell(
    day: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .padding(2.dp)
            .clip(if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape)
            .background(if (selected) colors.primary else colors.surfaceContainerHigh)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            style = if (selected) {
                MaterialTheme.typography.titleMediumEmphasized.tabularNumbers()
            } else {
                MaterialTheme.typography.bodyLarge.tabularNumbers()
            },
            color = if (selected) colors.onPrimary else colors.onSurface,
            maxLines = 1
        )
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        ChooseStartDateOfMonthModal(
            visible = true,
            selectedStartDateOfMonth = 1,
            dismiss = {}
        ) {
        }
    }
}
