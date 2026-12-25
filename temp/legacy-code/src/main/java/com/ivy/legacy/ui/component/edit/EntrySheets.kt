package com.ivy.legacy.ui.component.edit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.OptionChip
import com.ivy.ui.component.PrimaryButton
import com.ivy.wallet.ui.theme.components.IvyOutlinedTextField
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalTitle

private const val SuggestionsLimit = 10

/** An option of a sheet. The [icon] is only for one that is not an account or a category. */
private class PickOption<out T>(
    val item: T?,
    val name: String,
    val testTag: String,
    @param:DrawableRes val icon: Int? = null,
    val onClick: () -> Unit,
)

/**
 * Choose an account. A tap applies it at once and closes the sheet.
 *
 * @param onOther for a transfer to someone who has no account here.
 */
@Suppress("LongParameterList")
@Composable
fun BoxScope.AccountSheet(
    visible: Boolean,
    title: String,
    accounts: List<Account>,
    selected: Account?,
    onSelect: (Account) -> Unit,
    onAdd: () -> Unit,
    dismiss: () -> Unit,
    onOther: (() -> Unit)? = null,
) {
    IvyModal(visible = visible, dismiss = dismiss, PrimaryAction = {}, scrollState = null) {
        AccountOptions(
            title = title,
            accounts = accounts,
            selected = selected,
            onSelect = {
                dismiss()
                onSelect(it)
            },
            onAdd = {
                dismiss()
                onAdd()
            },
            onOther = onOther?.let {
                {
                    dismiss()
                    it()
                }
            }
        )
    }
}

@Composable
internal fun AccountOptions(
    title: String,
    accounts: List<Account>,
    selected: Account?,
    onSelect: (Account) -> Unit,
    onAdd: () -> Unit,
    onOther: (() -> Unit)?,
) {
    val options = accounts.map { account ->
        PickOption(
            item = account,
            name = account.name,
            testTag = "account_option",
            onClick = { onSelect(account) }
        )
    } + listOfNotNull(
        onOther?.let {
            PickOption(
                item = null,
                name = stringResource(R.string.someone_else),
                testTag = "transfer_to_other",
                icon = R.drawable.ic_custom_people,
                onClick = it
            )
        },
        PickOption(
            item = null,
            name = stringResource(R.string.add_account),
            testTag = "add_account_option",
            icon = R.drawable.ic_add,
            onClick = onAdd
        )
    )
    PickList(
        title = title,
        options = options,
        isSelected = { it.id == selected?.id },
        onEdit = null
    ) { AccountIcon(iconName = it.icon) }
}

/** Choose a category. A tap applies it at once and closes the sheet. A long press edits it. */
@Suppress("LongParameterList")
@Composable
fun BoxScope.CategorySheet(
    visible: Boolean,
    categories: List<Category>,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    onEdit: (Category) -> Unit,
    onAdd: () -> Unit,
    dismiss: () -> Unit,
) {
    IvyModal(visible = visible, dismiss = dismiss, PrimaryAction = {}, scrollState = null) {
        CategoryOptions(
            categories = categories,
            selected = selected,
            onSelect = {
                dismiss()
                onSelect(it)
            },
            onEdit = onEdit,
            onAdd = {
                dismiss()
                onAdd()
            }
        )
    }
}

@Composable
internal fun CategoryOptions(
    categories: List<Category>,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    onEdit: (Category) -> Unit,
    onAdd: () -> Unit,
) {
    val options = categories.map { category ->
        PickOption(
            item = category,
            name = category.name.value,
            testTag = "category_option",
            onClick = { onSelect(category) }
        )
    } + listOfNotNull(
        selected?.let {
            PickOption(
                item = null,
                name = stringResource(R.string.unspecified),
                testTag = "no_category_option",
                icon = R.drawable.ic_close,
                onClick = { onSelect(null) }
            )
        },
        PickOption(
            item = null,
            name = stringResource(R.string.add_category),
            testTag = "add_category_option",
            icon = R.drawable.ic_add,
            onClick = onAdd
        )
    )
    PickList(
        title = stringResource(R.string.csv_col_category),
        options = options,
        isSelected = { it.id == selected?.id },
        onEdit = onEdit
    ) { CategoryIcon(iconName = it.icon?.id) }
}

