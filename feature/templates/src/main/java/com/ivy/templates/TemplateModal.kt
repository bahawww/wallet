package com.ivy.templates

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Category
import com.ivy.design.system.FitAmountText
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.ui.component.edit.AccountStrip
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.groupedListItemColors
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalDelete
import com.ivy.wallet.ui.theme.modal.ModalSave
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.modal.edit.ChooseCategoryModal
import com.ivy.wallet.ui.theme.modal.edit.rememberLastShown
import kotlinx.collections.immutable.ImmutableList
import kotlinx.serialization.json.Json
import java.util.UUID

/** A template in the sheet, together with what it points to. */
@Suppress("DataClassFunctions") // the rules between the amounts and the accounts
internal data class TemplateDraft(
    val entity: TransactionTemplateEntity,
    val account: Account?,
    val toAccount: Account?,
    val category: Category?,
) {
    private val isTransfer get() = entity.type == TransactionType.TRANSFER

    val arrivesInOtherCurrency: Boolean
        get() = isTransfer && account != null && toAccount != null &&
                account.currency != toAccount.currency

    val isValid: Boolean
        get() = entity.amount > 0 && account != null &&
                (!isTransfer || toAccount != null && toAccount.id != account.id) &&
                (!arrivesInOtherCurrency || (entity.toAmount ?: 0.0) > 0)

    /** The amount that arrives keeps its rate. */
    fun withAmount(new: Double): TransactionTemplateEntity = entity.copy(
        amount = new,
        toAmount = entity.toAmount?.takeIf { entity.amount > 0 }?.let { it * new / entity.amount }
    )

    /** An amount that arrives in another currency must be entered again. */
    fun withAccount(new: Account): TransactionTemplateEntity = entity.copy(
        accountId = new.id,
        toAmount = entity.toAmount?.takeIf { new.currency == account?.currency }
    )

    fun withToAccount(new: Account): TransactionTemplateEntity = entity.copy(
        toAccountId = new.id,
        toAmount = entity.toAmount?.takeIf { new.currency == toAccount?.currency }
    )

    /** What is stored. A category that was deleted is dropped. */
    fun cleaned(): TransactionTemplateEntity = entity.copy(
        title = entity.title?.trim()?.takeIf { it.isNotEmpty() },
        toAmount = entity.toAmount?.takeIf { arrivesInOtherCurrency },
        categoryId = category?.id?.value,
    )
}

@Suppress("LongMethod")
@Composable
internal fun BoxWithConstraintsScope.TemplateModal(
    state: TemplatesState,
    onEvent: (TemplatesEvent) -> Unit,
) {
    val edit = state.editing
    // The sheet keeps its content while it slides away
    val shown = rememberLastShown(edit) ?: return
    val template = shown.template
    var entity by rememberSaveable(shown.id, stateSaver = EntitySaver) {
        mutableStateOf(template.entity)
    }
    val draft = remember(entity, state.accounts, state.categories) {
        TemplateDraft(
            entity = entity,
            account = state.accounts.find { it.id == entity.accountId },
            toAccount = state.accounts.find { it.id == entity.toAccountId },
            category = state.categories.find { it.id.value == entity.categoryId },
        )
    }

    var amountModalVisible by remember(shown.id) { mutableStateOf(false) }
    var receivedModalVisible by remember(shown.id) { mutableStateOf(false) }
    var categoriesVisible by remember(shown.id) { mutableStateOf(false) }
    var deleteModalVisible by remember(shown.id) { mutableStateOf(false) }
    var accountModal by remember { mutableStateOf<AccountModalData?>(null) }
    var categoryModal by remember { mutableStateOf<CategoryModalData?>(null) }
    val currency = draft.account?.currency ?: state.baseCurrency
    val toCurrency = draft.toAccount?.currency ?: state.baseCurrency

    IvyModal(
        visible = edit != null,
        dismiss = { onEvent(TemplatesEvent.Dismiss) },
        PrimaryAction = {
            ModalSave(enabled = edit != null && draft.isValid) {
                onEvent(TemplatesEvent.Save(draft.cleaned()))
                onEvent(TemplatesEvent.Dismiss)
            }
        }
    ) {
        TemplateForm(
            draft = draft,
            accounts = state.accounts,
            currency = currency,
            toCurrency = toCurrency,
            onChange = { entity = it },
            onAddAccount = {
                accountModal = AccountModalData(
                    account = null,
                    baseCurrency = state.baseCurrency,
                    balance = 0.0
                )
            },
            onAmountClick = { amountModalVisible = true },
            onReceivedClick = { receivedModalVisible = true },
            onCategoryClick = { categoriesVisible = true },
            onDelete = { deleteModalVisible = true }
        )
    }

    AmountModal(
        id = remember(shown.id, draft.entity.amount) { UUID.randomUUID() },
        visible = amountModalVisible,
        currency = currency,
        initialAmount = draft.entity.amount,
        dismiss = { amountModalVisible = false }
    ) {
        entity = draft.withAmount(it)
    }

    AmountModal(
        id = remember(shown.id, draft.entity.toAmount) { UUID.randomUUID() },
        visible = receivedModalVisible,
        currency = toCurrency,
        initialAmount = draft.entity.toAmount,
        dismiss = { receivedModalVisible = false }
    ) {
        entity = entity.copy(toAmount = it)
    }

    ChooseCategoryModal(
        visible = categoriesVisible,
        initialCategory = draft.category,
        categories = state.categories,
        showCategoryModal = { categoryModal = CategoryModalData(it) },
        onCategoryChanged = { entity = entity.copy(categoryId = it?.id?.value) },
        dismiss = { categoriesVisible = false }
    )

    CategoryModal(
        modal = categoryModal,
        onCreateCategory = { onEvent(TemplatesEvent.CreateCategory(it)) },
        onEditCategory = { onEvent(TemplatesEvent.EditCategory(it)) },
        dismiss = { categoryModal = null }
    )

    AccountModal(
        modal = accountModal,
        onCreateAccount = { onEvent(TemplatesEvent.CreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = { accountModal = null }
    )

    DeleteModal(
        visible = edit != null && deleteModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.record_deletion_warning, template.displayName()),
        dismiss = { deleteModalVisible = false }
    ) {
        onEvent(TemplatesEvent.Delete(template.entity.id))
        deleteModalVisible = false
        onEvent(TemplatesEvent.Dismiss)
    }
}

private val EntitySaver = Saver<TransactionTemplateEntity, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<TransactionTemplateEntity>(it) }
)

