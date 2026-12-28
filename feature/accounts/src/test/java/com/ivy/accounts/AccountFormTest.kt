package com.ivy.accounts

import androidx.compose.ui.graphics.toArgb
import com.ivy.ui.kit.KitCardColors
import com.ivy.ui.kit.kitBankOf
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.Test

private const val Red = 0
private const val Green = 2
private const val Purple = 5

class AccountFormTest {
    private val blank = formOf(stored = null, baseCurrency = "IDR")
    private val rates = mapOf("USD" to 1 / 16_700.0)

    private fun color(index: Int): Int = KitCardColors[index].card.toArgb()

    private fun stored(
        name: String = "BCA",
        color: Int = 0xFF0060AF.toInt(),
        icon: String? = "bank",
        currency: String = "IDR",
        balance: Double? = 8_465_500.0,
        savedType: AccountType? = null,
    ) = StoredAccount(
        id = UUID.randomUUID(),
        name = name,
        color = color,
        icon = icon,
        currency = currency,
        balance = balance,
        isInTotal = true,
        savedType = savedType,
    )

    @Test
    fun `a brand brings its color, type and icon and loses them with a letter`() {
        val typed = blank.named("ovo")

        typed.cardColor(null, emptyList()).brand shouldBe true
        typed.cardColor(null, emptyList()).card shouldBe kitBankOf("OVO")!!.card
        ringOf(typed.cardColor(null, emptyList())) shouldBe null
        typed.type(null) shouldBe AccountType.Ewallet
        typed.icon(null) shouldBe "kit_cat_dompet"

        val shorter = typed.named("ov")

        shorter.cardColor(null, emptyList()) shouldBe KitCardColors[Purple]
        shorter.type(null) shouldBe AccountType.Bank
        shorter.icon(null) shouldBe "kit_cat_bank"
    }

    @Test
    fun `a second account of a bank gets a number and keeps the color`() {
        val draft = blank.named("BCA").draft(null, listOf("bca" to 0))

        draft.name shouldBe "BCA 2"
        draft.isRenamed shouldBe true
        draft.color shouldBe kitBankOf("BCA")!!.card.toArgb()
    }

    @Test
    fun `the number counts on and leaves the name at 20 letters`() {
        uniqueName("BCA", listOf("BCA", "BCA 2")) shouldBe "BCA 3"
        uniqueName("Rekening gaji kantor", listOf("rekening gaji kantor")) shouldBe
            "Rekening gaji kan 2"
    }

    @Test
    fun `a new account takes the first color that is free`() {
        blank.cardColor(null, emptyList()) shouldBe KitCardColors[Purple]
        blank.cardColor(null, listOf("A" to color(Purple))) shouldBe KitCardColors[Green]
        blank.cardColor(null, KitCardColors.indices.map { "A" to color(it) }) shouldBe
            KitCardColors[Purple]
    }

    @Test
    fun `a picked color stays on a brand until it is tapped again`() {
        val picked = blank.named("BCA").tapColor(Red)

        picked.cardColor(null, emptyList()) shouldBe KitCardColors[Red]
        picked.tapColor(Red).cardColor(null, emptyList()).brand shouldBe true
        blank.tapColor(Red).tapColor(Red).picked shouldBe Red
    }

    @Test
    fun `an edit that touches neither color nor brand keeps the old values`() {
        val old = stored(name = "Old", color = 0xFFAA0000.toInt(), icon = "cash")
        val draft = formOf(old, "IDR").named("Older").draft(old, emptyList())

        draft.color shouldBe old.color
        draft.icon shouldBe "cash"
        draft.typeToKeep shouldBe null
    }

    @Test
    fun `a chosen type changes the icon, an own icon stays and keeps its type`() {
        val old = stored()

        formOf(old, "IDR").copy(pickedType = AccountType.Savings).icon(old) shouldBe
            "kit_cat_tabungan"

        val own = formOf(old, "IDR")
            .copy(pickedIcon = "kit_cat_makan", pickedType = AccountType.Savings)
        own.draft(old, emptyList()).icon shouldBe "kit_cat_makan"
        own.draft(old, emptyList()).typeToKeep shouldBe AccountType.Savings
    }

    @Test
    fun `the saved type tells what an own icon does not`() {
        val old = stored(name = "Jar", icon = "kit_cat_makan", savedType = AccountType.Savings)

        formOf(old, "IDR").type(old) shouldBe AccountType.Savings
        formOf(old, "IDR").icon(old) shouldBe "kit_cat_makan"
    }

    @Test
    fun `the number of an account follows its currency and comes back`() {
        val old = stored(name = "Tunai", balance = 700_000.0)
        val dollars = formOf(old, "IDR").inCurrency("USD", old, "IDR", rates)

        dollars.balance shouldBe 41.92
        dollars.inCurrency("IDR", old, "IDR", rates).balance shouldBe 700_000.0
        dollars.inCurrency("IDR", old, "IDR", rates).isChanged(formOf(old, "IDR")) shouldBe false
    }

    @Test
    fun `the number of a new account stays, and without a rate every number`() {
        val new = blank.copy(balance = 50.0).inCurrency("USD", null, "IDR", rates)
        new.balance shouldBe 50.0

        val old = stored()
        formOf(old, "IDR").inCurrency("EUR", old, "IDR", rates).balance shouldBe old.balance
    }
}
