package com.ivy.ui.time

import io.kotest.matchers.shouldBe
import java.util.Locale
import org.junit.Test

class LocalDatePatternTest {
    private val indonesian = Locale.forLanguageTag("id-ID")

    @Test
    fun `the day comes first in Indonesian`() {
        "MMMM d".inLocalOrder(indonesian) shouldBe "d MMMM"
        "EEE, MMM d".inLocalOrder(indonesian) shouldBe "EEE, d MMM"
        "MMM d, yyyy".inLocalOrder(indonesian) shouldBe "d MMM yyyy"
        "dd MMM yyyy, HH:mm".inLocalOrder(indonesian) shouldBe "dd MMM yyyy, HH:mm"
    }

    @Test
    fun `English stays as it is`() {
        "MMM d, yyyy".inLocalOrder(Locale.US) shouldBe "MMM d, yyyy"
    }
}
