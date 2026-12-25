package com.ivy.reports

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.util.UUID
import org.junit.Test

class FilterPartTest {
    private val cash = Account(name = "Cash", color = 0)
    private val bank = Account(name = "Bank", color = 0)
    private val food = Category(
        name = NotBlankTrimmedString.unsafe("Food"),
        color = ColorInt(0),
        icon = null,
        id = CategoryId(UUID.randomUUID()),
        orderNum = 0.0
    )
    private val accounts = listOf(cash, bank)
    private val categories = listOf(food)
    private val everything = ReportFilter.everything("USD", TimePeriod(year = 2020), accounts, categories)

    @Test
    fun `a report of everything has no chips`() {
        everything.toDraft(accounts, categories).parts() shouldBe emptyList()
    }

    @Test
    fun `a draft without a choice is a report of everything`() {
        everything.toDraft(accounts, categories).toFilter(accounts, categories) shouldBe everything
    }

    @Test
    fun `chips are in the order of the filter sheet`() {
        val draft = everything.toDraft(accounts, categories).copy(
            includeKeywords = listOf("coffee"),
            minAmount = 5.0
        )
            .toggled(FilterPart.InAccount(bank))
            .toggled(FilterPart.InCategory(food))
            .toggled(FilterPart.OfType(TransactionType.EXPENSE))

        draft.parts() shouldBe listOf(
            FilterPart.OfType(TransactionType.EXPENSE),
            FilterPart.InCategory(food),
            FilterPart.InAccount(bank),
            FilterPart.MinAmount(5.0),
            FilterPart.Keyword("coffee", excluded = false)
        )
    }

    @Test
    fun `a second tap removes every kind of filter`() {
        val draft = everything.toDraft(accounts, categories).copy(
            minAmount = 1.0,
            maxAmount = 9.0,
            includeKeywords = listOf("coffee"),
            excludeKeywords = listOf("office"),
            countsTransfers = true
        ).toggled(FilterPart.InAccount(cash))

        draft.parts().fold(draft) { left, part -> left.toggled(part) }.parts() shouldBe emptyList()
    }

    @Test
    fun `counted transfers are no filter when there are none`() {
        val draft = everything.toDraft(accounts, categories).copy(
            trnTypes = listOf(TransactionType.EXPENSE),
            countsTransfers = true
        )

        draft.parts() shouldBe listOf(FilterPart.OfType(TransactionType.EXPENSE))
    }

    @Test
    fun `swapped amounts mean the same`() {
        val filter = everything.copy(minAmount = 9.0, maxAmount = 1.0).toFilter(accounts, categories)

        filter.minAmount shouldBe 1.0
        filter.maxAmount shouldBe 9.0
    }

    @Test
    fun `the total is named after what it adds up`() {
        fun kind(income: Int, expenses: Int, transferred: Int = 0) =
            reportTotal(BigDecimal(income), BigDecimal(expenses), BigDecimal(transferred))

        kind(0, 0) shouldBe ReportTotal.Nothing
        kind(10, 0) shouldBe ReportTotal(ReportTotal.Kind.Income, 10.0)
        kind(0, 4) shouldBe ReportTotal(ReportTotal.Kind.Expenses, 4.0)
        kind(10, 14) shouldBe ReportTotal(ReportTotal.Kind.Difference, -4.0)
        kind(0, 0, 7) shouldBe ReportTotal(ReportTotal.Kind.Transfers, 7.0)
        kind(0, 4, 7) shouldBe ReportTotal(ReportTotal.Kind.Expenses, 4.0)
    }
}
