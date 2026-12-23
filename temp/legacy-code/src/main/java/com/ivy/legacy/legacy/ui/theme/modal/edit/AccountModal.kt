package com.ivy.wallet.ui.theme.modal.edit

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.Green
import com.ivy.design.system.FitAmountText
import com.ivy.domain.legacy.ui.IvyColorPicker
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.onScreenStart
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.legacy.utils.toUpperCaseLocal
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.groupedListItemColors
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.ui.theme.modal.ChooseIconModal
import com.ivy.wallet.ui.theme.modal.CurrencyModal
import com.ivy.wallet.ui.theme.modal.InlineIconPicker
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalAddSave
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.util.UUID

data class AccountModalData(
    val account: Account?,
    val baseCurrency: String,
    val balance: Double,
    val adjustBalanceMode: Boolean = false,
    val forceNonZeroBalance: Boolean = false,
    val autoFocusKeyboard: Boolean = true,
    val id: UUID = UUID.randomUUID()
)

@Composable
fun BoxWithConstraintsScope.AccountModal(
    modal: AccountModalData?,
    onCreateAccount: (CreateAccountData) -> Unit,
    onEditAccount: (Account, balance: Double) -> Unit,
    dismiss: () -> Unit,
) {
    val shown = rememberLastShown(modal)
    val account = shown?.account
    var nameTextFieldValue by remember(shown) {
        mutableStateOf(selectEndTextFieldValue(account?.name))
    }
    var color by remember(shown) {
        mutableStateOf(account?.color?.let { Color(it) } ?: Green)
    }
    var amount by remember(shown) {
        mutableStateOf(shown?.balance ?: 0.0)
    }
    var currencyCode by remember(shown) {
        mutableStateOf(account?.currency ?: shown?.baseCurrency ?: "")
    }
    var icon by remember(shown) {
        mutableStateOf(account?.icon)
    }
    var includeInBalance by remember(shown) {
        mutableStateOf(account?.includeInBalance ?: true)
    }

    var amountModalVisible by remember { mutableStateOf(false) }
    var currencyModalVisible by remember { mutableStateOf(false) }
    var chooseIconModalVisible by remember(shown) {
        mutableStateOf(false)
    }

    val forceNonZeroBalance = shown?.forceNonZeroBalance ?: false

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalAddSave(
                item = account,
                enabled = modal != null &&
                    nameTextFieldValue.text.isNotNullOrBlank() &&
                    (!forceNonZeroBalance || amount > 0)
            ) {
                save(
                    account = account,
                    nameTextFieldValue = nameTextFieldValue,
                    currency = currencyCode,
                    color = color,
                    icon = icon,
                    amount = amount,
                    includeInBalance = includeInBalance,

                    onCreateAccount = onCreateAccount,
                    onEditAccount = onEditAccount,
                    dismiss = dismiss
                )
            }
        }
    ) {
        onScreenStart {
            if (shown?.adjustBalanceMode == true) {
                amountModalVisible = true
            }
        }

        AccountForm(
            title = stringResource(
                if (account != null) R.string.edit_account else R.string.new_account
            ),
            name = nameTextFieldValue,
            color = color,
            icon = icon,
            currencyCode = currencyCode,
            balance = amount,
            includeInBalance = includeInBalance,
            autoFocusKeyboard = shown?.autoFocusKeyboard ?: true,
            onNameChange = { nameTextFieldValue = it },
            onColorChange = { color = it },
            onIconChange = { icon = it },
            onIncludeInBalanceChange = { includeInBalance = it },
            onCurrencyClick = { currencyModalVisible = true },
            onBalanceClick = { amountModalVisible = true },
            onShowAllIcons = { chooseIconModalVisible = true }
        )
    }

    val amountModalId = remember(shown, amount) {
        UUID.randomUUID()
    }
    AmountModal(
        id = amountModalId,
        visible = amountModalVisible,
        currency = currencyCode,
        initialAmount = amount,
        showPlusMinus = true,
        dismiss = { amountModalVisible = false }
    ) { newAmount ->
        amount = newAmount

        if (shown?.adjustBalanceMode == true) {
            save(
                account = account,
                nameTextFieldValue = nameTextFieldValue,
                currency = currencyCode,
                color = color,
                icon = icon,
                amount = newAmount,
                includeInBalance = includeInBalance,

                onCreateAccount = onCreateAccount,
                onEditAccount = onEditAccount,
                dismiss = dismiss
            )
        }
    }

    CurrencyModal(
        title = stringResource(R.string.choose_currency),
        initialCurrency = IvyCurrency.fromCode(currencyCode),
        visible = currencyModalVisible,
        dismiss = { currencyModalVisible = false }
    ) {
        currencyCode = it
    }

    ChooseIconModal(
        visible = chooseIconModalVisible,
        initialIcon = icon ?: "account",
        color = color,
        shape = IconShapes.account,
        dismiss = { chooseIconModalVisible = false }
    ) {
        icon = it
    }
}

