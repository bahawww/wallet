package com.ivy.widget.templates

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ivy.data.model.TransactionId
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

private const val ActionRecord = "com.ivy.widget.templates.RECORD"
private const val ActionUndo = "com.ivy.widget.templates.UNDO"
private const val ExtraId = "id"

/** Records and undoes without an activity. Not exported: another app must not write entries. */
@AndroidEntryPoint
class TemplateActionReceiver : BroadcastReceiver() {
    @Inject
    lateinit var updater: TemplatesWidgetUpdater

    @Suppress("TooGenericExceptionCaught")
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ExtraId)?.let(UUID::fromString) ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ActionRecord -> updater.record(id)
                    ActionUndo -> updater.undo(TransactionId(id))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Templates widget tap failed")
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal companion object {
        /** Each row fills in its id with [recordFillIn], so this one must be mutable. */
        fun recordIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent(context, ActionRecord),
            PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        )

        fun recordFillIn(templateId: UUID): Intent =
            Intent().putExtra(ExtraId, templateId.toString())

        fun undoIntent(context: Context, id: TransactionId): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                intent(context, ActionUndo).putExtra(ExtraId, id.value.toString()),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        private fun intent(context: Context, action: String): Intent =
            Intent(context, TemplateActionReceiver::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
    }
}
