package com.ivy.legacy.backup

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.backup.AutoBackupResult
import com.ivy.data.backup.AutoBackupUseCase
import com.ivy.data.backup.BackupFolder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val DaysOfWeek = 7L

enum class AutoBackupFrequency(val days: Long) { DAILY(1), WEEKLY(DaysOfWeek) }

/** What "Back up now" is doing. It waits while the battery or the storage is low. */
enum class AutoBackupProgress { WAITING, RUNNING }

data class AutoBackupSettings(
    val folder: Uri,
    val folderName: String,
    val since: LocalDateTime,
    val frequency: AutoBackupFrequency,
    val lastSuccess: Instant?,
    val lastResult: AutoBackupResult?,
)

/** The switch, the schedule and the status of the automatic backup. It is on while it has a folder. */
@Singleton
class AutoBackup @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val sharedPrefs: SharedPrefs,
    private val backupFolder: BackupFolder,
    private val autoBackupUseCase: AutoBackupUseCase,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    private val workManager get() = WorkManager.getInstance(context)

    // The periodic and the one-time work can meet, and a run must end before its folder is released
    private val mutex = Mutex()

    private val _settings = MutableStateFlow(readSettings())

    /** Null when the automatic backup is off. */
    val settings: StateFlow<AutoBackupSettings?> = _settings.asStateFlow()

    @OptIn(FlowPreview::class)
    val progress: Flow<AutoBackupProgress?> = flow {
        emitAll(workManager.getWorkInfosForUniqueWorkFlow(NOW_WORK))
    }.map { works -> works.firstOrNull()?.progress() }
        // Every work is enqueued for a moment before it runs
        .debounce { if (it == AutoBackupProgress.WAITING) WAITING_SHOWN_AFTER_MS else 0L }
        .flowOn(dispatchers.io)

    /** Turns it on, or moves it to another folder. False if the folder can't be used. */
    suspend fun chooseFolder(folder: Uri): Boolean =
        withContext(dispatchers.io + NonCancellable) {
            workManager.cancelUniqueWork(NOW_WORK)
            val isKept = mutex.withLock { moveTo(folder) }
            if (isKept) {
                schedule(ExistingPeriodicWorkPolicy.UPDATE)
                backUpNow()
            }
            isKept
        }

    suspend fun turnOff(): Unit = withContext(dispatchers.io + NonCancellable) {
        val folder = settings.value?.folder ?: return@withContext
        sharedPrefs.remove(SharedPrefs.AUTO_BACKUP_FOLDER)
        sharedPrefs.remove(SharedPrefs.AUTO_BACKUP_SINCE)
        forgetStatus()
        workManager.cancelUniqueWork(NOW_WORK)
        workManager.cancelUniqueWork(PERIODIC_WORK)
        mutex.withLock {
            if (settings.value?.folder != folder) backupFolder.releaseAccess(folder)
        }
    }

    suspend fun setFrequency(frequency: AutoBackupFrequency): Unit = withContext(dispatchers.io) {
        sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_FREQUENCY, frequency.name)
        _settings.value = readSettings()
        schedule(ExistingPeriodicWorkPolicy.UPDATE)
    }

    suspend fun backUpNow(): Unit = withContext(dispatchers.io) {
        val work = OneTimeWorkRequestBuilder<AutoBackupWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
        // A tap replaces a run that waits for its retry
        workManager.enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.REPLACE, work)
    }

    /** For the start of the app: the period that is already running goes on. */
    fun keepScheduled(): Unit = schedule(ExistingPeriodicWorkPolicy.KEEP)

    /** One backup, for the worker. Null if the automatic backup was turned off. */
    suspend fun run(): AutoBackupResult? = mutex.withLock {
        val (folder, _, since) = settings.value ?: return null
        val result = autoBackupUseCase.backUp(folder, since)
        // Turned off or moved to another folder in the meantime
        if (settings.value?.folder != folder) return null

        sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_LAST_RESULT, result.name)
        if (result == AutoBackupResult.SAVED) {
            sharedPrefs.putLong(
                SharedPrefs.AUTO_BACKUP_LAST_SUCCESS,
                timeProvider.utcNow().toEpochMilli()
            )
        }
        _settings.value = readSettings()
        result
    }

    @Suppress("TooGenericExceptionCaught")
    private fun moveTo(folder: Uri): Boolean {
        val previous = settings.value?.folder
        val name = try {
            backupFolder.name(folder).also { backupFolder.keepAccess(folder) }
        } catch (e: Exception) {
            Timber.e(e, "Cannot use the chosen folder")
            return false
        }
        if (previous != folder) {
            sharedPrefs.putString(
                SharedPrefs.AUTO_BACKUP_SINCE,
                timeProvider.localNow().toString()
            )
        }
        sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_FOLDER, folder.toString())
        sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_FOLDER_NAME, name)
        forgetStatus()
        if (previous != null && previous != folder) backupFolder.releaseAccess(previous)
        return true
    }

    private fun forgetStatus() {
        sharedPrefs.remove(SharedPrefs.AUTO_BACKUP_LAST_SUCCESS)
        sharedPrefs.remove(SharedPrefs.AUTO_BACKUP_LAST_RESULT)
        sharedPrefs.remove(SharedPrefs.AUTO_BACKUP_FAILURE_ANNOUNCED)
        _settings.value = readSettings()
    }

    private fun schedule(policy: ExistingPeriodicWorkPolicy) {
        val days = settings.value?.frequency?.days ?: return
        // The first backup is the one that starts with the switch
        val work = PeriodicWorkRequestBuilder<AutoBackupWorker>(days, TimeUnit.DAYS)
            .setInitialDelay(days, TimeUnit.DAYS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, policy, work)
    }

    private fun readSettings(): AutoBackupSettings? {
        val folder = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FOLDER, null)
        val since = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_SINCE, null)
        if (folder == null || since == null) return null

        val frequency = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FREQUENCY, null)
        val lastResult = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_LAST_RESULT, null)
        return AutoBackupSettings(
            folder = folder.toUri(),
            folderName = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FOLDER_NAME, null).orEmpty(),
            since = LocalDateTime.parse(since),
            frequency = AutoBackupFrequency.entries.find { it.name == frequency }
                ?: AutoBackupFrequency.DAILY,
            lastSuccess = sharedPrefs.getLong(SharedPrefs.AUTO_BACKUP_LAST_SUCCESS, 0)
                .takeIf { it > 0 }
                ?.let(Instant::ofEpochMilli),
            lastResult = AutoBackupResult.entries.find { it.name == lastResult },
        )
    }

    private fun WorkInfo.progress(): AutoBackupProgress? = when {
        state == WorkInfo.State.RUNNING -> AutoBackupProgress.RUNNING
        // After a failure the status says what went wrong
        state == WorkInfo.State.ENQUEUED && runAttemptCount == 0 -> AutoBackupProgress.WAITING
        else -> null
    }

    private companion object {
        const val PERIODIC_WORK = "auto_backup_work"
        const val NOW_WORK = "auto_backup_now_work"
        const val BACKOFF_MINUTES = 10L
        const val WAITING_SHOWN_AFTER_MS = 1_000L

        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()
    }
}
