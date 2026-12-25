package com.ivy.exchangerates.modal

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.exchangerates.RatesEvent
import com.ivy.exchangerates.data.RateUi
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.formatRate
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalAdd
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import java.util.UUID

@Composable
fun BoxWithConstraintsScope.AddRateModal(
    visible: Boolean,
    baseCurrency: String,
    dismiss: () -> Unit,
    onAdd: (RatesEvent.AddRate) -> Unit,
) {
    var toCurrency by remember(visible) { mutableStateOf(selectEndTextFieldValue("")) }
    var amountModalVisible by remember { mutableStateOf(false) }
    var rate by remember(visible) { mutableStateOf<Double?>(null) }

    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            val currencyCode = toCurrency.text.trim().uppercase()
            ModalAdd(enabled = currencyCode.isNotEmpty() && (rate ?: 0.0) > 0) {
                onAdd(
                    RatesEvent.AddRate(
                        RateUi(
                            from = baseCurrency,
                            to = currencyCode,
                            rate = rate ?: 0.0,
                        )
                    )
                )
                dismiss()
            }
        }
    ) {
        Spacer(Modifier.height(8.dp))
        ModalTitle(text = stringResource(R.string.add_manual_exchange_rate))
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            value = toCurrency,
            onValueChange = { toCurrency = it },
            label = {
                Text(text = stringResource(R.string.currency))
            },
            singleLine = true,
        )

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            onClick = {
                amountModalVisible = true
            },
        ) {
            Text(
                text = "1 $baseCurrency = ${rate?.formatRate() ?: "0.00"} ${toCurrency.text.uppercase()}".trim(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    AmountModal(
        id = remember(visible) { UUID.randomUUID() },
        visible = amountModalVisible,
        currency = "",
        initialAmount = rate,
        decimalCountMax = 12,
        dismiss = { amountModalVisible = false },
        onAmountChanged = {
            rate = it
        }
    )
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        AddRateModal(
            visible = true,
            baseCurrency = "USD",
            dismiss = {},
            onAdd = {},
        )
    }
}
