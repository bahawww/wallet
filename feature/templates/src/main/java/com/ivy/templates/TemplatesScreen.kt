package com.ivy.templates

import android.content.Context
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.domain.usecase.template.Template
import com.ivy.navigation.EditTemplateScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.SortGroup
import com.ivy.ui.kit.frame.SortSheet
import com.ivy.ui.kit.model.OptionUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val LoadingRows = 4

@Composable
fun BoxWithConstraintsScope.TemplatesScreenImpl() {
    val viewModel: TemplatesViewModel = screenScopedViewModel()
    val nav = navigation()
    TemplatesPage(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = nav::navigateTo
    )
}

@Composable
internal fun TemplatesPage(
    state: TemplatesState,
    onEvent: (TemplatesEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
) {
    val templates = state.templates
    var isSorting by rememberSaveable { mutableStateOf(false) }
    // The id of the one that "Hapus" asks about
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    val canSort = templates != null && templates.size > 1
    val add = { onOpen(EditTemplateScreen(templateId = null, fromTransactionId = null)) }

    PageAdd(add)
    KitPage(
        bar = {
            KitBar(title = stringResource(R.string.k3_common_template), onBack = onBack) {
                if (canSort) {
                    BarIcon(
                        icon = R.drawable.kit_sort,
                        description = stringResource(R.string.k3_template_sort_a11y),
                        onClick = { isSorting = true }
                    )
                }
            }
        }
    ) {
        when {
            templates == null -> item(key = "loading") {
                Skeleton { SkeletonRows(LoadingRows) }
            }

            templates.isEmpty() -> item(key = "empty") {
                KitRow(
                    title = stringResource(R.string.k3_template_first),
                    tile = { PlainTile(R.drawable.kit_template) },
                    onClick = add
                )
            }

            else -> items(templates.size, key = { templates[it].entity.id }) { index ->
                val template = templates[index]
                val edit = {
                    onOpen(EditTemplateScreen(templateId = template.entity.id, fromTransactionId = null))
                }
                TemplateRow(
                    template = template,
                    actions = rowActions(
                        canSort = canSort,
                        onEdit = edit,
                        onSort = { isSorting = true },
                        onDelete = { asked = template.entity.id.toString() }
                    ),
                    onRecord = { onEvent(TemplatesEvent.Record(template)) },
                    onClick = edit
                )
            }
        }
    }

    if (isSorting && templates != null) {
        SortTemplates(templates, onEvent) { isSorting = false }
    }
    templates?.find { it.entity.id.toString() == asked }?.let { template ->
        ConfirmPopup(
            title = stringResource(R.string.k3_template_delete_title, template.displayName()),
            confirm = stringResource(R.string.k3_common_delete),
            onConfirm = {
                asked = null
                onEvent(TemplatesEvent.Delete(template.entity))
            },
            onDismiss = { asked = null },
            item = { KitTile(template.tile()) }
        )
    }
    state.message?.let { Message(it, onEvent, onOpen) }
}

@Composable
private fun rowActions(
    canSort: Boolean,
    onEdit: () -> Unit,
    onSort: () -> Unit,
    onDelete: () -> Unit,
): ImmutableList<HoldAction> = listOfNotNull(
    HoldAction(stringResource(R.string.k3_common_edit), R.drawable.kit_edit, onClick = onEdit),
    HoldAction(stringResource(R.string.k3_common_sort), R.drawable.kit_sort, onClick = onSort)
        .takeIf { canSort },
    HoldAction(stringResource(R.string.k3_common_delete), R.drawable.kit_trash, isApart = true, onClick = onDelete)
).toImmutableList()

@Composable
internal fun SortTemplates(
    templates: ImmutableList<Template>,
    onEvent: (TemplatesEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = templates.map {
        OptionUi(title = it.displayName(), tile = it.tile(), key = it.entity.id)
    }
    SortSheet(
        title = stringResource(R.string.k3_common_sort),
        groups = listOf(SortGroup(null, rows)),
        onMove = { _, from, to -> onEvent(TemplatesEvent.Move(from, to)) },
        onDismiss = onDismiss,
        done = stringResource(R.string.k3_common_done)
    )
}

/** The toasts. A template without an amount opens the form of a new entry instead. */
@Composable
private fun Message(
    message: TemplatesMessage,
    onEvent: (TemplatesEvent) -> Unit,
    onOpen: (Screen) -> Unit,
) {
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    val send by rememberUpdatedState(onEvent)
    val open by rememberUpdatedState(onOpen)
    val name = (message as? TemplatesMessage.Recorded)?.template?.displayName().orEmpty()
    LaunchedEffect(message) {
        send(TemplatesEvent.MessageShown(message))
        val toast = when (message) {
            is TemplatesMessage.Recorded -> KitToast(
                text = context.getString(R.string.k3_template_recorded, name),
                action = context.getString(R.string.k3_common_undo)
            ) { send(TemplatesEvent.Undo(message.id)) }

            is TemplatesMessage.NotRecorded -> notRecorded(context, message.template) {
                open(EditTemplateScreen(templateId = message.template.entity.id, fromTransactionId = null))
            }

            is TemplatesMessage.NeedsAmount -> {
                val entity = message.template.entity
                open(
                    EditTransactionScreen(
                        initialTransactionId = null,
                        type = entity.type,
                        templateId = entity.id
                    )
                )
                null
            }

            is TemplatesMessage.Deleted -> KitToast(
                text = context.getString(R.string.k3_common_deleted),
                action = context.getString(R.string.k3_common_undo)
            ) { send(TemplatesEvent.Restore(message.template)) }

            TemplatesMessage.Undone -> KitToast(context.getString(R.string.k3_common_undone))
            TemplatesMessage.UndoFailed ->
                KitToast(context.getString(R.string.k3_common_undo_failed), isError = true)

            TemplatesMessage.NotSaved ->
                KitToast(context.getString(R.string.k3_common_not_saved), isError = true)
        }
        toast?.let(overlay::show)
    }
}

/** "Edit" leads to the template: it is the place to mend it. */
private fun notRecorded(context: Context, template: Template, onEdit: () -> Unit): KitToast {
    val isTransfer = template.entity.type == TransactionType.TRANSFER
    val isAccountGone = template.account == null || isTransfer && template.toAccount == null
    val text = if (isAccountGone) R.string.k3_template_failed_account else R.string.k3_template_failed
    return KitToast(
        text = context.getString(text),
        action = context.getString(R.string.k3_common_edit),
        isError = true,
        onAction = onEdit
    )
}
