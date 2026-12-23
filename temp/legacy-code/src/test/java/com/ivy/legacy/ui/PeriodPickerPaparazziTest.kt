package com.ivy.legacy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.data.model.IntervalType
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.LastNTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.ui.theme.modal.PeriodPicker
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(TestParameterInjector::class)
class PeriodPickerPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    // A year in the past, so the image does not depend on the day of the run
    @Test
    fun month() = snapshotOf(TimePeriod(month = Month(3, "March"), year = 2020))

    @Test
    fun `custom range on a small screen`() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.NEXUS_5.copy(fontScale = 1.3f))
        snapshotOf(
            TimePeriod(
                year = 2020,
                fromToRange = FromToTimeRange(
                    from = Instant.parse("2020-03-05T12:00:00Z"),
                    to = Instant.parse("2020-04-07T12:00:00Z")
                )
            )
        )
    }

    @Test
    fun `last n`() = snapshotOf(
        TimePeriod(year = 2020, lastNRange = LastNTimeRange(3, IntervalType.WEEK))
    )

    private fun snapshotOf(period: TimePeriod) = snapshot(theme) {
        IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                PeriodPicker(period = period, startDayOfMonth = 1, onPick = {}, onEdit = {})
            }
        }
    }
}
