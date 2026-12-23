package com.ivy.wallet.ui.theme.modal

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.data.model.IntervalType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.LastNTimeRange
import com.ivy.legacy.data.model.Month.Companion.monthsList
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.forDisplay
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.capitalizeLocal
import com.ivy.legacy.utils.formatDateOnlyWithYear
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.groupedListItemColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.UUID

private const val MonthsInRow = 4
private const val MaxLastNDigits = 4

@Deprecated("Old design system. Use `:ivy-design` and Material3")
data class ChoosePeriodModalData(
    val id: UUID = UUID.randomUUID(),
    val period: TimePeriod
)

/** A preset and a month apply at once. A custom period applies with the button. */
@SuppressLint("ComposeModifierMissing")
@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.ChoosePeriodModal(
    modal: ChoosePeriodModalData?,

    dismiss: () -> Unit,
    // False for a screen with its own period, so a pick doesn't change the Home period
    updateSharedPeriod: Boolean = true,
    onPeriodSelected: (TimePeriod) -> Unit
) {
    // The sheet still shows its content while it slides out
    var lastModal by remember { mutableStateOf(modal) }
    if (modal != null && modal != lastModal) lastModal = modal
    var period by remember(lastModal) { mutableStateOf(lastModal?.period ?: TimePeriod()) }

    val ivyContext = ivyWalletCtx()
    val apply = { selected: TimePeriod ->
        period = selected
        if (updateSharedPeriod) ivyContext.updateSelectedPeriodInMemory(selected)
        dismiss()
        onPeriodSelected(selected)
    }

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSet(
                enabled = period.isValid(),
                onClick = { apply(period) }
            )
        }
    ) {
        PeriodPicker(
            period = period,
            startDayOfMonth = ivyContext.startDayOfMonth,
            onPick = apply,
            onEdit = { period = it }
        )
    }
}

@Composable
internal fun PeriodPicker(
    period: TimePeriod,
    startDayOfMonth: Int,
    onPick: (TimePeriod) -> Unit,
    onEdit: (TimePeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Spacer(Modifier.height(8.dp))
        ModalTitle(text = stringResource(R.string.time_period))
        Spacer(Modifier.height(16.dp))
        Presets(period = period, startDayOfMonth = startDayOfMonth, onPick = onPick)
        Spacer(Modifier.height(16.dp))
        Months(period = period, onPick = onPick)
        CustomRange(range = period.fromToRange) { onEdit(TimePeriod(fromToRange = it)) }
        LastN(range = period.lastNRange) { onEdit(TimePeriod(lastNRange = it)) }
        Spacer(Modifier.height(24.dp))
    }
}

@Suppress("MagicNumber")
@Composable
private fun Presets(
    period: TimePeriod,
    startDayOfMonth: Int,
    onPick: (TimePeriod) -> Unit
) {
    val timeProvider = LocalTimeProvider.current
    val thisMonth = remember(startDayOfMonth) { TimePeriod.currentMonth(startDayOfMonth) }
    val lastN = listOf(
        R.string.last_7_days to LastNTimeRange(7, IntervalType.DAY),
        R.string.last_4_weeks to LastNTimeRange(4, IntervalType.WEEK),
        R.string.last_6_months to LastNTimeRange(6, IntervalType.MONTH),
        R.string.last_12_months to LastNTimeRange(12, IntervalType.MONTH),
    )
    FlowRow(
        modifier = Modifier.padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Preset(
            text = stringResource(R.string.this_month),
            selected = period == thisMonth
        ) { onPick(thisMonth) }
        lastN.forEach { (label, range) ->
            Preset(
                text = stringResource(label).capitalizeLocal(),
                selected = period.lastNRange == range
            ) { onPick(TimePeriod(lastNRange = range)) }
        }
        Preset(
            text = stringResource(R.string.all_time),
            selected = period.fromToRange?.isAllTime(timeProvider) == true
        ) { onPick(TimePeriod(fromToRange = FromToTimeRange.allTime(timeProvider))) }
    }
}