@Suppress("LongParameterList", "LongMethod") // a form: one value or callback per field
@Composable
internal fun ColumnScope.TemplateForm(
    draft: TemplateDraft,
    accounts: ImmutableList<Account>,
    currency: String,
    toCurrency: String,
    onChange: (TransactionTemplateEntity) -> Unit,
    onAddAccount: () -> Unit,
    onAmountClick: () -> Unit,
    onReceivedClick: () -> Unit,
    onCategoryClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val isTransfer = draft.entity.type == TransactionType.TRANSFER

    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.padding(end = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModalTitle(text = stringResource(R.string.edit_template))
        Spacer(Modifier.weight(1f))
        ModalDelete(onClick = onDelete)
    }
    Spacer(Modifier.height(16.dp))

    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        value = draft.entity.title.orEmpty(),
        onValueChange = { onChange(draft.entity.copy(title = it)) },
        label = { Text(text = stringResource(R.string.your_name)) },
        placeholder = {
            Text(text = draft.category?.name?.value ?: stringResource(draft.entity.type.label()))
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        singleLine = true,
    )
    Spacer(Modifier.height(16.dp))

    AccountStrip(
        label = stringResource(if (isTransfer) R.string.from else R.string.account),
        accounts = accounts,
        selected = draft.account,
        testTag = "template_account",
        onSelect = { onChange(draft.withAccount(it)) },
        onAdd = onAddAccount
    )
    if (isTransfer) {
        Spacer(Modifier.height(8.dp))
        AccountStrip(
            label = stringResource(R.string.to),
            accounts = accounts,
            selected = draft.toAccount,
            testTag = "template_to_account",
            onSelect = { onChange(draft.withToAccount(it)) },
            onAdd = onAddAccount
        )
    }
    Spacer(Modifier.height(16.dp))

    val categoryIndex = if (draft.arrivesInOtherCurrency) 2 else 1
    val count = categoryIndex + 1
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        AmountRow(
            index = 0,
            count = count,
            label = stringResource(R.string.budget_amount),
            amount = "${draft.entity.amount.format(currency)} $currency",
            onClick = onAmountClick
        )
        if (draft.arrivesInOtherCurrency) {
            AmountRow(
                index = 1,
                count = count,
                label = stringResource(R.string.template_amount_received),
                amount = "${(draft.entity.toAmount ?: 0.0).format(toCurrency)} $toCurrency",
                onClick = onReceivedClick
            )
        }
        GroupedListItem(
            index = categoryIndex,
            count = count,
            onClick = onCategoryClick,
            colors = sheetRowColors(),
            leading = {
                CategoryIcon(
                    iconName = draft.category?.icon?.id,
                    color = draft.category?.let { Color(it.color.value) }
                        ?: MaterialTheme.colorScheme.outline
                )
            }
        ) {
            Text(
                text = draft.category?.name?.value ?: stringResource(R.string.add_category),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun sheetRowColors(): ListItemColors =
    groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AmountRow(
    index: Int,
    count: Int,
    label: String,
    amount: String,
    onClick: () -> Unit,
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        colors = sheetRowColors(),
        overline = { Text(text = label) }
    ) {
        FitAmountText(text = amount, style = MaterialTheme.typography.headlineSmall)
    }
}
