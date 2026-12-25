package com.ivy.importdata.csv.domain

import com.ivy.base.model.TransactionType
import com.ivy.importdata.csv.DateMetadata
import com.ivy.importdata.csv.TrnTypeMetadata
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime
import org.junit.Test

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

    @Test
    fun `an ISO date with a space before the time is read in either date order`() {
        for (order in DateMetadata.entries) {
            parseDate("2020-01-05 10:15:30", order) shouldBe
                LocalDateTime.of(2020, 1, 5, 10, 15, 30)
        }
    }

    @Test
    fun `a transaction type label can have spaces and symbols`() {
        val labels = TrnTypeMetadata(income = "Money in", expense = "(-) Out", transfer = " ")

        parseTransactionType("Money in", labels) shouldBe TransactionType.INCOME
        parseTransactionType("(-) Out", labels) shouldBe TransactionType.EXPENSE
        parseTransactionType("Other", labels) shouldBe null
    }

    @Test
    fun `every multiplier the screen can show is applied`() {
        parseAmount("5000000", -100_000) shouldBe 50.0
        parseAmount("5", 100_000) shouldBe 500_000.0
        parseAmount("1250", -100) shouldBe 12.5
        parseAmount("5", 1) shouldBe 5.0
    }
}
