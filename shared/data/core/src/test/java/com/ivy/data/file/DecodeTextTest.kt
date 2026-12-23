package com.ivy.data.file

import io.kotest.matchers.shouldBe
import org.junit.Test

class DecodeTextTest {
    private val text = "Date,Title\n2020-01-01,Café"

    @Test
    fun `UTF-8 file read as UTF-16`() {
        decodeText(text.toByteArray(Charsets.UTF_8), Charsets.UTF_16) shouldBe text
    }

    @Test
    fun `UTF-16 file read as UTF-8`() {
        decodeText(text.toByteArray(Charsets.UTF_16), Charsets.UTF_8) shouldBe text
    }

    @Test
    fun `UTF-8 byte order mark is dropped`() {
        decodeText("\uFEFF$text".toByteArray(Charsets.UTF_8), Charsets.UTF_8) shouldBe text
    }
}
