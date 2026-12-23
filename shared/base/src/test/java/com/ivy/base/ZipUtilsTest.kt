package com.ivy.base

import com.ivy.base.legacy.unzip
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipUtilsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `an entry pointing outside of the target folder is rejected`() {
        val zip = folder.newFile("evil.zip")
        ZipOutputStream(zip.outputStream()).use {
            it.putNextEntry(ZipEntry("../escaped.json"))
            it.write("x".toByteArray())
        }

        runCatching { unzip(FileInputStream(zip), File(folder.root, "out")) }

        File(folder.root, "escaped.json").exists() shouldBe false
    }
}
