package com.ivy.transaction

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.EditTransactionScreen
import com.ivy.transaction.EntryFixture.toDollar
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.ui.time.TimeFormatter
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class EditTransactionPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    /** The size of the mockup, 412 x 892 dp. */
    private val phone = DeviceConfig.PIXEL_6_PRO.copy(
        screenWidth = 824,
        screenHeight = 1784,
        density = Density.XHIGH,
        xdpi = 320,
        ydpi = 320,
        locale = "in"
    )

    @Before
    fun setup() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        paparazzi.unsafeUpdateConfig(deviceConfig = phone)
    }

    @After
    fun tearDown() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun `expense`() = detail(EntryFixture.Meal)

    @Test
    fun `transfer`() = detail(EntryFixture.Transfer)

    @Test
    fun `transfer to another currency with a fee`() =
        detail(EntryFixture.Transfer.copy(fee = 2_500.0).toDollar())

    @Test
    fun `planned payment with a long name`() = detail(EntryFixture.LongDue)

    @Test
    fun `expense on a small screen with large text`() {
        smallPhone(fontScale = 1.3f)
        detail(EntryFixture.Meal.copy(description = "Nasi campur dan es teh manis"))
    }

    @Test
    fun `transfer to another currency on a small screen with large text`() {
        smallPhone(fontScale = 1.3f)
        detail(EntryFixture.Transfer.toDollar())
    }

    @Test
    fun `transaction that still loads`() = detail(null)

    private val appTheme get() = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT

    /** 360 dp wide. */
    private fun smallPhone(height: Int = 1560, fontScale: Float = 1f) = paparazzi.unsafeUpdateConfig(
        deviceConfig = phone.copy(screenWidth = 720, screenHeight = height, fontScale = fontScale)
    )

    private fun detail(state: EditTransactionViewState?) = screen {
        EntryDetail(
            screen = EditTransactionScreen(UUID(0, 1), TransactionType.EXPENSE),
            state = state,
            onEvent = {}
        )
    }

    private fun screen(content: @Composable BoxWithConstraintsScope.() -> Unit) = snapshot(theme) {
        IvyWalletPreview(appTheme) {
            CompositionLocalProvider(
                LocalTimeProvider provides EntryFixture.Clock,
                LocalTimeConverter provides StandardTimeConverter(EntryFixture.Clock),
                LocalTimeFormatter provides DayTimeFormatter(LocalTimeFormatter.current)
            ) {
                content()
            }
        }
    }
}

/** The device of the tests uses the 12-hour clock, a phone in Indonesian the 24-hour clock. */
private class DayTimeFormatter(formatter: TimeFormatter) : TimeFormatter by formatter {
    override fun LocalTime.format(): String = format(DateTimeFormatter.ofPattern("HH:mm"))
}