private fun save(
    account: Account?,
    nameTextFieldValue: TextFieldValue,
    currency: String,
    color: Color,
    icon: String?,
    amount: Double,
    includeInBalance: Boolean,

    onCreateAccount: (CreateAccountData) -> Unit,
    onEditAccount: (Account, balance: Double) -> Unit,
    dismiss: () -> Unit
) {
    if (account != null) {
        onEditAccount(
            account.copy(
                name = nameTextFieldValue.text.trim(),
                currency = currency,
                includeInBalance = includeInBalance,
                icon = icon,
                color = color.toArgb()
            ),
            amount
        )
    } else {
        onCreateAccount(
            CreateAccountData(
                name = nameTextFieldValue.text.trim(),
                currency = currency,
                color = color,
                icon = icon,
                balance = amount,
                includeBalance = includeInBalance
            )
        )
    }

    dismiss()
}

@Composable
internal fun ColumnScope.AccountForm(
    title: String,
    name: TextFieldValue,
    color: Color,
    icon: String?,
    currencyCode: String,
    balance: Double,
    includeInBalance: Boolean,
    autoFocusKeyboard: Boolean,
    onNameChange: (TextFieldValue) -> Unit,
    onColorChange: (Color) -> Unit,
    onIconChange: (String) -> Unit,
    onIncludeInBalanceChange: (Boolean) -> Unit,
    onCurrencyClick: () -> Unit,
    onBalanceClick: () -> Unit,
    onShowAllIcons: () -> Unit
) {
    ModalTitle(text = title)
    ItemPreviewAndName(
        hint = stringResource(R.string.account_name),
        defaultIcon = R.drawable.ic_custom_account_m,
        color = color,
        shape = IconShapes.account,
        icon = icon,
        autoFocusKeyboard = autoFocusKeyboard,
        name = name,
        onNameChange = onNameChange,
        onIconClick = onShowAllIcons
    )
    MoneyRows(
        currencyCode = currencyCode,
        balance = balance,
        includeInBalance = includeInBalance,
        onIncludeInBalanceChange = onIncludeInBalanceChange,
        onCurrencyClick = onCurrencyClick,
        onBalanceClick = onBalanceClick
    )
    Spacer(Modifier.height(12.dp))
    InlineIconPicker(
        selectedIcon = icon ?: "account",
        color = color,
        shape = IconShapes.account,
        onIconSelected = onIconChange,
        onShowAll = onShowAllIcons
    )
    Spacer(Modifier.height(24.dp))
    IvyColorPicker(
        selectedColor = color,
        onColorSelected = onColorChange
    )
    Spacer(Modifier.height(16.dp))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoneyRows(
    currencyCode: String,
    balance: Double,
    includeInBalance: Boolean,
    onIncludeInBalanceChange: (Boolean) -> Unit,
    onCurrencyClick: () -> Unit,
    onBalanceClick: () -> Unit
) {
    val colors = groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh)
    val balanceText = "${balance.format(currencyCode)} $currencyCode"
    val longBalance = balanceText.length * LocalDensity.current.fontScale > MaxTrailingChars
    val balanceContent: @Composable () -> Unit = {
        FitAmountText(
            text = balanceText,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        GroupedListItem(
            modifier = Modifier.testTag("account_modal_currency"),
            index = 0,
            count = MONEY_ROWS,
            colors = colors,
            onClick = onCurrencyClick,
            supporting = {
                Text(
                    text = IvyCurrency.fromCode(currencyCode)?.name.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            trailing = {
                Text(
                    text = currencyCode.toUpperCaseLocal(),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        ) {
            Text(text = stringResource(R.string.currency))
        }
        GroupedListItem(
            modifier = Modifier.testTag("amount_balance"),
            index = 1,
            count = MONEY_ROWS,
            colors = colors,
            onClick = onBalanceClick,
            supporting = balanceContent.takeIf { longBalance },
            trailing = balanceContent.takeUnless { longBalance }
        ) {
            Text(text = stringResource(R.string.balance_screen_title))
        }
        GroupedListItem(
            modifier = Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(includeInBalance)
            },
            index = 2,
            count = MONEY_ROWS,
            colors = colors,
            onClick = { onIncludeInBalanceChange(!includeInBalance) },
            trailing = { Switch(checked = includeInBalance, onCheckedChange = null) }
        ) {
            Text(text = stringResource(R.string.include_in_total))
        }
    }
}

private const val MONEY_ROWS = 3

/** A longer amount goes below the label, or it leaves no space for the label. */
private const val MaxTrailingChars = 16

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        AccountModal(
            modal = AccountModalData(
                account = null,
                baseCurrency = "BGN",
                balance = 0.0
            ),
            onCreateAccount = { },
            onEditAccount = { _, _ -> }
        ) {
        }
    }
}
