package com.ivy.onboarding.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.component.NeutralButton

/** Skips while nothing is chosen, continues with the number of chosen items after that. */
@Composable
internal fun NextOrSkipButton(
    nextText: String,
    count: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    if (count > 0) {
        OnboardingButton(text = nextText, count = count, onClick = onNext)
    } else {
        NeutralButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.skip),
            onClick = onSkip
        )
    }
}
