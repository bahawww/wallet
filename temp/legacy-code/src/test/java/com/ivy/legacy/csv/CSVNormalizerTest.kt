package com.ivy.legacy.csv

import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.wallet.domain.deprecated.logic.csv.CSVNormalizer
import io.kotest.matchers.shouldBe
import org.junit.Test

class CSVNormalizerTest {
    @Test
    fun `semicolon CSV keeps decimal commas and commas in notes`() {
        val csv = CSVNormalizer().normalize(
            "account;amount;note\nCash;-12,50;milk, eggs",
            ImportType.WALLET_BY_BUDGET_BAKERS
        )

        csv shouldBe "\"account\",\"amount\",\"note\"\n\"Cash\",\"-12,50\",\"milk, eggs\""
    }
}
