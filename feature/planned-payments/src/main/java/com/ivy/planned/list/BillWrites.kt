package com.ivy.planned.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.threading.DispatchersProvider
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

/** How a change of the data went. */
sealed interface WriteResult {
    /** [undo] null = there is nothing to bring back. */
    data class Done(val undo: ((onFailed: () -> Unit) -> Unit)?) : WriteResult

    /** Nothing is saved. [retry] does the same again. */
    data class Failed(val retry: () -> Unit) : WriteResult
}

class BillWriter @Inject constructor(
    private val undoUseCase: UndoUseCase,
    private val dispatchers: DispatchersProvider,
    @AppCoroutineScope private val appScope: CoroutineScope,
) {
    /** In the scope of the app: it is saved and can be undone also after the screen is gone. */
    fun write(onResult: (WriteResult) -> Unit, change: suspend () -> UndoToken?) {
        appScope.launch {
            val result = try {
                val token = change()
                WriteResult.Done(token?.let(::undoOf))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e)
                WriteResult.Failed { write(onResult, change) }
            }
            withContext(dispatchers.main) { onResult(result) }
        }
    }

    private fun undoOf(token: UndoToken): (onFailed: () -> Unit) -> Unit = { onFailed ->
        undoUseCase.launch(token, onFailed)
    }
}

/** The toast after a change, [message] with "Batalin". It also works when the screen is gone. */
@Composable
internal fun writeToast(message: String): (WriteResult) -> Unit {
    val overlay = LocalKitOverlay.current
    val undo = stringResource(R.string.k3_common_undo)
    val undoFailed = stringResource(R.string.k3_common_undo_failed)
    val notSaved = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    return { result ->
        when (result) {
            is WriteResult.Done -> result.undo?.let { back ->
                overlay.show(
                    KitToast(message, undo) { back { overlay.show(KitToast(undoFailed, isError = true)) } }
                )
            }

            is WriteResult.Failed -> overlay.show(KitToast(notSaved, retry, isError = true) { result.retry() })
        }
    }
}
