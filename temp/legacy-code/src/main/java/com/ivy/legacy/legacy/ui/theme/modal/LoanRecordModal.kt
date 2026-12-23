package com.ivy.wallet.ui.theme.modal

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.model.LoanRecordType
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeConverter
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.legacy.ui.theme.components.DateTimeRow
import com.ivy.legacy.ui.component.edit.AccountChips
import com.ivy.legacy.utils.onScreenStart
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanRecordData
import com.ivy.wallet.domain.deprecated.logic.model.EditLoanRecordData
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.AmountSection
import java.time.Instant
import java.util.UUID

@Deprecated("Old design system. Use `:ivy-design` and Material3")
data class LoanRecordModalData(
    val loanRecord: LoanRecord?,
    val baseCurrency: String,
    /** The currency of an account that has none of its own. */
    val appBaseCurrency: String,
    val loanAccountCurrencyCode: String? = null,
    val selectedAccount: Account? = null,
    val createLoanRecordTransaction: Boolean = false,
    val isLoanInterest: Boolean = false,
    val id: UUID = UUID.randomUUID(),
)

@Suppress("CyclomaticComplexMethod", "LongMethod")
@SuppressLint("ComposeModifierMissing")
@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun BoxWithConstraintsScope.LoanRecordModal(
    modal: LoanRecordModalData?,
    dateTime: Instant,
    onSetDate: () -> Unit,
    onSetTime: () -> Unit,
    onCreate: (CreateLoanRecordData) -> Unit,
    onEdit: (EditLoanRecordData) -> Unit,
    onDelete: (LoanRecord) -> Unit,
    dismiss: () -> Unit,
    accounts: List<Account> = emptyList(),
    onCreateAccount: (CreateAccountData) -> Unit = {},
) {
    val initialRecord = modal?.loanRecord

    var noteTextFieldValue by rememberSaveable(modal?.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(selectEndTextFieldValue(initialRecord?.note))
    }
    var currencyCode by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.baseCurrency ?: "")
    }
    var amount by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.loanRecord?.amount ?: 0.0)
    }
    var selectedAccId by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.selectedAccount?.id)
    }
    val selectedAcc = accounts.find { it.id == selectedAccId }
        ?: modal?.selectedAccount?.takeIf { it.id == selectedAccId }
    var createLoanRecordTrans by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.createLoanRecordTransaction ?: false)
    }
    var loanInterest by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.isLoanInterest ?: false)
    }
    var reCalculate by rememberSaveable(modal?.id) {
        mutableStateOf(false)
    }
    var reCalculateVisible by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.loanAccountCurrencyCode != null && modal.loanAccountCurrencyCode != modal.baseCurrency)
    }
    var loanRecordType by rememberSaveable(modal?.id) {
        mutableStateOf(modal?.loanRecord?.loanRecordType ?: LoanRecordType.DECREASE)
    }

    var dateTime = modal?.loanRecord?.dateTime ?: dateTime
    var amountModalVisible by remember { mutableStateOf(false) }
    var deleteModalVisible by remember(modal?.id) { mutableStateOf(false) }
    var accountModalData: AccountModalData? by remember { mutableStateOf(null) }
    var accountChangeConformationModal by remember { mutableStateOf(false) }

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalAddSave(
                item = initialRecord,
                enabled = amount > 0 && selectedAcc != null
            ) {
                accountChangeConformationModal =
                    initialRecord != null && modal.selectedAccount != null &&
                            modal.baseCurrency != currencyCode && currencyCode != modal.loanAccountCurrencyCode

                if (!accountChangeConformationModal) {
                    save(
                        loanRecord = initialRecord,
                        noteTextFieldValue = noteTextFieldValue,
                        amount = amount,
                        dateTime = dateTime,
                        loanRecordInterest = loanInterest,
                        selectedAccount = selectedAcc,
                        createLoanRecordTransaction = createLoanRecordTrans,
                        reCalculateAmount = reCalculate,
                        loanRecordType = loanRecordType,

                        onCreate = onCreate,
                        onEdit = onEdit,
                        dismiss = dismiss,
                    )
                }
            }
        }
    ) {
        onScreenStart {
            if (modal?.loanRecord == null && amount == 0.0) {
                amountModalVisible = true
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialRecord != null) {
                    stringResource(R.string.edit_record)
                } else {
                    stringResource(R.string.new_record)
                },
                style = MaterialTheme.typography.headlineSmall
            )

            if (initialRecord != null) {
                Spacer(Modifier.weight(1f))

                ModalDelete {
                    deleteModalVisible = true
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        LoanRecordTypeRow(selectedRecordType = loanRecordType, onLoanRecordTypeChanged = {
            if (it == LoanRecordType.INCREASE) loanInterest = false
            loanRecordType = it
        })

        Spacer(Modifier.height(16.dp))

        AmountSection(
            label = stringResource(R.string.record_amount),
            currency = currencyCode,
            amount = amount,
        ) {
            amountModalVisible = true
        }

        Spacer(Modifier.height(24.dp))

        ModalSectionTitle(text = stringResource(R.string.associated_account))

        Spacer(Modifier.height(8.dp))

        AccountChips(
            accounts = accounts,
            selected = selectedAcc,
            horizontalPadding = 24.dp,
            onSelect = {
                currencyCode = it.currency ?: modal?.appBaseCurrency.orEmpty()

                reCalculateVisible =
                    initialRecord?.convertedAmount != null && selectedAcc != null && currencyCode == modal.baseCurrency
                // Another account starts with the option unchecked
                reCalculate = false

                selectedAccId = it.id
            },
            onAdd = {
                accountModalData = AccountModalData(
                    account = null,
                    baseCurrency = currencyCode,
                    balance = 0.0
                )
            },
            testTag = "amount_modal_account",
        )

        Spacer(Modifier.height(8.dp))

        LoanCheckRow(
            text = stringResource(R.string.create_main_transaction),
            checked = createLoanRecordTrans
        ) {
            createLoanRecordTrans = it
        }

        AnimatedVisibility(visible = loanRecordType == LoanRecordType.DECREASE) {
            LoanCheckRow(
                text = stringResource(R.string.mark_as_interest),
                checked = loanInterest
            ) {
                loanInterest = it
            }
        }

        if (reCalculateVisible) {
            LoanCheckRow(
                text = stringResource(R.string.recalculate_amount_with_today_exchange_rates),
                checked = reCalculate
            ) {
                reCalculate = it
            }
        }

        Spacer(Modifier.height(16.dp))

        val timeConverter = LocalTimeConverter.current
        DateTimeRow(
            dateTime = with(timeConverter) { dateTime.toLocalDateTime() },
            onEditDate = onSetDate,
            onEditTime = onSetTime,
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            value = noteTextFieldValue,
            onValueChange = { noteTextFieldValue = it },
            label = { Text(text = stringResource(R.string.note)) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
            ),
        )

        Spacer(Modifier.height(16.dp))
    }

    val amountModalId = remember(modal, amount) {
        UUID.randomUUID()
    }
    AmountModal(
        id = amountModalId,
        visible = amountModalVisible,
        currency = currencyCode,
        initialAmount = amount,
        dismiss = { amountModalVisible = false }
    ) { newAmount ->
        amount = newAmount
    }

    DeleteModal(
        visible = deleteModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.record_deletion_warning, noteTextFieldValue.text),
        dismiss = { deleteModalVisible = false }
    ) {
        if (initialRecord != null) {
            onDelete(initialRecord)
        }
        deleteModalVisible = false
        reCalculate = false
        dismiss()
    }

    AccountModal(
        modal = accountModalData,
        onCreateAccount = onCreateAccount,
        onEditAccount = { _, _ -> },
        dismiss = {
            accountModalData = null
        }
    )

    DeleteModal(
        visible = accountChangeConformationModal,
        title = stringResource(R.string.confirm_account_change),
        description = stringResource(R.string.account_change_warning),
        buttonText = stringResource(R.string.confirm),
        iconStart = R.drawable.ic_agreed,
        dismiss = {
            selectedAccId = modal?.selectedAccount?.id ?: selectedAccId
            currencyCode = modal?.baseCurrency ?: currencyCode
            reCalculateVisible = modal?.loanAccountCurrencyCode != null &&
                modal.loanAccountCurrencyCode != modal.baseCurrency
            reCalculate = false
            accountChangeConformationModal = false
        }
    ) {
        save(
            loanRecord = initialRecord,
            noteTextFieldValue = noteTextFieldValue,
            amount = amount,
            dateTime = dateTime,
            loanRecordInterest = loanInterest,
            selectedAccount = selectedAcc,
            createLoanRecordTransaction = createLoanRecordTrans,
            reCalculateAmount = reCalculate,
            loanRecordType = loanRecordType,

            onCreate = onCreate,
            onEdit = onEdit,
            dismiss = dismiss,
        )

        accountChangeConformationModal = false
    }
}

