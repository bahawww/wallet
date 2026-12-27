package com.ivy.legacy.data

import arrow.core.None
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.model.IntervalType
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.LastNTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.filterOverdueLegacy
import com.ivy.legacy.data.model.filterUpcomingLegacy
import com.ivy.legacy.domain.pure.transaction.LegacyTrnDateDividers
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class PeriodTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val timeProvider = mockk<TimeProvider>()
    private val timeConverter = StandardTimeConverter(timeProvider)

    @Before
    fun setup() {
        appContext = mockk(relaxed = true)
        mockkStatic("com.ivy.legacy.utils.DateExtKt")
        now("2026-12-23T15:00")
    }

    @After
    fun tearDown() = unmockkAll()

    private fun local(dateTime: String): Instant = LocalDateTime.parse(dateTime).atZone(zone).toInstant()

    private fun now(dateTime: String) {
        val localNow = LocalDateTime.parse(dateTime)
        every { dateNowLocal() } returns localNow.toLocalDate()
        every { timeProvider.getZoneId() } returns zone
        every { timeProvider.localNow() } returns localNow
        every { timeProvider.localDateNow() } returns localNow.toLocalDate()
        every { timeProvider.utcNow() } returns localNow.atZone(zone).toInstant()
    }

    private fun currentRange(startDay: Int) =
        TimePeriod.currentMonth(startDay).toRange(startDay, timeConverter, timeProvider)

    @Test
    fun `current month with start day 31 contains the last day of a shorter month`() {
        now("2026-11-30T12:00")

        val range = currentRange(startDay = 31)

        range.from shouldBe local("2026-11-30T00:00")
        range.includes(timeProvider.utcNow()) shouldBe true
    }

    @Test
    fun `current month with a custom start day has no gap in its last second`() {
        currentRange(startDay = 10).includes(local("2027-01-09T23:59:59.500")) shouldBe true
    }

    @Test
    fun `a month of another year has a short name in every language`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.TAIWAN)
            val period = TimePeriod(month = Month(1, "一月"), year = 2025)

            period.toDisplayShort(1, timeConverter, timeProvider, mockk()) shouldBe "1月 2025"
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `a new start day selects the current month again`() {
        val context = IvyWalletCtx()
        context.initSelectedPeriodInMemory(startDayOfMonth = 1)

        context.setStartDayOfMonth(25)

        context.selectedPeriod.month?.monthValue shouldBe 11
    }

    @Test
    fun `range includes its bounds`() {
        val range = FromToTimeRange(from = local("2026-12-01T00:00"), to = local("2026-12-31T00:00"))

        range.includes(range.from!!) shouldBe true
        range.includes(range.to!!) shouldBe true
    }

    @Test
    fun `payment due earlier today is upcoming`() {
        val range = currentRange(startDay = 1)
        val dueDate = local("2026-12-23T10:00")

        (dueDate >= range.upcomingFrom(timeProvider)) shouldBe true
        (dueDate <= range.overdueTo(timeProvider)) shouldBe false
    }

    @Test
    fun `payment due at midnight today is upcoming and not overdue`() {
        now("2026-12-23T15:00:00.500")
        val due = listOf(transaction().copy(dueDate = local("2026-12-23T00:00")))

        due.filterUpcomingLegacy(timeProvider) shouldBe due
        due.filterOverdueLegacy(timeProvider) shouldBe emptyList()
    }

    @Test
    fun `history more than 68 years long is sorted by newest first`() = runTest {
        val history: List<TransactionHistoryItem> = LegacyTrnDateDividers.transactionsWithDateDividers(
            transactions = listOf("2026-12-23T10:00", "1950-01-01T10:00").map {
                transaction().copy(dateTime = local(it))
            },
            baseCurrencyCode = "USD",
            timeConverter = timeConverter,
            getAccount = { null },
            exchange = { _, _ -> None }
        )

        history.filterIsInstance<TransactionHistoryDateDivider>().map { it.date } shouldBe
            listOf(LocalDate.parse("2026-12-23"), LocalDate.parse("1950-01-01"))
    }

    private fun transaction() = Transaction(
        accountId = UUID.randomUUID(),
        type = TransactionType.EXPENSE,
        amount = 1.0.toBigDecimal(),
    )

    private fun lastRange(periodN: Int, type: IntervalType, startDay: Int = 1) =
        TimePeriod(lastNRange = LastNTimeRange(periodN, type))
            .toRange(startDay, timeConverter, timeProvider)

    @Test
    fun `the last days and weeks are whole days until the end of today`() {
        val days = lastRange(7, IntervalType.DAY)

        days.from shouldBe local("2026-12-17T00:00")
        days.to shouldBe local("2026-12-23T23:59:59.999999999")
        lastRange(4, IntervalType.WEEK).from shouldBe local("2026-11-26T00:00")
    }

    @Test
    fun `the last months and years begin where a period begins`() {
        lastRange(6, IntervalType.MONTH).from shouldBe local("2026-07-01T00:00")
        lastRange(6, IntervalType.MONTH, startDay = 25).from shouldBe local("2026-06-25T00:00")
        lastRange(1, IntervalType.YEAR).from shouldBe local("2026-01-01T00:00")
    }
}
