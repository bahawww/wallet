@file:Suppress("MagicNumber")
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.ivy.ui.testing.kit.filter

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.system.ErrnoException
import android.system.OsConstants
import com.ivy.domain.RootScreen
import com.ivy.ui.kit.filter.FileExporter
import com.ivy.ui.kit.model.FileJob
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException

class FileExporterTest {
    private val uri = mockk<Uri>()
    private val resolver = mockk<ContentResolver>(relaxed = true) {
        every { query(any(), any(), any(), any(), any()) } returns null
    }
    private val picked = slot<(Uri?) -> Unit>()
    private val root = mockk<RootScreen>(relaxed = true) {
        every { createDocument(any(), any(), capture(picked)) } answers { picked.captured(uri) }
    }

    @Before
    fun setUp() {
        mockkStatic(DocumentsContract::class)
        every { DocumentsContract.deleteDocument(any(), any()) } returns true
    }

    @After
    fun tearDown() {
        unmockkStatic(DocumentsContract::class)
    }

    @Test
    fun `done waits for the paper`() = runTest {
        val exporter = exporter()
        exporter.start(root, "a.csv", "text/csv") {}
        advanceTimeBy(1400)

        exporter.job.value shouldBe FileJob.Running("a.csv")
        advanceTimeBy(200)
        exporter.job.value shouldBe FileJob.Done("a.csv")

        exporter.share(root)
        exporter.job.value.shouldBeNull()
        verify { root.shareFile(uri, "text/csv") }
        verify(exactly = 0) { DocumentsContract.deleteDocument(any(), any()) }
    }

    @Test
    fun `nothing picked, nothing happens`() = runTest {
        every { root.createDocument(any(), any(), capture(picked)) } answers { picked.captured(null) }
        val exporter = exporter()
        exporter.start(root, "a.csv", "text/csv") {}
        advanceUntilIdle()

        exporter.job.value.shouldBeNull()
    }

    @Test
    fun `cancel while it writes deletes the half file`() = runTest {
        val exporter = exporter()
        exporter.start(root, "a.csv", "text/csv") { awaitCancellation() }
        runCurrent()

        exporter.close()
        advanceUntilIdle()

        exporter.job.value.shouldBeNull()
        verify(exactly = 1) { DocumentsContract.deleteDocument(resolver, uri) }
    }

    @Test
    fun `cancel while the paper still comes out deletes the file`() = runTest {
        val exporter = exporter()
        exporter.start(root, "a.csv", "text/csv") {}
        advanceTimeBy(500)

        exporter.close()
        advanceUntilIdle()

        verify(exactly = 1) { DocumentsContract.deleteDocument(resolver, uri) }
    }

    @Test
    fun `another failure deletes the file and retry opens the picker again`() = runTest {
        var tries = 0
        val exporter = exporter()
        exporter.start(root, "a.zip", "application/zip", isBackup = true) {
            if (tries++ == 0) throw IOException("no")
        }
        advanceUntilIdle()

        exporter.job.value shouldBe FileJob.Failed(isBackup = true, isFull = false)
        verify(exactly = 1) { DocumentsContract.deleteDocument(resolver, uri) }
        exporter.retry(root)
        advanceUntilIdle()
        verify(exactly = 2) { root.createDocument("a.zip", "application/zip", any()) }
        exporter.job.value.shouldBeInstanceOf<FileJob.Done>()
    }

    @Test
    fun `a full phone writes the same file again`() = runTest {
        var tries = 0
        val full = fullPhone()
        val exporter = exporter()
        exporter.start(root, "a.pdf", "application/pdf") { if (tries++ == 0) throw full }
        advanceUntilIdle()

        exporter.job.value shouldBe FileJob.Failed(isBackup = false, isFull = true)
        exporter.retry(root)
        advanceUntilIdle()
        verify(exactly = 1) { root.createDocument(any(), any(), any()) }
        verify(exactly = 0) { DocumentsContract.deleteDocument(any(), any()) }
        exporter.job.value shouldBe FileJob.Done("a.pdf")
    }

    @Test
    fun `cancel after a full phone deletes the file`() = runTest {
        val full = fullPhone()
        val exporter = exporter()
        exporter.start(root, "a.pdf", "application/pdf") { throw full }
        advanceUntilIdle()

        exporter.close()
        advanceUntilIdle()

        verify(exactly = 1) { DocumentsContract.deleteDocument(resolver, uri) }
    }

    private fun fullPhone(): IOException {
        val errno = mockk<ErrnoException>(relaxed = true) {
            // A relaxed mock would answer with one cause after the other, without end
            every { cause } returns null
        }
        // errno is a final field, which a mock can not answer
        ErrnoException::class.java.getField("errno").apply { isAccessible = true }.setInt(errno, OsConstants.ENOSPC)
        return IOException("full", errno)
    }

    private fun TestScope.exporter(): FileExporter {
        // Not backgroundScope: advanceUntilIdle has to wait out the paper too
        val dispatcher = StandardTestDispatcher(testScheduler)
        return FileExporter(CoroutineScope(dispatcher), resolver, dispatcher)
    }
}
