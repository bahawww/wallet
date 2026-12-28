package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.Screen
import com.ivy.ui.R
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.CategorySheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.TextSheet

@Composable
internal fun FormSheets(
    sheet: FormSheet,
    state: EditTemplateState,
    draft: TemplateDraft,
    onChange: (TransactionTemplateEntity) -> Unit,
    onNewAccount: (FormSheet) -> Unit,
    onOpen: (Screen) -> Unit,
    onDismiss: () -> Unit,
) {
    when (sheet) {
        FormSheet.Account, FormSheet.ToAccount -> {
            val isTo = sheet == FormSheet.ToAccount
            val isTransfer = draft.entity.type == TransactionType.TRANSFER
            val from = if (isTransfer) R.string.k3_common_from else R.string.k3_common_account
            AccountSheet(
                accounts = state.accounts.map { it.toUi() },
                choice = KitChoice.One(if (isTo) draft.entity.toAccountId else draft.entity.accountId) { id ->
                    state.accounts.find { it.id.value == id }?.let {
                        onChange(if (isTo) draft.withToAccount(it) else draft.withAccount(it))
                    }
                },
                onDismiss = onDismiss,
                title = stringResource(if (isTo) R.string.k3_common_to else from),
                onNew = { onNewAccount(sheet) },
                onEdit = { onOpen(EditAccountScreen(accountId = it)) }
            )
        }

        FormSheet.Received -> {
            val currency = draft.toAccount?.asset?.code.orEmpty()
            AmountSheet(
                title = stringResource(R.string.k3_common_received),
                entry = rememberKitEntry(
                    value = draft.entity.toAmount ?: 0.0,
                    currency = currency,
                    replaces = true
                ),
                onSave = {
                    onChange(draft.entity.copy(toAmount = it))
                    onDismiss()
                },
                onDismiss = onDismiss
            )
        }

        FormSheet.Category -> CategorySheetOf(state, draft, onChange, onOpen, onDismiss)
        FormSheet.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.entity.description.orEmpty(),
            onSave = {
                onChange(draft.entity.copy(description = it.takeIf { text -> text.isNotBlank() }))
                onDismiss()
            },
            onDismiss = onDismiss,
            placeholder = stringResource(R.string.k3_input_note_hint),
            isOptional = true,
            isNote = true
        )
    }
}

@Composable
private fun CategorySheetOf(
    state: EditTemplateState,
    draft: TemplateDraft,
    onChange: (TransactionTemplateEntity) -> Unit,
    onOpen: (Screen) -> Unit,
    onDismiss: () -> Unit,
) {
    val type = draft.entity.type
    val categories = when (type) {
        TransactionType.EXPENSE -> state.expenseCategories
        TransactionType.INCOME -> state.incomeCategories
        TransactionType.TRANSFER -> state.categories
    }
    // A category that a transfer makes is one of expense
    val newType = if (type == TransactionType.TRANSFER) TransactionType.EXPENSE else type
    CategorySheet(
        categories = categories.map { it.toUi(newType) },
        choice = KitChoice.One(draft.category?.id?.value) { onChange(draft.entity.copy(categoryId = it)) },
        onDismiss = onDismiss,
        onNew = { onOpen(EditCategoryScreen(categoryId = null, type = newType, name = null)) },
        onEdit = { onOpen(EditCategoryScreen(categoryId = it, type = newType, name = null)) }
    )
}
