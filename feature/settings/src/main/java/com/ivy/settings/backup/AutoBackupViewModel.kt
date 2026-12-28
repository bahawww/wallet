package com.ivy.settings.backup

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.data.backup.AutoBackupResult
import com.ivy.data.backup.BackupFolder
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.legacy.backup.AutoBackup
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.legacy.backup.AutoBackupProgress
import com.ivy.legacy.backup.AutoBackupSettings
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** In the order in which they win over each other. */
enum class BackupStatus { Off, Running, Waiting, NoAccount, FolderLost, StorageFull, NotSaved, Saved }

@Immutable
sealed interface BackupMessage {
    data class Refused(val folder: String) : BackupMessage
    data object NoPicker : BackupMessage
}

@Immutable
data class AutoBackupState(
    val isOn: Boolean,
    val status: BackupStatus,
    /** The last backup of any kind; null = never. */
    val lastDay: LocalDate?,
    /** Set = the automatic backup made it, so its time is shown. */
    val lastTime: LocalTime?,
    val frequency: AutoBackupFrequency,
    val folderName: String?,
    val message: BackupMessage?,
)

sealed interface AutoBackupEvent {
    data object TurnOff : AutoBackupEvent
    data class PickFrequency(val frequency: AutoBackupFrequency) : AutoBackupEvent
    data class FolderPicked(val folder: Uri) : AutoBackupEvent
    data object NoFolderPicker : AutoBackupEvent
    data object BackUpNow : AutoBackupEvent
    data object MessageShown : AutoBackupEvent
}

/** What the phone has left for a backup. */
class BackupSpace @Inject constructor(
    @ApplicationContext
    private val context: Context,
) {
    fun isFull(): Boolean = context.filesDir.usableSpace < LeastBytes

    private companion object {
        const val LeastBytes = 20L * 1024 * 1024
    }
}

@HiltViewModel
class AutoBackupViewModel @Inject constructor(
    private val autoBackup: AutoBackup,
    private val backupFolder: BackupFolder,
    private val sharedPrefs: SharedPrefs,
    private val accountDao: AccountDao,
    private val space: BackupSpace,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<AutoBackupState, AutoBackupEvent>() {

    private var hasAccounts by mutableStateOf(true)
    private var message by mutableStateOf<BackupMessage?>(null)

    @Composable
    override fun uiState(): AutoBackupState {
        val settings by autoBackup.settings.collectAsState()
        val progress by remember { autoBackup.progress }.collectAsState(initial = null)
        LaunchedEffect(Unit) {
            hasAccounts = accountDao.findAll().isNotEmpty()
        }
        return state(settings, progress)
    }

    private fun state(settings: AutoBackupSettings?, progress: AutoBackupProgress?): AutoBackupState {
        // Written by every backup which was saved, also one which was saved by hand
        val anyKind = sharedPrefs.getLong(SharedPrefs.LAST_BACKUP_AT, 0L)
        val automatic = settings?.lastSuccess?.toEpochMilli() ?: 0L
        val last = maxOf(anyKind, automatic).takeIf { it > 0 }
            ?.let { with(timeConverter) { Instant.ofEpochMilli(it).toLocalDateTime() } }
        return AutoBackupState(
            isOn = settings != null,
            status = status(settings, progress),
            lastDay = last?.toLocalDate(),
            lastTime = last?.toLocalTime()?.takeIf { settings != null && automatic >= anyKind },
            frequency = settings?.frequency ?: AutoBackupFrequency.DAILY,
            folderName = settings?.folderName,
            message = message,
        )
    }

    private fun status(settings: AutoBackupSettings?, progress: AutoBackupProgress?): BackupStatus = when {
        settings == null -> BackupStatus.Off
        progress == AutoBackupProgress.RUNNING -> BackupStatus.Running
        progress == AutoBackupProgress.WAITING -> BackupStatus.Waiting
        !hasAccounts -> BackupStatus.NoAccount
        else -> when (settings.lastResult) {
            AutoBackupResult.FOLDER_LOST -> BackupStatus.FolderLost
            AutoBackupResult.FAILED -> if (space.isFull()) BackupStatus.StorageFull else BackupStatus.NotSaved
            // An empty run says nothing once there is an account
            AutoBackupResult.SAVED, AutoBackupResult.NOTHING_TO_BACK_UP, null -> BackupStatus.Saved
        }
    }

    override fun onEvent(event: AutoBackupEvent) {
        when (event) {
            AutoBackupEvent.TurnOff -> viewModelScope.launch { autoBackup.turnOff() }
            is AutoBackupEvent.PickFrequency ->
                viewModelScope.launch { autoBackup.setFrequency(event.frequency) }

            is AutoBackupEvent.FolderPicked -> viewModelScope.launch {
                if (!autoBackup.chooseFolder(event.folder)) {
                    message = BackupMessage.Refused(nameOf(event.folder))
                }
            }

            AutoBackupEvent.NoFolderPicker -> message = BackupMessage.NoPicker
            AutoBackupEvent.BackUpNow -> viewModelScope.launch { autoBackup.backUpNow() }
            AutoBackupEvent.MessageShown -> message = null
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun nameOf(folder: Uri): String = try {
        backupFolder.name(folder)
    } catch (e: Exception) {
        Timber.e(e, "Cannot read the name of the folder")
        folder.lastPathSegment.orEmpty()
    }
}
