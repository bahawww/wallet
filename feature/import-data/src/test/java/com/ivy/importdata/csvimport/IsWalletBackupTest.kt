package com.ivy.importdata.csvimport

import io.kotest.matchers.shouldBe
import org.junit.Test

class IsWalletBackupTest {
    @Test
    fun `a ZIP or JSON backup is recognized by its content`() {
        isWalletBackup("PK\u0003\u0004rest") shouldBe true
        isWalletBackup("{\"accounts\":[]}") shouldBe true
        isWalletBackup(" \n{") shouldBe true
    }

    @Test
    fun `a CSV without the extension is not a backup`() {
        isWalletBackup("Date,Title,Category\n") shouldBe false
        isWalletBackup("") shouldBe false
    }
}
