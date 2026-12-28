package com.ivy.settings

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.util.Locale

class AppLanguageTest {
    @Test
    fun `the locale of the phone finds its row`() {
        AppLanguage.of(Locale("in")) shouldBe AppLanguage.of(Locale("id"))
        AppLanguage.of(Locale.TRADITIONAL_CHINESE)?.tag shouldBe "zh-TW"
        AppLanguage.of(Locale.SIMPLIFIED_CHINESE)?.tag shouldBe "zh-CN"
        AppLanguage.of(Locale("pt", "PT"))?.tag shouldBe "pt-BR"
        AppLanguage.of(Locale("xx")) shouldBe null
    }
}
