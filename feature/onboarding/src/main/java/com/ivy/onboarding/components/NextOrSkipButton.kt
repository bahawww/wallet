package com.ivy.onboarding.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.ui.R

/** Skips while nothing is chosen, continues with the number of chosen items after that. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        FilledTonalButton(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            onClick = onSkip,
            shapes = ButtonDefaults.shapes()
        ) {
            Text(
                text = stringResource(R.string.skip),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
