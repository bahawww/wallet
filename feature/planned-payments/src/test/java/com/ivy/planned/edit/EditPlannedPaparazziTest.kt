package com.ivy.planned.edit

import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.navigation.EditPlannedScreen
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class EditPlannedPaparazziTest(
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
        Locale.setDefault(Locale.forLanguageTag("id"))
        hideZeroDecimalsOfIdr = true
        paparazzi.unsafeUpdateConfig(deviceConfig = phone)
    }

    @After
    fun tearDown() {
        Locale.setDefault(Locale.US)
        hideZeroDecimalsOfIdr = false
    }

    @Test
    fun `new planned payment`() = screen(isNew = true)

    @Test
    fun `edit planned payment`() = screen(isNew = false)

    /** 360 dp wide. */
    @Test
    fun `edit planned payment on a small screen with large text`() {
        paparazzi.unsafeUpdateConfig(
            deviceConfig = phone.copy(screenWidth = 720, screenHeight = 1560, fontScale = 1.3f)
        )
        screen(isNew = false)
    }

    private fun screen(isNew: Boolean) = snapshot(theme) {
        IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
            CompositionLocalProvider(LocalTimeProvider provides Clock) {
                PlannedInput(
                    screen = EditPlannedScreen(
                        plannedPaymentRuleId = if (isNew) null else UUID(0, 1),
                        type = TransactionType.EXPENSE
                    ),
                    type = TransactionType.EXPENSE,
                    state = if (isNew) New else Internet,
                    onEvent = {}
                )
            }
        }
    }

    private companion object {
        val Bca = Account(name = "BCA", color = 0, currency = "IDR", icon = "bank")
        val Bills = category("Tagihan", "bills")
        val New = EditPlannedScreenState(
            isLoading = false,
            oneTime = false,
            startDate = null,
            intervalN = null,
            intervalType = null,
            title = null,
            currency = "IDR",
            baseCurrency = "IDR",
            description = null,
            category = null,
            account = Bca,
            amount = 0.0,
            transactionType = TransactionType.EXPENSE,
            categories = persistentListOf(
                category("Makan", "restaurant"),
                category("Belanja", "shopping"),
                Bills,
                category("Transport", "transport"),
                category("Hiburan", "atom"),
            ),
            accounts = persistentListOf(Bca),
        )
        val Internet = New.copy(
            startDate = LocalDateTime.of(2027, 1, 5, 12, 0),
            intervalN = 1,
            intervalType = IntervalType.MONTH,
            title = "IndiHome",
            category = Bills,
            amount = 385_000.0,
        )

        fun category(name: String, icon: String) = Category(
            name = NotBlankTrimmedString.unsafe(name),
            color = ColorInt(0),
            icon = IconAsset.unsafe(icon),
            id = CategoryId(UUID.nameUUIDFromBytes(name.toByteArray())),
            orderNum = 0.0,
        )

        object Clock : TimeProvider {
            private val Now: LocalDateTime = LocalDateTime.of(2026, 12, 24, 17, 20)

            override fun getZoneId(): ZoneId = ZoneOffset.UTC
            override fun utcNow(): Instant = Now.toInstant(ZoneOffset.UTC)
            override fun localNow(): LocalDateTime = Now
            override fun localDateNow(): LocalDate = Now.toLocalDate()
            override fun localTimeNow(): LocalTime = Now.toLocalTime()
        }
    }
}
