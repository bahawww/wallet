package com.ivy.legacy.notification

import com.ivy.ui.R
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class NotificationTextTest {
    private val locale = Locale("id", "ID")

    // Thursday, so that tomorrow is Saturday the 26th of the pictures of the spec
    private val today = LocalDate.parse("2026-12-25")

    private val strings = object : NotificationStrings {
        private val templates = mapOf(
            R.string.k3_notif_daily_title to "Udah catat hari %1\$s?",
            R.string.k3_common_pair to "%1\$s, %2\$s",
            R.string.k3_common_from_of to "%1\$s dari %2\$s",
            R.string.k3_notif_bill_due to "Harus dibayar %1\$s",
            R.string.k3_notif_budget to "Budget hampir habis",
            R.string.k3_notif_budget_over to "Budget over",
            R.string.k3_notif_budget_amount to "%1\$s, %2\$s dari %3\$s",
            R.string.k3_notif_backup_failed to "Auto backup gagal",
            R.string.k3_notif_backup_folder to "Foldernya hilang. Pilih lagi.",
            R.string.k3_notif_backup_space to "Cek sisa ruang. Nanti dicoba lagi.",
        )

        override fun get(id: Int, vararg args: Any): String =
            String.format(templates.getValue(id), *args)

        override fun billCount(count: Int): String = "$count tagihan"
    }

    private fun bill(
        name: String = "YouTube",
        currency: String = "IDR",
        amount: Double = 59_000.0,
        account: String? = "GoPay",
    ) = BillFacts(
        name = name,
        due = today.plusDays(1),
        today = today,
        amount = amount,
        currency = currency,
        baseCurrency = "IDR",
        account = account,
        locale = locale,
    )

    private fun budget(isOver: Boolean) = BudgetFacts(
        name = "Makan",
        spent = 1_280_000.0,
        limit = 1_500_000.0,
        isOver = isOver,
        currency = "IDR",
        locale = locale,
    )

    @Test
    fun `the daily reminder names the day and shows the same when locked`() {
        dailyText(strings, today, locale) shouldBe
            NotificationText("Udah catat hari Jumat?", null, null)
    }

    @Test
    fun `a short bill has name and date in the title`() {
        billText(strings, bill(), hideMoney = false) shouldBe NotificationText(
            title = "YouTube, Sabtu 26 Des",
            body = "59.000 dari GoPay",
            publicTitle = "Harus dibayar Sabtu 26 Des",
        )
    }

    @Test
    fun `with money hidden a short bill has no text`() {
        billText(strings, bill(), hideMoney = true).body shouldBe null
    }

    @Test
    fun `a long name moves into the text`() {
        val long = bill(name = "IndiHome 100 Mbps", amount = 385_000.0, account = "BCA")

        billText(strings, long, hideMoney = false) shouldBe NotificationText(
            title = "Harus dibayar Sabtu 26 Des",
            body = "IndiHome 100 Mbps, 385.000 dari BCA",
            publicTitle = "Harus dibayar Sabtu 26 Des",
        )
        billText(strings, long, hideMoney = true).body shouldBe "IndiHome 100 Mbps"
    }

    @Test
    fun `27 characters of name and date still fit into the title`() {
        // "Sabtu 26 Des" has 12
        billText(strings, bill(name = "a".repeat(15)), false).title shouldBe
            "${"a".repeat(15)}, Sabtu 26 Des"
        billText(strings, bill(name = "a".repeat(16)), false).title shouldBe
            "Harus dibayar Sabtu 26 Des"
    }

    @Test
    fun `a foreign currency is written in front of the amount`() {
        val foreign = bill(currency = "USD", amount = 5.0, account = "Jago")

        billText(strings, foreign, false).body shouldBe "USD 5,00 dari Jago"
    }

    @Test
    fun `the summary has the nearest date and the number of bills`() {
        billSummaryText(strings, today.plusDays(1), 2, today, locale) shouldBe NotificationText(
            title = "Harus dibayar Sabtu 26 Des",
            body = "2 tagihan",
            publicTitle = "Harus dibayar Sabtu 26 Des",
        )
    }

    @Test
    fun `a budget shows the title alone when locked`() {
        budgetText(strings, budget(isOver = false), hideMoney = false) shouldBe NotificationText(
            title = "Budget hampir habis",
            body = "Makan, 1.280.000 dari 1.500.000",
            publicTitle = "Budget hampir habis",
        )
        budgetText(strings, budget(isOver = true), hideMoney = true) shouldBe
            NotificationText("Budget over", "Makan", "Budget over")
    }

    @Test
    fun `a failed backup says why`() {
        backupText(strings, isFolderLost = true) shouldBe
            NotificationText("Auto backup gagal", "Foldernya hilang. Pilih lagi.", null)
        backupText(strings, isFolderLost = false).body shouldBe
            "Cek sisa ruang. Nanti dicoba lagi."
    }

    @Test
    fun `the picture of a bill is its logo, else the icon of its category`() {
        billPicture("YouTube", true, "kit_cat_car").res shouldBe R.drawable.kit_brand_youtube
        billPicture("Arisan", true, "kit_cat_car").res shouldBe R.drawable.kit_cat_car
        billPicture("Arisan", false, null).res shouldBe R.drawable.kit_cat_question
    }

    @Test
    fun `the picture of a budget of several categories is the budget`() {
        budgetPicture(true, "kit_cat_car").res shouldBe R.drawable.kit_cat_car
        budgetPicture(false, null).res shouldBe R.drawable.kit_budget
    }
}