@Composable
private fun Preset(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Months(
    period: TimePeriod,
    onPick: (TimePeriod) -> Unit
) {
    val today = LocalTimeProvider.current.localDateNow()
    val selectedYear = period.year ?: today.year
    var year by remember(selectedYear) { mutableIntStateOf(selectedYear) }

    Row(
        modifier = Modifier.padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = "$year",
            style = MaterialTheme.typography.titleLargeEmphasized
        )
        IconButton(onClick = { year-- }, shapes = IconButtonDefaults.shapes()) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.previous_period)
            )
        }
        IconButton(onClick = { year++ }, shapes = IconButtonDefaults.shapes()) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.next_period)
            )
        }
    }
    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        monthsList().chunked(MonthsInRow).forEach { months ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                months.forEach { month ->
                    MonthButton(
                        modifier = Modifier.weight(1f),
                        monthValue = month.monthValue,
                        description = "${month.name} $year",
                        selected = period.month?.monthValue == month.monthValue && selectedYear == year,
                        isToday = today.monthValue == month.monthValue && today.year == year,
                        onClick = { onPick(TimePeriod(month = month, year = year)) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonthButton(
    monthValue: Int,
    description: String,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    ToggleButton(
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                role = Role.RadioButton
                contentDescription = description
            },
        checked = selected,
        onCheckedChange = { onClick() },
        contentPadding = PaddingValues(horizontal = 4.dp),
        colors = ToggleButtonDefaults.colors(
            containerColor = scheme.surfaceContainerHigh,
            contentColor = if (isToday) scheme.primary else scheme.onSurface
        )
    ) {
        Text(
            modifier = Modifier.clearAndSetSemantics {},
            text = java.time.Month.of(monthValue)
                .getDisplayName(TextStyle.SHORT_STANDALONE, LocalConfiguration.current.locales[0])
                .capitalizeLocal(),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CustomRange(
    range: FromToTimeRange?,
    onChange: (FromToTimeRange?) -> Unit
) {
    val converter = LocalTimeConverter.current
    // All time is a preset, so its technical end date is not a date that the user picked
    val custom = range?.takeUnless { it.isAllTime(LocalTimeProvider.current) }
    val from = with(converter) { custom?.from?.toLocalDateTime() }?.toLocalDate()
    val to = with(converter) { custom?.to?.toLocalDateTime() }?.toLocalDate()
    val change = { newFrom: LocalDate?, newTo: LocalDate? ->
        onChange(
            if (newFrom == null && newTo == null) {
                null
            } else {
                with(converter) {
                    FromToTimeRange(
                        from = newFrom?.atStartOfDay()?.toUTC(),
                        to = newTo?.endOfDay()?.toUTC()
                    )
                }
            }
        )
    }

    GroupTitle(
        modifier = Modifier.padding(horizontal = 8.dp),
        text = stringResource(R.string.custom_range)
    )
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        DateRow(
            index = 0,
            label = stringResource(R.string.from),
            date = from,
            maxDate = to
        ) { change(it, to) }
        DateRow(
            index = 1,
            label = stringResource(R.string.to),
            date = to,
            minDate = from
        ) { change(from, it) }
    }
}

private fun LocalDate.endOfDay(): LocalDateTime = plusDays(1).atStartOfDay().minusNanos(1)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DateRow(
    index: Int,
    label: String,
    date: LocalDate?,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    onChange: (LocalDate?) -> Unit
) {
    val ivyContext = ivyWalletCtx()
    GroupedListItem(
        index = index,
        count = 2,
        colors = groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
        onClick = {
            ivyContext.datePicker(
                minDate = minDate,
                maxDate = maxDate,
                initialDate = date,
                onDatePicked = onChange
            )
        },
        leading = {
            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null
            )
        },
        trailing = date?.let {
            {
                IconButton(onClick = { onChange(null) }, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.clear_date)
                    )
                }
            }
        },
        overline = { Text(label) }
    ) {
        Text(
            text = date?.formatDateOnlyWithYear() ?: stringResource(R.string.add_date),
            color = if (date != null) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LastN(
    range: LastNTimeRange?,
    onChange: (LastNTimeRange?) -> Unit
) {
    var number by remember { mutableStateOf("${range?.periodN ?: 1}") }
    var unit by remember { mutableStateOf(range?.periodType ?: IntervalType.MONTH) }
    val periodN = number.toIntOrNull() ?: 0

    GroupTitle(
        modifier = Modifier.padding(horizontal = 8.dp),
        text = stringResource(R.string.in_the_last)
    )
    Column(
        modifier = Modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = number,
            onValueChange = { text ->
                number = text.filter(Char::isDigit).take(MaxLastNDigits)
                val n = number.toIntOrNull() ?: 0
                onChange(LastNTimeRange(n, unit).takeIf { n > 0 })
            },
            suffix = { Text(unit.forDisplay(periodN)) },
            isError = periodN == 0,
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            val units = IntervalType.entries
            units.forEachIndexed { index, type ->
                ToggleButton(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton },
                    checked = range?.periodType == type,
                    onCheckedChange = {
                        unit = type
                        if (periodN == 0) number = "1"
                        onChange(LastNTimeRange(periodN.coerceAtLeast(1), type))
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        units.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                ) {
                    Text(
                        text = type.forDisplay(periodN).capitalizeLocal(),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
