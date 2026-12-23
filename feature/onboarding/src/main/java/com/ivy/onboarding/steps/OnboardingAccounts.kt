package com.ivy.onboarding.steps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.AccountBalance
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.NextOrSkipButton
import com.ivy.onboarding.components.OnboardingFrame
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.ShapedIcon
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData

@Composable
fun BoxWithConstraintsScope.OnboardingAccounts(
    baseCurrency: String,

    suggestions: List<CreateAccountData>,
    accounts: List<AccountBalance>,

    onCreateAccount: (CreateAccountData) -> Unit = { },
    onEditAccount: (Account, Double) -> Unit = { _, _ -> },

    onSkip: () -> Unit = {},
    onDoneClick: () -> Unit = {}
) {
    var accountModalData: AccountModalData? by remember { mutableStateOf(null) }
    var selectedNames by rememberSaveable { mutableStateOf(listOf<String>()) }

    val existingNames = accounts.map { it.account.name.toLowerCaseLocal() }
    val available = suggestions.filter { it.name.toLowerCaseLocal() !in existingNames }
    val selected = available.filter { it.name in selectedNames }

    val nav = navigation()
    OnboardingFrame(
        title = stringResource(R.string.add_accounts),
        text = stringResource(R.string.add_accounts_description),
        step = 3,
        onBack = { nav.onBackPressed() },
        bottomAction = {
            NextOrSkipButton(
                nextText = stringResource(R.string.next),
                count = accounts.size + selected.size,
                onNext = {
                    selected.forEach(onCreateAccount)
                    onDoneClick()
                },
                onSkip = onSkip
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            itemsIndexed(accounts) { index, accountBalance ->
                AccountItem(
                    index = index,
                    count = accounts.size,
                    baseCurrency = baseCurrency,
                    accountBalance = accountBalance
                ) {
                    accountModalData = AccountModalData(
                        account = accountBalance.account,
                        baseCurrency = baseCurrency,
                        balance = accountBalance.balance,
                        autoFocusKeyboard = false
                    )
                }
            }

            if (accounts.isNotEmpty()) {
                item {
                    GroupTitle(text = stringResource(R.string.suggestions))
                }
            }

            itemsIndexed(available, key = { _, it -> it.name }) { index, suggestion ->
                SuggestionItem(
                    index = index,
                    count = available.size + 1,
                    suggestion = suggestion,
                    selected = suggestion in selected
                ) {
                    selectedNames = if (suggestion in selected) {
                        selectedNames - suggestion.name
                    } else {
                        selectedNames + suggestion.name
                    }
                }
            }

            item {
                GroupedListItem(
                    index = available.size,
                    count = available.size + 1,
                    onClick = {
                        accountModalData = AccountModalData(
                            account = null,
                            baseCurrency = baseCurrency,
                            balance = 0.0
                        )
                    },
                    leading = {
                        ShapedIcon(
                            icon = R.drawable.ic_plus,
                            shape = IconShapes.account,
                            size = 48.dp
                        )
                    }
                ) {
                    RowTitle(stringResource(R.string.add_new))
                }
            }
        }
    }

    AccountModal(
        modal = accountModalData,
        onCreateAccount = onCreateAccount,
        onEditAccount = onEditAccount,
        dismiss = {
            accountModalData = null
        }
    )
}

@Composable
private fun SuggestionItem(
    index: Int,
    count: Int,
    suggestion: CreateAccountData,
    selected: Boolean,
    onClick: () -> Unit
) {
    GroupedListItem(
        modifier = Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(selected)
        },
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            AccountIcon(
                iconName = suggestion.icon,
                color = suggestion.color,
                size = 48.dp
            )
        },
        trailing = { Checkbox(checked = selected, onCheckedChange = null) }
    ) {
        RowTitle(suggestion.name)
    }
}

@Composable
private fun AccountItem(
    index: Int,
    count: Int,
    baseCurrency: String,
    accountBalance: AccountBalance,
    onClick: () -> Unit
) {
    val account = accountBalance.account
    val currency = account.currency ?: baseCurrency

    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            AccountIcon(
                iconName = account.icon,
                color = account.color.toComposeColor(),
                size = 48.dp
            )
        },
        supporting = {
            FitAmountText(
                text = "${accountBalance.balance.format(currency)} $currency",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        trailing = {
            Icon(
                painter = painterResource(R.drawable.ic_edit),
                contentDescription = stringResource(R.string.edit)
            )
        }
    ) {
        RowTitle(account.name)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLargeEmphasized,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Preview
@Composable
private fun Preview_Accounts() {
    IvyWalletPreview {
        OnboardingAccounts(
            baseCurrency = "BGN",
            suggestions = listOf(
                CreateAccountData(
                    name = "Cash",
                    currency = "BGN",
                    color = MaterialTheme.colorScheme.primary,
                    icon = "cash",
                    balance = 0.0
                ),
                CreateAccountData(
                    name = "Bank",
                    currency = "BGN",
                    color = MaterialTheme.colorScheme.tertiary,
                    icon = "bank",
                    balance = 0.0
                ),
            ),
            accounts = listOf(
                AccountBalance(
                    account = Account(
                        name = "Cash",
                        color = MaterialTheme.colorScheme.primary.toArgb(),
                        icon = "cash"
                    ),
                    balance = 0.0
                )
            )
        )
    }
}
