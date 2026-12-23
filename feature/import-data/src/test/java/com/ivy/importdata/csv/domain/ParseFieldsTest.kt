package com.ivy.importdata.csv.domain

import com.ivy.importdata.csv.DateMetadata
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDateTime

class ParseFieldsTest {
    @Test
    fun `decimal comma amounts keep their value`() {
        parseAmount("12,50", 1) shouldBe 12.5
        parseAmount("-1.234,50 EUR", 1) shouldBe 1234.5
        parseAmount("Rs. 500", 1) shouldBe 500.0
        parseAmount("1 234.50", 1) shouldBe 1234.5
    }

    @Test
    fun `switching the date order takes effect`() {
        parseDate("01/02/2020", DateMetadata.DateFirst)

        parseDate("01/02/2020 10:00:00", DateMetadata.DateFirst)
        parseDate("01/02/2020 10:00:00", DateMetadata.MonthFirst) shouldBe
            LocalDateTime.of(2020, 1, 2, 10, 0)
    }

    @Test
    fun `single digit days and months are read`() {
        parseDate("1/2/2020", DateMetadata.DateFirst) shouldBe LocalDateTime.of(2020, 2, 1, 0, 0)
        parseDate("1/2/2020", DateMetadata.MonthFirst) shouldBe LocalDateTime.of(2020, 1, 2, 0, 0)
        parseDate("3-4-2020 9:05", DateMetadata.DateFirst) shouldBe
            LocalDateTime.of(2020, 4, 3, 9, 5)
    }

    @Test
    fun `ISO dates as Wallet exports them are read in either date order`() {
        for (order in DateMetadata.entries) {
            parseDate("2020-01-02T10:15:30", order) shouldBe
                LocalDateTime.of(2020, 1, 2, 10, 15, 30)
            parseDate("2020-01-02T10:15:30.5", order) shouldBe
                LocalDateTime.of(2020, 1, 2, 10, 15, 30, 500_000_000)
            parseDate("2020-01-02", order) shouldBe LocalDateTime.of(2020, 1, 2, 0, 0)
        }
    }

    @Test
    fun `an unreadable date is not guessed`() {
        parseDate("someday", DateMetadata.DateFirst) shouldBe null
    }
}
