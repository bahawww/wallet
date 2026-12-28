package com.ivy.settings.backup

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.delay

/** "Auto backup", reached from Setting. */
@Composable
fun AutoBackupScreenImpl() {
    val viewModel: AutoBackupViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) viewModel.onEvent(AutoBackupEvent.FolderPicked(folder))
    }
    val pickFolder = {
        try {
            launcher.launch(null)
        } catch (_: ActivityNotFoundException) {
            viewModel.onEvent(AutoBackupEvent.NoFolderPicker)
        }
    }
    BackupToast(state.message, onPick = pickFolder, onShow = { viewModel.onEvent(AutoBackupEvent.MessageShown) })

    AutoBackupUi(
        state = state,
        line = rememberBackupLine(isRunning = state.status == BackupStatus.Running),
        actions = AutoBackupActions(
            onBack = { nav.back() },
            onPickFolder = pickFolder,
            onAddAccount = { nav.navigateTo(EditAccountScreen(null)) },
        ),
        onEvent = viewModel::onEvent,
    )
}

@Composable
private fun BackupToast(message: BackupMessage?, onPick: () -> Unit, onShow: () -> Unit) {
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    val pick by rememberUpdatedState(onPick)
    val shown by rememberUpdatedState(onShow)
    LaunchedEffect(message) {
        val toast = when (message) {
            is BackupMessage.Refused -> KitToast(
                text = context.getString(R.string.k3_autobackup_folder_refused, message.folder),
                action = context.getString(R.string.k3_common_change),
                isError = true,
            ) { pick() }

            BackupMessage.NoPicker -> KitToast(context.getString(R.string.k3_autobackup_no_picker), isError = true)
            null -> null
        }
        if (toast != null) {
            overlay.show(toast)
            shown()
        }
    }
}

private const val AlmostDone = .9f
private const val FillMillis = 1100
private const val EndMillis = 200
private const val FullMillis = 260L

/**
 * The part of the line which is filled, null while the button stands. It goes to 90% while the backup runs, and is seen
 * full before the button comes back.
 */
@Composable
private fun rememberBackupLine(isRunning: Boolean): Float? {
    var isShown by remember { mutableStateOf(isRunning) }
    val line = remember { Animatable(0f) }
    val fill = kitTween<Float>(FillMillis)
    val end = kitTween<Float>(EndMillis)
    LaunchedEffect(isRunning) {
        if (isRunning) {
            isShown = true
            line.snapTo(0f)
            line.animateTo(AlmostDone, fill)
        } else if (isShown) {
            line.animateTo(1f, end)
            delay(FullMillis)
            isShown = false
        }
    }
    return line.value.takeIf { isShown || isRunning }
}
