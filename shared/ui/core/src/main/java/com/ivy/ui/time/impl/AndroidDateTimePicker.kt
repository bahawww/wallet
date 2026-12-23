package com.ivy.ui.time.impl

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

@Stable
@Singleton
class AndroidDateTimePicker @Inject constructor(
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : DateTimePicker {
    private var datePickerViewState by mutableStateOf<DatePickerViewState?>(null)
    private var timePickerViewState by mutableStateOf<TimePickerViewState?>(null)

    @Composable
    override fun Content() {
        datePickerViewState?.let { DatePicker(it) }
        timePickerViewState?.let { TimePicker(it) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun DatePicker(viewState: DatePickerViewState) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = viewState.initialDate?.toPickerMillis(),
            selectableDates = remember(viewState) {
                LocalDateRange(min = viewState.minDate, max = viewState.maxDate)
            }
        )
        DatePickerDialog(
            onDismissRequest = { datePickerViewState = null },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        datePickerViewState = null
                        pickerState.selectedDateMillis
                            ?.let(::pickerMillisToLocalDate)
                            ?.let(viewState.onDatePicked)
                    }
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerViewState = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun TimePicker(viewState: TimePickerViewState) {
        val time = viewState.initialTime ?: timeProvider.localNow().toLocalTime()
        val pickerState = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
        )
        TimePickerDialog(
            onDismissRequest = { timePickerViewState = null },
            title = { TimePickerDialogDefaults.Title(TimePickerDisplayMode.Picker) },
            confirmButton = {
                TextButton(
                    onClick = {
                        timePickerViewState = null
                        viewState.onTimePicked(
                            LocalTime.of(pickerState.hour, pickerState.minute)
                        )
                    }
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { timePickerViewState = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        ) {
            TimePicker(state = pickerState)
        }
    }

    override fun pickDate(initialDate: Instant?, onDatePick: (LocalDate) -> Unit) {
        pickLocalDate(
            initialDate = initialDate?.let { with(timeConverter) { it.toLocalDate() } }
                ?: timeProvider.localDateNow(),
            onDatePick = onDatePick
        )
    }

    override fun pickLocalDate(
        initialDate: LocalDate?,
        minDate: LocalDate?,
        maxDate: LocalDate?,
        onDatePick: (LocalDate) -> Unit
    ) {
        datePickerViewState = DatePickerViewState(
            initialDate = initialDate,
            minDate = minDate,
            maxDate = maxDate,
            onDatePicked = onDatePick
        )
    }

    override fun pickTime(initialTime: LocalTime?, onTimePick: (LocalTime) -> Unit) {
        timePickerViewState = TimePickerViewState(
            initialTime = initialTime,
            onTimePicked = onTimePick
        )
    }

    @Immutable
    data class DatePickerViewState(
        val initialDate: LocalDate?,
        val minDate: LocalDate?,
        val maxDate: LocalDate?,
        val onDatePicked: (LocalDate) -> Unit
    )

    @Immutable
    data class TimePickerViewState(
        val initialTime: LocalTime?,
        val onTimePicked: (LocalTime) -> Unit
    )
}

// The Material date picker always works in UTC midnights, whatever the device time zone is.
internal fun LocalDate.toPickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun pickerMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
internal class LocalDateRange(
    private val min: LocalDate?,
    private val max: LocalDate?
) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = pickerMillisToLocalDate(utcTimeMillis)
        return (min == null || date >= min) && (max == null || date <= max)
    }

    override fun isSelectableYear(year: Int): Boolean =
        (min == null || year >= min.year) && (max == null || year <= max.year)
}
