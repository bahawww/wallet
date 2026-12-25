package com.ivy.importdata.csvimport.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.component.WalletScaffold

/** Frame of the import screens: back, an optional skip and an optional action at the bottom. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ImportFrame(
    title: String,
    onBack: () -> Unit,
    onSkip: (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    WalletScaffold(
        title = title,
        onBack = onBack,
        actions = {
            if (onSkip != null) {
                TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes()) {
                    Text(text = stringResource(R.string.skip))
                }
            }
        },
        bottomBar = {
            if (bottomAction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // What scrolls below does not show through
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(16.dp)
                ) {
                    bottomAction()
                }
            }
        },
        content = content
    )
}