@Composable
private fun <T : Any> PickList(
    title: String,
    options: List<PickOption<T>>,
    isSelected: (T) -> Boolean,
    onEdit: ((T) -> Unit)?,
    icon: @Composable (T) -> Unit,
) {
    ModalTitle(text = title)
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp)) {
        itemsIndexed(options) { index, option ->
            val isChosen = option.item?.let(isSelected) == true
            GroupedListItem(
                modifier = Modifier
                    .testTag(option.testTag)
                    .semantics { selected = isChosen },
                index = index,
                count = options.size,
                onSheet = true,
                onClick = option.onClick,
                onLongClick = option.item?.let { item -> onEdit?.let { edit -> { edit(item) } } },
                leading = {
                    if (option.item != null) icon(option.item) else option.icon?.let { IconCircle(it) }
                },
                trailing = if (isChosen) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_done),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    null
                }
            ) {
                Text(text = option.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * The name of an entry, and names that were used before.
 *
 * @param onType asks for the suggestions of what is typed. Only [onSave] changes the entry.
 */
@Composable
fun BoxScope.NameSheet(
    visible: Boolean,
    name: String?,
    suggestions: Set<String>,
    onType: (String) -> Unit,
    onSave: (String) -> Unit,
    dismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(selectEndTextFieldValue(name)) }
    LaunchedEffect(visible) {
        if (visible) {
            text = selectEndTextFieldValue(name)
            onType(name.orEmpty())
        }
    }
    val save: (String) -> Unit = {
        dismiss()
        onSave(it)
    }
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            PrimaryButton(
                modifier = Modifier.testTag("name_save"),
                text = stringResource(R.string.save),
                onClick = { save(text.text) }
            )
        }
    ) {
        val focus = remember { FocusRequester() }
        FocusOnStart(focus)
        NameForm(
            modifier = Modifier.focusRequester(focus),
            name = text,
            suggestions = suggestions,
            onNameChange = {
                val isEdited = it.text != text.text
                text = it
                if (isEdited) onType(it.text)
            },
            onSuggestion = save,
            onDone = { save(text.text) }
        )
    }
}

/** @param modifier of the text field. */
@Composable
internal fun NameForm(
    name: TextFieldValue,
    suggestions: Set<String>,
    onNameChange: (TextFieldValue) -> Unit,
    onSuggestion: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column {
        ModalTitle(text = stringResource(R.string.your_name))
        IvyOutlinedTextField(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 24.dp, top = 16.dp, end = 24.dp)
                .testTag("input_field"),
            value = name,
            hint = null,
            validateInput = { true },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            onValueChanged = onNameChange
        )
        // Keeps its height, because the suggestions change with every letter
        Row(
            modifier = Modifier
                .heightIn(min = 64.dp)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 12.dp, end = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.take(SuggestionsLimit).forEach { suggestion ->
                OptionChip(
                    text = suggestion,
                    isSelected = false,
                    onClick = { onSuggestion(suggestion) }
                )
            }
        }
    }
}

/** Asks before something is deleted for good. A [description] is only for what else goes with it. */
@Composable
fun BoxScope.DeleteSheet(
    visible: Boolean,
    name: String,
    onDelete: () -> Unit,
    dismiss: () -> Unit,
    description: String? = null,
) {
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ConfirmDelete {
                dismiss()
                onDelete()
            }
        }
    ) {
        DeleteQuestion(name, description)
    }
}

@Composable
internal fun ConfirmDelete(onClick: () -> Unit) {
    PrimaryButton(
        modifier = Modifier.testTag("delete_confirm"),
        text = stringResource(R.string.delete),
        containerColor = DeleteColor,
        contentColor = Color.White,
        onClick = onClick
    )
}

@Composable
internal fun DeleteQuestion(name: String, description: String?) {
    ModalTitle(text = stringResource(R.string.delete_named, name))
    description?.let {
        Text(
            modifier = Modifier.padding(start = 24.dp, top = 8.dp, end = 24.dp),
            text = it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
