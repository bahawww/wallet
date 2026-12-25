package com.ivy.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.numberLabel
import com.ivy.design.system.pairNumber
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.GroupedSwitchItem
import com.ivy.ui.component.OptionChip
import com.ivy.wallet.domain.deprecated.logic.model.CreateBudgetData
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalAddSave
import com.ivy.wallet.ui.theme.modal.ModalDelete
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import java.util.UUID

@Deprecated("Old design system. Use `:ivy-design` and Material3")
data class BudgetModalData(
    val budget: Budget?,

    val baseCurrency: String,
    val categories: List<Category>,
    val accounts: List<Account>,

    val id: UUID = UUID.randomUUID(),
    val autoFocusKeyboard: Boolean = true,
)

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Suppress("LongMethod")
@Composable
fun BoxWithConstraintsScope.BudgetModal(
    modal: BudgetModalData?,

    onCreate: (CreateBudgetData) -> Unit,
    onEdit: (budget: Budget, rollover: Boolean) -> Unit,
    onDelete: (Budget) -> Unit,
    dismiss: () -> Unit
) {
    val initialBudget = modal?.budget
    val currency = modal?.baseCurrency ?: ""
    var nameTextFieldValue by rememberSaveable(modal?.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(selectEndTextFieldValue(initialBudget?.name))
    }
    var amount by rememberSaveable(modal?.id) {
        mutableDoubleStateOf(initialBudget?.amount ?: 0.0)
    }
    var categoryIds by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.budget?.parseCategoryIds() ?: emptyList())
    }
    var accountIds by remember(modal) {
        mutableStateOf(modal?.budget?.parseAccountIds() ?: emptyList())
    }

    var period by rememberSaveable(modal?.id) {
        mutableStateOf(initialBudget?.period ?: IntervalType.MONTH)
    }
    var rollover by rememberSaveable(modal?.id) {
        mutableStateOf(initialBudget?.rolloverSince != null)
    }

    var amountModalVisible by remember(modal) { mutableStateOf(false) }
    var deleteModalVisible by remember(modal) { mutableStateOf(false) }

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalAddSave(
                item = modal?.budget,
                enabled = nameTextFieldValue.text.isNotNullOrBlank() && amount > 0.0
            ) {
                if (initialBudget != null) {
                    onEdit(
                        initialBudget.copy(
                            name = nameTextFieldValue.text.trim(),
                            amount = amount,
                            categoryIdsSerialized = Budget.serialize(categoryIds),
                            accountIdsSerialized = Budget.serialize(accountIds),
                            period = period
                        ),
                        rollover
                    )
                } else {
                    onCreate(
                        CreateBudgetData(
                            name = nameTextFieldValue.text.trim(),
                            amount = amount,
                            categoryIdsSerialized = Budget.serialize(categoryIds),
                            accountIdsSerialized = Budget.serialize(accountIds),
                            period = period,
                            rollover = rollover
                        )
                    )
                }

                dismiss()
            }
        }
    ) {
        val nameFocus = remember { FocusRequester() }
        LaunchedEffect(modal) {
            if (modal?.autoFocusKeyboard == true) {
                nameFocus.requestFocus()
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.padding(end = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModalTitle(
                text = if (modal?.budget != null) {
                    stringResource(R.string.edit_budget)
                } else {
                    stringResource(R.string.create_budget)
                }
            )

            if (initialBudget != null) {
                Spacer(Modifier.weight(1f))

                ModalDelete {
                    deleteModalVisible = true
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .focusRequester(nameFocus),
            value = nameTextFieldValue,
            onValueChange = { nameTextFieldValue = it },
            label = { Text(text = stringResource(R.string.budget_name)) },
            singleLine = true,
        )

        Spacer(Modifier.height(16.dp))

        GroupedListItem(
            modifier = Modifier.padding(horizontal = 16.dp),
            index = 0,
            count = 1,
            onClick = { amountModalVisible = true },
            onSheet = true,
            overline = { Text(text = stringResource(R.string.budget_amount)) }
        ) {
            FitAmountText(
                text = "${amount.format(currency)} $currency",
                style = MaterialTheme.typography.pairNumber
            )
        }

        Spacer(Modifier.height(16.dp))

        BudgetPeriodFields(
            period = period,
            rollover = rollover,
            onPeriodChange = { period = it },
            onRolloverChange = { rollover = it }
        )

        Spacer(Modifier.height(16.dp))

        CategoriesRow(
            categories = modal?.categories ?: emptyList(),
            budgetCategoryIds = categoryIds,
            onSetBudgetCategoryIds = {
                categoryIds = it
            }
        )

        Spacer(Modifier.height(16.dp))
    }

    val amountModalId = remember(modal, amount) {
        UUID.randomUUID()
    }
    AmountModal(
        id = amountModalId,
        visible = amountModalVisible,
        currency = currency,
        initialAmount = amount,
        dismiss = { amountModalVisible = false }
    ) {
        amount = it
    }

    DeleteModal(
        visible = deleteModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(
            R.string.confirm_budget_deletion_warning,
            nameTextFieldValue.text
        ),
        dismiss = { deleteModalVisible = false }
    ) {
        if (initialBudget != null) {
            onDelete(initialBudget)
        }
        deleteModalVisible = false
        dismiss()
    }
}

@Composable
internal fun ColumnScope.BudgetPeriodFields(
    period: IntervalType,
    rollover: Boolean,
    onPeriodChange: (IntervalType) -> Unit,
    onRolloverChange: (Boolean) -> Unit,
) {
    ConnectedChoice(
        modifier = Modifier.padding(horizontal = 24.dp),
        options = listOf(IntervalType.MONTH, IntervalType.WEEK),
        selected = period,
        onSelect = onPeriodChange,
        label = { periodName(it) }
    )

    Spacer(Modifier.height(8.dp))

    GroupedSwitchItem(
        modifier = Modifier.padding(horizontal = 16.dp),
        index = 0,
        count = 1,
        checked = rollover,
        onCheckedChange = onRolloverChange,
        onSheet = true,
        supporting = {
            Text(
                text = stringResource(
                    if (period == IntervalType.WEEK) {
                        R.string.budget_rollover_week
                    } else {
                        R.string.budget_rollover_month
                    }
                )
            )
        }
    ) {
        Text(text = stringResource(R.string.budget_rollover))
    }
}

@Composable
private fun CategoriesRow(
    categories: List<Category>,
    budgetCategoryIds: List<UUID>,
    onSetBudgetCategoryIds: (List<UUID>) -> Unit,
) {
    Text(
        modifier = Modifier.padding(horizontal = 24.dp),
        text = determineBudgetType(budgetCategoryIds.size),
        style = MaterialTheme.typography.numberLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(8.dp))

    FlowRow(
        modifier = Modifier
            .testTag("budget_categories_row")
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEach { category ->
            val selected = budgetCategoryIds.contains(category.id.value)
            OptionChip(
                text = category.name.value,
                isSelected = selected,
                onClick = {
                    if (selected) {
                        onSetBudgetCategoryIds(budgetCategoryIds.filter { it != category.id.value })
                    } else {
                        onSetBudgetCategoryIds(budgetCategoryIds.plus(category.id.value))
                    }
                },
                icon = {
                    ItemIconSDefaultIcon(
                        modifier = Modifier.size(20.dp),
                        iconName = category.icon?.id,
                        defaultIcon = R.drawable.ic_custom_category,
                        tint = LocalContentColor.current
                    )
                }
            )
        }

        DeletedCategoriesChip(
            deletedIds = deletedCategoryIds(budgetCategoryIds, categories),
            onRemove = { onSetBudgetCategoryIds(budgetCategoryIds - it.toSet()) }
        )
    }
}

@Composable
private fun DeletedCategoriesChip(
    deletedIds: List<UUID>,
    onRemove: (List<UUID>) -> Unit,
) {
    if (deletedIds.isEmpty()) return

    OptionChip(
        text = stringResource(R.string.deleted_category),
        isSelected = true,
        onClick = { onRemove(deletedIds) },
    )
}

@Preview
@Composable
private fun Preview_create() {
    IvyWalletPreview {
        val cat1 = Category(
            name = NotBlankTrimmedString.unsafe("Science"),
            color = ColorInt(MaterialTheme.colorScheme.tertiary.toArgb()),
            icon = IconAsset.unsafe("atom"),
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )

        BudgetModal(
            modal = BudgetModalData(
                budget = null,
                baseCurrency = "BGN",
                categories = listOf(
                    cat1,
                    Category(
                        name = NotBlankTrimmedString.unsafe("Pet"),
                        color = ColorInt(MaterialTheme.colorScheme.error.toArgb()),
                        icon = IconAsset.unsafe("pet"),
                        id = CategoryId(UUID.randomUUID()),
                        orderNum = 0.0,
                    ),
                    Category(
                        name = NotBlankTrimmedString.unsafe("Home"),
                        color = ColorInt(MaterialTheme.colorScheme.primary.toArgb()),
                        icon = null,
                        id = CategoryId(UUID.randomUUID()),
                        orderNum = 0.0,
                    ),
                ),
                accounts = emptyList()
            ),
            onCreate = {},
            onEdit = { _, _ -> },
            onDelete = {}
        ) {
        }
    }
}

@Preview
@Composable
private fun Preview_edit() {
    IvyWalletPreview {
        val cat1 = Category(
            name = NotBlankTrimmedString.unsafe("Science"),
            color = ColorInt(MaterialTheme.colorScheme.tertiary.toArgb()),
            icon = IconAsset.unsafe("atom"),
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )

        BudgetModal(
            modal = BudgetModalData(
                budget = Budget(
                    name = "Shopping",
                    amount = 1250.0,
                    accountIdsSerialized = null,
                    categoryIdsSerialized = null,
                    orderId = 0.0,
                    period = IntervalType.MONTH,
                    rolloverSince = null,
                    rolloverBase = 0.0
                ),
                baseCurrency = "BGN",
                categories = listOf(
                    cat1,
                    Category(
                        name = NotBlankTrimmedString.unsafe("Pet"),
                        color = ColorInt(MaterialTheme.colorScheme.error.toArgb()),
                        icon = IconAsset.unsafe("pet"),
                        id = CategoryId(UUID.randomUUID()),
                        orderNum = 0.0,
                    ),
                    Category(
                        name = NotBlankTrimmedString.unsafe("Home"),
                        color = ColorInt(MaterialTheme.colorScheme.primary.toArgb()),
                        icon = null,
                        id = CategoryId(UUID.randomUUID()),
                        orderNum = 0.0,
                    ),
                ),
                accounts = emptyList()
            ),
            onCreate = {},
            onEdit = { _, _ -> },
            onDelete = {}
        ) {
        }
    }
}
