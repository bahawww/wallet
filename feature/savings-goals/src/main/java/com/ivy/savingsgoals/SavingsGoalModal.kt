package com.ivy.savingsgoals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.design.system.FitAmountText
import com.ivy.domain.legacy.ui.IvyColorPicker
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.edit.AccountStrip
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.groupedListItemColors
import com.ivy.wallet.ui.theme.modal.ChooseIconModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalAddSave
import com.ivy.wallet.ui.theme.modal.ModalDelete
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.rememberLastShown
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.util.UUID

@Suppress("LongMethod")
@Composable
internal fun BoxWithConstraintsScope.SavingsGoalModal(
    state: SavingsGoalsState,
    onEvent: (SavingsGoalsEvent) -> Unit,
) {
    val edit = state.editing
    // The sheet keeps its content while it slides away
    val shown = rememberLastShown(edit)
    val goal = shown?.goal
    var name by rememberSaveable(shown?.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(selectEndTextFieldValue(goal?.name))
    }
    var color by rememberSaveable(shown?.id) {
        mutableIntStateOf(goal?.color ?: newGoalColor(state))
    }
    var icon by rememberSaveable(shown?.id) { mutableStateOf(goal?.icon) }
    var accountId by rememberSaveable(shown?.id) { mutableStateOf(goal?.accountId) }
    var amount by rememberSaveable(shown?.id) { mutableDoubleStateOf(goal?.target ?: 0.0) }
    var deadline by rememberSaveable(shown?.id) { mutableStateOf(goal?.deadline?.toEpochDay()) }

    var chooseIconModalVisible by remember(shown) { mutableStateOf(false) }
    var amountModalVisible by remember(shown) { mutableStateOf(false) }
    var deleteModalVisible by remember(shown) { mutableStateOf(false) }
    var accountModal by remember { mutableStateOf<AccountModalData?>(null) }

    val offered = rememberOfferedAccounts(state)
    val account = offered.find { it.id == accountId }
    val currency = account?.currency ?: state.baseCurrency

    IvyModal(
        visible = edit != null,
        dismiss = { onEvent(SavingsGoalsEvent.Dismiss) },
        PrimaryAction = {
            ModalAddSave(
                item = goal,
                enabled = state.goals != null && name.text.isNotBlank() &&
                        account != null && amount > 0.0
            ) {
                account?.let {
                    onEvent(
                        SavingsGoalsEvent.Save(
                            previousAccountId = goal?.accountId,
                            goal = SavingsGoalEntity(
                                name = name.text.trim(),
                                amount = amount,
                                deadlineEpochDay = deadline,
                                accountId = it.id,
                                color = color,
                                icon = icon
                            )
                        )
                    )
                    onEvent(SavingsGoalsEvent.Dismiss)
                }
            }
        }
    ) {
        SavingsGoalForm(
            name = name,
            color = Color(color),
            icon = icon,
            accounts = offered,
            account = account,
            amount = amount,
            currency = currency,
            deadline = deadline?.let(LocalDate::ofEpochDay),
            onNameChange = { name = it },
            onIconClick = { chooseIconModalVisible = true },
            onColorChange = { color = it.toArgb() },
            onAccountChange = { accountId = it },
            onAddAccount = {
                accountModal = AccountModalData(
                    account = null,
                    baseCurrency = state.baseCurrency,
                    balance = 0.0
                )
            },
            onAmountClick = { amountModalVisible = true },
            onDeadlineChange = { deadline = it?.toEpochDay() },
            onDelete = goal?.let { { deleteModalVisible = true } }
        )
    }

    ChooseIconModal(
        visible = chooseIconModalVisible,
        initialIcon = icon ?: "safe",
        color = Color(color),
        shape = IconShapes.feature,
        dismiss = { chooseIconModalVisible = false }
    ) {
        icon = it
    }

    val amountModalId = remember(shown, amount) { UUID.randomUUID() }
    AmountModal(
        id = amountModalId,
        visible = amountModalVisible,
        currency = currency,
        initialAmount = amount,
        dismiss = { amountModalVisible = false }
    ) {
        amount = it
    }

    AccountModal(
        modal = accountModal,
        onCreateAccount = { onEvent(SavingsGoalsEvent.CreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = { accountModal = null }
    )

    DeleteModal(
        visible = edit != null && deleteModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.record_deletion_warning, goal?.name.orEmpty()),
        dismiss = { deleteModalVisible = false }
    ) {
        goal?.let { onEvent(SavingsGoalsEvent.Delete(it.accountId)) }
        deleteModalVisible = false
        onEvent(SavingsGoalsEvent.Dismiss)
    }
}

/** Differs from the other goals from the start, so they stay easy to tell apart. */
internal fun newGoalColor(state: SavingsGoalsState): Int =
    unusedColor(state.goals.orEmpty().map { it.color })

/** An account has one goal, so those of the other goals are not offered. */
@Composable
internal fun rememberOfferedAccounts(state: SavingsGoalsState): ImmutableList<Account> {
    val offered = state.editing?.let { edit ->
        val others = state.goals.orEmpty().map { it.accountId }.toSet() -
                setOfNotNull(edit.goal?.accountId)
        state.accounts.filterNot { it.id in others }.toImmutableList()
    }
    // Kept while the sheet slides away: the goal just saved would take its own account out
    return rememberLastShown(offered) ?: persistentListOf()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Suppress("LongParameterList") // a form: one value or callback per field
@Composable
internal fun ColumnScope.SavingsGoalForm(
    name: TextFieldValue,
    color: Color,
    /** Null for the default icon. */
    icon: String?,
    accounts: ImmutableList<Account>,
    account: Account?,
    amount: Double,
    currency: String,
    deadline: LocalDate?,
    onNameChange: (TextFieldValue) -> Unit,
    onIconClick: () -> Unit,
    onColorChange: (Color) -> Unit,
    onAccountChange: (UUID) -> Unit,
    onAddAccount: () -> Unit,
    onAmountClick: () -> Unit,
    onDeadlineChange: (LocalDate?) -> Unit,
    /** Null for a new goal. */
    onDelete: (() -> Unit)?,
) {
    val editing = onDelete != null
    val nameFocus = remember { FocusRequester() }
    FocusOnStart(nameFocus, enabled = !editing)

    Spacer(Modifier.height(8.dp))

    Row(
        modifier = Modifier.padding(end = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModalTitle(
            text = stringResource(
                if (editing) R.string.edit_savings_goal else R.string.add_savings_goal
            )
        )
        if (onDelete != null) {
            Spacer(Modifier.weight(1f))
            ModalDelete(onClick = onDelete)
        }
    }

    Spacer(Modifier.height(16.dp))

    IconAndName(icon, color, name, nameFocus, onIconClick, onNameChange)

    Spacer(Modifier.height(16.dp))

    AccountStrip(
        label = stringResource(R.string.account),
        accounts = accounts,
        selected = account,
        testTag = "savings_goal_account",
        onSelect = { onAccountChange(it.id) },
        onAdd = onAddAccount
    )

    Spacer(Modifier.height(16.dp))

    AmountAndDeadline(amount, currency, deadline, onAmountClick, onDeadlineChange)

    Spacer(Modifier.height(24.dp))

    IvyColorPicker(
        selectedColor = color,
        onColorSelected = onColorChange
    )

    Spacer(Modifier.height(16.dp))
}

@Composable
private fun IconAndName(
    icon: String?,
    color: Color,
    name: TextFieldValue,
    nameFocus: FocusRequester,
    onIconClick: () -> Unit,
    onNameChange: (TextFieldValue) -> Unit,
) {
    val chooseIconLabel = stringResource(R.string.choose_icon)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GoalIcon(
            icon = icon,
            color = color,
            modifier = Modifier
                .padding(top = 8.dp) // the text field reserves this space for its label
                .clip(IconShapes.feature)
                .clickable(role = Role.Button, onClick = onIconClick)
                .semantics { contentDescription = chooseIconLabel }
                .testTag("savings_goal_icon"),
            size = 56.dp
        )
        OutlinedTextField(
            modifier = Modifier
                .weight(1f)
                .focusRequester(nameFocus),
            value = name,
            onValueChange = onNameChange,
            label = { Text(text = stringResource(R.string.your_name)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            singleLine = true,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.AmountAndDeadline(
    amount: Double,
    currency: String,
    deadline: LocalDate?,
    onAmountClick: () -> Unit,
    onDeadlineChange: (LocalDate?) -> Unit,
) {
    val ivyContext = ivyWalletCtx()
    val view = LocalView.current
    val colors = groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh)

    GroupedListItem(
        modifier = Modifier.padding(horizontal = 16.dp),
        index = 0,
        count = 2,
        onClick = onAmountClick,
        colors = colors,
        overline = { Text(text = stringResource(R.string.budget_amount)) }
    ) {
        FitAmountText(
            text = "${amount.format(currency)} $currency",
            style = MaterialTheme.typography.headlineSmall
        )
    }
    Spacer(Modifier.height(GroupedListArrangement.spacing))
    GroupedListItem(
        modifier = Modifier.padding(horizontal = 16.dp),
        index = 1,
        count = 2,
        onClick = {
            hideKeyboard(view)
            ivyContext.datePicker(initialDate = deadline) { onDeadlineChange(it) }
        },
        colors = colors,
        overline = { Text(text = stringResource(R.string.goal_deadline)) },
        trailing = deadline?.let {
            {
                IconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onDeadlineChange(null) }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear)
                    )
                }
            }
        }
    ) {
        Text(
            text = deadline?.let { formatDeadline(it) } ?: stringResource(R.string.add_date),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
