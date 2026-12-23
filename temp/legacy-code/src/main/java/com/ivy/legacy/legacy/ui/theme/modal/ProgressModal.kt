package com.ivy.wallet.ui.theme.modal

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import com.ivy.ui.motion.isScreenCurrent

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ProgressModal(
    title: String,
    description: String,
    visible: Boolean,
) {
    // Its window would stay above the next screen until this one is gone
    if (!visible || !isScreenCurrent()) return
    AlertDialog(
        onDismissRequest = {}, // the work can't be cancelled
        confirmButton = {},
        icon = { LoadingIndicator() },
        title = { Text(text = title, textAlign = TextAlign.Center) },
        text = { Text(text = description) }
    )
}