private fun save(
    loanRecord: LoanRecord?,
    noteTextFieldValue: TextFieldValue,
    amount: Double,
    dateTime: Instant,
    loanRecordInterest: Boolean = false,
    createLoanRecordTransaction: Boolean = false,
    selectedAccount: Account? = null,
    reCalculateAmount: Boolean = false,
    loanRecordType: LoanRecordType,

    onCreate: (CreateLoanRecordData) -> Unit,
    onEdit: (EditLoanRecordData) -> Unit,
    dismiss: () -> Unit
) {
    if (loanRecord != null) {
        val record = loanRecord.copy(
            note = NotBlankTrimmedString.from(noteTextFieldValue.text).getOrNull()?.value,
            amount = amount,
            dateTime = dateTime,
            interest = loanRecordInterest,
            accountId = selectedAccount?.id,
            loanRecordType = loanRecordType
        )
        onEdit(
            EditLoanRecordData(
                newLoanRecord = record,
                originalLoanRecord = loanRecord,
                createLoanRecordTransaction = createLoanRecordTransaction,
                reCalculateLoanAmount = reCalculateAmount,
            )
        )
    } else {
        onCreate(
            CreateLoanRecordData(
                note = NotBlankTrimmedString.from(noteTextFieldValue.text).getOrNull()?.value,
                amount = amount,
                dateTime = dateTime,
                interest = loanRecordInterest,
                account = selectedAccount,
                createLoanRecordTransaction = createLoanRecordTransaction,
                loanRecordType = loanRecordType
            )
        )
    }

    dismiss()
}

@Composable
private fun LoanRecordTypeRow(
    selectedRecordType: LoanRecordType,
    onLoanRecordTypeChanged: (LoanRecordType) -> Unit
) {
    ConnectedChoice(
        modifier = Modifier.padding(horizontal = 24.dp),
        options = listOf(LoanRecordType.DECREASE, LoanRecordType.INCREASE),
        selected = selectedRecordType,
        label = {
            stringResource(
                if (it == LoanRecordType.INCREASE) {
                    R.string.increase_loan
                } else {
                    R.string.decrease_loan
                }
            )
        },
        onSelect = onLoanRecordTypeChanged
    )
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        LoanRecordModal(
            modal = LoanRecordModalData(
                loanRecord = null,
                baseCurrency = "BGN",
                appBaseCurrency = "BGN",
            ),
            onCreate = {},
            onEdit = {},
            onDelete = {},
            dismiss = {},
            onSetDate = {},
            onSetTime = {},
            dateTime = Instant.now()
        )
    }
}
