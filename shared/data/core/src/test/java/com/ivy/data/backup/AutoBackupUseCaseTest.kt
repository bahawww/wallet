package com.ivy.data.backup

import android.content.Context
import android.net.Uri
import arrow.core.Either
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.unzip
import com.ivy.base.legacy.zip
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.file.FileSystem
import com.ivy.data.file.decodeText
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Runs on a real directory: only the document API of Android is replaced. */
class AutoBackupUseCaseTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private lateinit var directory: File
    private lateinit var cache: File
    private val folderUri = Uri.parse("content://backups")
    private val accountDao = FakeAccountDao()
    private val transactionDao = FakeTransactionDao()
    private val folder = mockk<BackupFolder>()
    private val context = mockk<Context>()
    private val fileSystem = mockk<FileSystem>()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val account = AccountEntity(name = "Cash", currency = "IDR", color = 0)

    /** Stops the write of the ZIP after this many bytes, silently, as a full disk can do. */
    private var truncateTo: Int? = null

    @Before
    fun setup() {
        directory = temporary.newFolder("backups")
        cache = temporary.newFolder("cache")
        every { context.cacheDir } returns cache
        mockkStatic("com.ivy.base.legacy.ZipUtilsKt")
        every { zip(any(), any(), any()) } answers {
            zip(FileOutputStream(fileOf(secondArg())), thirdArg<List<File>>())
        }
        every { unzip(any(), any(), any()) } answers {
            unzip(FileInputStream(fileOf(secondArg())), thirdArg<File>())
        }
        every { fileSystem.read(any(), any()) } answers {
            Either.Right(decodeText(fileOf(firstArg()).readBytes(), secondArg()))
        }

        every { folder.isAccessible(folderUri) } returns true
        every { folder.create(folderUri, any()) } answers {
            Uri.fromFile(File(directory, secondArg<String>()).apply { createNewFile() })
        }
        every { folder.open(any()) } answers {
            val file = fileOf(firstArg())
            truncateTo?.let { file.writeBytes(file.readBytes().copyOf(it)) }
            file.inputStream()
        }
        every { folder.rename(any(), any()) } answers {
            val target = File(directory, secondArg<String>())
            fileOf(firstArg()).renameTo(target) shouldBe true
            Uri.fromFile(target)
        }
        every { folder.delete(any()) } answers { fileOf(firstArg()).delete() }
        every { folder.files(folderUri) } answers {
            directory.listFiles().orEmpty().map { BackupFile(Uri.fromFile(it), it.name) }
        }
    }

    @After
    fun tearDown() = unmockkStatic("com.ivy.base.legacy.ZipUtilsKt")

    private fun fileOf(uri: Uri) = File(requireNotNull(uri.path))
    private fun names() = directory.list().orEmpty().toList()

    private fun backupDataUseCase(
        accountDao: FakeAccountDao = this.accountDao,
        transactionDao: FakeTransactionDao = this.transactionDao,
    ) = BackupDataUseCaseTest().newBackupDataUseCase(
        accountDao = accountDao,
        transactionDao = transactionDao,
        context = context,
        fileSystem = fileSystem,
        sharedPrefs = sharedPrefs,
    )

    private suspend fun backUp(at: String = NOW, since: String = "2026-12-01T00:00:00") = AutoBackupUseCase(
        backupDataUseCase = backupDataUseCase(),
        backupFolder = folder,
        accountDao = accountDao,
        transactionDao = transactionDao,
        timeProvider = mockk<TimeProvider> { every { localNow() } returns LocalDateTime.parse(at) },
        dispatchers = TestDispatchersProvider,
    ).backUp(folderUri, LocalDateTime.parse(since))

    private fun existing(vararg names: String) =
        names.forEach { File(directory, it).writeText("old") }

    private fun olderBackups(count: Int) =
        Array(count) { "WalletAutoBackup_2026-12-%02d_08-00-00.zip".format(it + 1) }

    @Test
    fun `the restore reads what the automatic backup wrote`() = runTest {
        val expense = TransactionEntity(
            accountId = account.id,
            type = TransactionType.EXPENSE,
            amount = 25_000.0,
            dateTime = Instant.ofEpochMilli(1_000),
        )
        accountDao.save(account)
        transactionDao.save(expense)

        backUp() shouldBe AutoBackupResult.SAVED

        val restoredAccounts = FakeAccountDao()
        val restoredTransactions = FakeTransactionDao()
        val result = backupDataUseCase(restoredAccounts, restoredTransactions)
            .importBackupFile(Uri.fromFile(File(directory, NEW_BACKUP))) {}
        result.accountsImported shouldBe 1
        restoredAccounts.findAll().single().name shouldBe "Cash"
        restoredTransactions.findAll() shouldBe listOf(expense)
    }

    @Test
    fun `the time of the last backup is that of the last one which is complete`() = runTest {
        accountDao.save(account)
        truncateTo = 10
        backUp() shouldBe AutoBackupResult.FAILED
        verify(exactly = 0) { sharedPrefs.putLong(SharedPrefs.LAST_BACKUP_AT, any()) }

        truncateTo = null
        backUp() shouldBe AutoBackupResult.SAVED
        verify(exactly = 1) {
            sharedPrefs.putLong(SharedPrefs.LAST_BACKUP_AT, BackupDataUseCaseTest.NOW)
        }
    }

    @Test
    fun `a backup and a restore leave the files of others in the cache alone`() = runTest {
        accountDao.save(account)
        val shared = File(cache, "shared.csv").apply { writeText("in use") }

        backUp()
        backupDataUseCase().importBackupFile(Uri.fromFile(File(directory, NEW_BACKUP))) {}

        cache.listFiles().orEmpty().toList() shouldBe listOf(shared)
    }

    @Test
    fun `the last 7 automatic backups stay and no other file is touched`() = runTest {
        accountDao.save(account)
        val others = arrayOf(
            "WalletBackup_20261201-0800.zip",
            "WalletAutoBackup_2026-12-01_08-00-00 (1).zip",
            "WalletAutoBackup_2026-12-01_08-00-00.zip.bak",
            "My WalletAutoBackup_2026-12-01_08-00-00.zip",
            "holiday.jpg",
        )
        val old = olderBackups(count = 8)
        existing(*others, *old, "WalletAutoBackup_2026-12-08_09-00-00.partial.zip")

        backUp()

        names() shouldContainExactlyInAnyOrder others.toList() + old.takeLast(6) + NEW_BACKUP
    }

    @Test
    fun `the backups of an earlier installation stay`() = runTest {
        val old = olderBackups(9)
        existing(*old)

        backUp(since = "2026-12-10T00:00:00")

        names() shouldContainAll old.toList()
    }

    @Test
    fun `backups with a date in the future do not push out the new one`() = runTest {
        accountDao.save(account)
        existing(*Array(7) { "WalletAutoBackup_2031-01-0${it + 1}_08-00-00.zip" })

        backUp("2026-12-23T08:00:00")
        backUp()

        names().size shouldBe 7
        names() shouldContain "WalletAutoBackup_2026-12-23_08-00-00.zip"
        names() shouldContain NEW_BACKUP
    }

    @Test
    fun `nothing is deleted when the folder does not list the new backup`() {
        val old = olderBackups(count = 9).map { BackupFile(folderUri, it) }

        outdatedFiles(old, newest = NEW_BACKUP, oldest = old.first().name).shouldBeEmpty()
    }

    @Test
    fun `an incomplete file is deleted and the old backups stay`() = runTest {
        accountDao.save(account)
        val old = olderBackups(count = 9)
        existing(*old)
        truncateTo = 60

        backUp() shouldBe AutoBackupResult.FAILED

        names() shouldContainExactlyInAnyOrder old.toList()
    }

    @Test
    fun `a failed write is deleted and the old backups stay`() = runTest {
        accountDao.save(account)
        val old = olderBackups(count = 9)
        existing(*old)
        every { zip(any(), any(), any()) } throws IOException("full")

        backUp() shouldBe AutoBackupResult.FAILED

        names() shouldContainExactlyInAnyOrder old.toList()
        cache.listFiles().orEmpty().toList().shouldBeEmpty()
    }

    @Test
    fun `a folder that cannot rename gets a complete backup too`() {
        listOf<() -> Uri?>({ null }, { throw UnsupportedOperationException() }).forEach { rename ->
            runBlocking { if (accountDao.findAll().isEmpty()) accountDao.save(account) }
            directory.listFiles()?.forEach { it.delete() }
            every { folder.rename(any(), any()) } answers { rename() }

            runBlocking { backUp() } shouldBe AutoBackupResult.SAVED

            names() shouldBe listOf(NEW_BACKUP)
        }
    }

    @Test
    fun `an empty app does not add a backup`() = runTest {
        val old = olderBackups(count = 7)
        existing(*old)

        backUp() shouldBe AutoBackupResult.NOTHING_TO_BACK_UP

        names() shouldContainExactlyInAnyOrder old.toList()
    }

    @Test
    fun `a lost permission is told apart from an error that can pass`() = runTest {
        accountDao.save(account)
        every { folder.create(any(), any()) } throws SecurityException("revoked")
        backUp() shouldBe AutoBackupResult.FOLDER_LOST

        every { folder.isAccessible(any()) } returns false
        backUp() shouldBe AutoBackupResult.FOLDER_LOST

        every { folder.isAccessible(any()) } throws IllegalStateException("the provider crashed")
        backUp() shouldBe AutoBackupResult.FAILED
    }

    @Test
    fun `only a zip with one JSON of the right size is a backup`() {
        fun zipOf(vararg entries: String) = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                entries.forEach {
                    zip.putNextEntry(ZipEntry(it))
                    zip.write(ByteArray(10))
                }
            }
        }.toByteArray().inputStream()

        holdsBackup(zipOf("data.json"), jsonSize = 10) shouldBe true
        holdsBackup(zipOf("data.json"), jsonSize = 11) shouldBe false
        holdsBackup(zipOf("data.json", "b.json"), jsonSize = 10) shouldBe false
        holdsBackup(zipOf("data.txt"), jsonSize = 10) shouldBe false
        holdsBackup("not a zip".byteInputStream(), jsonSize = 9) shouldBe false
    }

    @Test
    fun `the folder of this phone is not part of a backup`() = runTest {
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true) {
            every { getString(any(), any()) } returns "content://folder"
            every { all } returns mapOf(SharedPrefs.AUTO_BACKUP_FOLDER to "content://folder")
        }

        BackupDataUseCaseTest().newBackupDataUseCase(sharedPrefs = sharedPrefs)
            .generateJsonBackup() shouldNotContain "auto_backup"
    }

    private companion object {
        const val NOW = "2026-12-24T09:30:05"
        const val NEW_BACKUP = "WalletAutoBackup_2026-12-24_09-30-05.zip"
    }
}
