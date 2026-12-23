package com.ivy.ui.time.impl

import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class DatePickerConversionTest {
    private val original = TimeZone.getDefault()

    @Before
    fun setup() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(original)
    }

    @Test
    fun `picked day does not shift west of UTC`() {
        val date = LocalDate.of(2026, 3, 1)

        pickerMillisToLocalDate(date.toPickerMillis()) shouldBe date
        // Midnight UTC, as the Material picker reports it
        pickerMillisToLocalDate(1_772_323_200_000) shouldBe date
    }

    @Test
    fun `range includes both limits`() {
        val range = LocalDateRange(min = LocalDate.of(2026, 3, 1), max = LocalDate.of(2026, 3, 5))

        range.isSelectableDate(LocalDate.of(2026, 2, 28).toPickerMillis()) shouldBe false
        range.isSelectableDate(LocalDate.of(2026, 3, 1).toPickerMillis()) shouldBe true
        range.isSelectableDate(LocalDate.of(2026, 3, 5).toPickerMillis()) shouldBe true
        range.isSelectableDate(LocalDate.of(2026, 3, 6).toPickerMillis()) shouldBe false
    }
}
