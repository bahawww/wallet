package com.ivy.onboarding.steps

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.OnboardingButton
import com.ivy.onboarding.components.OnboardingFrame
import com.ivy.ui.R
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.components.CurrencyPicker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingSetCurrency(
    preselectedCurrency: IvyCurrency,
    onSetCurrency: (IvyCurrency) -> Unit
) {
    var currency by remember(preselectedCurrency) { mutableStateOf(preselectedCurrency) }

    val nav = navigation()
    OnboardingFrame(
        title = if (WindowInsets.isImeVisible) null else stringResource(R.string.set_currency),
        text = stringResource(R.string.main_currency_description),
        step = 2,
        onBack = { nav.onBackPressed() },
        bottomAction = {
            OnboardingButton(
                text = "${stringResource(R.string.set)} ${currency.code}",
                onClick = { onSetCurrency(currency) }
            )
        }
    ) {
        CurrencyPicker(
            modifier = Modifier.weight(1f),
            selected = currency,
            onSelect = { currency = it }
        )
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        OnboardingSetCurrency(
            preselectedCurrency = IvyCurrency.getDefault()
        ) {
        }
    }
}
