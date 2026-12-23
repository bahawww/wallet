package com.ivy.base.resource

import android.content.Context
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class AndroidResourceProviderTest {
    @Test
    fun `passes each format argument to the string`() {
        val context = mockk<Context>()
        every { context.getString(1, "Cash", 2) } returns "Cash 2"

        AndroidResourceProvider(context).getString(1, "Cash", 2) shouldBe "Cash 2"
    }
}
