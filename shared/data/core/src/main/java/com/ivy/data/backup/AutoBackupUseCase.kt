package com.ivy.data.backup

import android.net.Uri
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.TransactionDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.inject.Inject

enum class AutoBackupResult {
    SAVED,

    /** An empty app must not push the good backups of an earlier installation out of the folder. */
    NOTHING_TO_BACK_UP,
    FOLDER_LOST,
    FAILED,
}

private const val KeptBackups = 7
private const val Stamp = """\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}"""
private val BackupName = Regex("""WalletAutoBackup_$Stamp\.zip""")
private val PartialName = Regex("""WalletAutoBackup_$Stamp\.partial\.zip""")

internal fun autoBackupName(time: LocalDateTime): String =
    "WalletAutoBackup_" +
        time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT))

/**
 * The files that are no longer needed once [newest] is saved: the older automatic backups and what
 * an interrupted run left. None if [newest] is not there. The backups from before [oldest] stay: they
 * can be all that is left of an earlier installation.
 */
internal fun outdatedFiles(
    files: List<BackupFile>,
    newest: String,
    oldest: String,
): List<BackupFile> {
    if (files.none { it.name == newest }) return emptyList()
    // A name after the newest one comes from a wrong clock. It must not crowd out the new backups
    val backups = files.filter { BackupName.matches(it.name) && it.name >= oldest }
        .sortedWith(
            compareByDescending<BackupFile> { it.name <= newest }.thenByDescending { it.name }
        )
    return backups.drop(KeptBackups) + files.filter { PartialName.matches(it.name) }
}

/** True for a ZIP file with nothing but one JSON of [jsonSize] bytes. */
internal fun holdsBackup(input: InputStream, jsonSize: Long): Boolean {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val entries = ZipInputStream(input.buffered()).use { zip ->
        generateSequence { zip.nextEntry }.map { entry ->
            entry.name to generateSequence { zip.read(buffer).takeIf { it >= 0 } }.sumOf { it.toLong() }
        }.toList()
    }
    val (name, size) = entries.singleOrNull() ?: return false
    return name.endsWith(".json") && size == jsonSize
}

/** Saves a backup that the normal restore reads, and keeps the last ones. One call at a time. */
class AutoBackupUseCase @Inject constructor(
    private val backupDataUseCase: BackupDataUseCase,
    private val backupFolder: BackupFolder,
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    /** Only the backups [since] the folder was chosen make room for new ones. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun backUp(
        folder: Uri,
        since: LocalDateTime,
    ): AutoBackupResult = withContext(dispatchers.io) {
        try {
            when {
                !backupFolder.isAccessible(folder) -> AutoBackupResult.FOLDER_LOST
                isAppEmpty() -> AutoBackupResult.NOTHING_TO_BACK_UP
                else -> {
                    val name = save(folder)
                    deleteOutdated(folder, newest = name, oldest = autoBackupName(since))
                    AutoBackupResult.SAVED
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            Timber.e(e, "Lost the access to the backup folder")
            AutoBackupResult.FOLDER_LOST
        } catch (e: Exception) {
            Timber.e(e, "The automatic backup failed")
            AutoBackupResult.FAILED
        }
    }

    private suspend fun isAppEmpty(): Boolean =
        accountDao.findAll().isEmpty() && transactionDao.findAll_LIMIT_1().isEmpty()

    private suspend fun save(folder: Uri): String {
        val base = autoBackupName(timeProvider.localNow())
        val name = "$base.zip"
        val partial = writeVerified(folder, "$base.partial.zip")
        if (!rename(partial, name)) {
            // The verified partial file stays until the second one is verified too
            try {
                writeVerified(folder, name)
            } finally {
                backupFolder.delete(partial)
            }
        }
        return name
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun writeVerified(folder: Uri, name: String): Uri {
        val file = backupFolder.create(folder, name)
        try {
            val jsonSize = backupDataUseCase.exportToFile(file, markDone = false)
            check(holdsBackup(backupFolder.open(file), jsonSize)) { "The backup file is not complete" }
            backupDataUseCase.markBackedUp()
            return file
        } catch (e: Throwable) {
            backupFolder.delete(file)
            throw e
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun rename(file: Uri, name: String): Boolean = try {
        backupFolder.rename(file, name) != null
    } catch (e: Exception) {
        Timber.w(e, "The backup folder can't rename")
        false
    }

    @Suppress("TooGenericExceptionCaught")
    private fun deleteOutdated(folder: Uri, newest: String, oldest: String) {
        try {
            outdatedFiles(backupFolder.files(folder), newest, oldest)
                .forEach { backupFolder.delete(it.uri) }
        } catch (e: Exception) {
            // The new backup is safe, and the next run cleans up
            Timber.w(e, "Cannot list the backup folder")
        }
    }
}
