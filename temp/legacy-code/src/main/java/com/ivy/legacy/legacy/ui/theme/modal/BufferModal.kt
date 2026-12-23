package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.BufferBattery
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.rememberLastShown
import java.util.UUID

data class BufferModalData(
    val balance: Double,
    val buffer: Double,
    val currency: String,
    val id: UUID = UUID.randomUUID()
)

@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.BufferModal(
    modal: BufferModalData?,
    hideBalance: Boolean,
    dismiss: () -> Unit,
    onBufferChanged: (Double) -> Unit
) {
    val shown = rememberLastShown(modal)
    val currency = shown?.currency.orEmpty()
    var newBufferAmount by remember(shown) {
        mutableStateOf(shown?.buffer ?: 0.0)
    }

    var amountModalVisible by remember { mutableStateOf(false) }

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSave(enabled = modal != null) {
                onBufferChanged(newBufferAmount)
                dismiss()
            }
        }
    ) {
        ModalTitle(text = stringResource(R.string.reserve_balance))
        BufferForm(
            buffer = newBufferAmount,
            balance = shown?.balance ?: 0.0,
            currency = currency,
            hideBalance = hideBalance,
            onAmountClick = { amountModalVisible = true }
        )
    }

    val amountModalId = remember(shown, newBufferAmount) {
        UUID.randomUUID()
    }
    AmountModal(
        id = amountModalId,
        visible = amountModalVisible,
        currency = currency,
        initialAmount = newBufferAmount,
        dismiss = { amountModalVisible = false }
    ) {
        newBufferAmount = it
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BufferForm(
    buffer: Double,
    balance: Double,
    currency: String,
    hideBalance: Boolean,
    onAmountClick: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("amount_balance"),
            shape = MaterialTheme.shapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            onClick = onAmountClick
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FitAmountText(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                    text = "${buffer.format(currency)} $currency",
                    style = MaterialTheme.typography.displaySmallEmphasized
                )
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit_reserve_balance),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // The rest is computed from the balance
        if (!hideBalance) {
            BufferBattery(
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp),
                buffer = buffer,
                balance = balance,
                currency = currency,
            )
        }
    }
}
