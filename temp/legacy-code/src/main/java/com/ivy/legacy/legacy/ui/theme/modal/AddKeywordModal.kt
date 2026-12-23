package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.IvyOutlinedTextField

@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.AddKeywordModal(
    keyword: String,
    visible: Boolean,
    dismiss: () -> Unit,
    onKeywordChanged: (String) -> Unit
) {
    var modalKeyword by remember(visible) { mutableStateOf(selectEndTextFieldValue(keyword)) }

    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ModalAdd(enabled = modalKeyword.text.isNotBlank()) {
                onKeywordChanged(modalKeyword.text.trim())
                dismiss()
            }
        }
    ) {
        Spacer(Modifier.height(8.dp))

        ModalTitle(text = stringResource(R.string.add_keyword))

        Spacer(Modifier.height(24.dp))

        val inputFocus = remember { FocusRequester() }

        FocusOnStart(inputFocus)

        IvyOutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .focusRequester(inputFocus),
            value = modalKeyword,
            hint = stringResource(R.string.keyword),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        ) {
            modalKeyword = it
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        AddKeywordModal(
            visible = true,
            keyword = "",
            dismiss = {}
        ) {
        }
    }
}
