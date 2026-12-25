package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.text.input.ImeAction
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
fun BoxWithConstraintsScope.NameModal(
    visible: Boolean,
    name: String,
    dismiss: () -> Unit,
    onNameChanged: (String) -> Unit
) {
    var modalName by remember(visible) { mutableStateOf(selectEndTextFieldValue(name)) }
    val save = {
        onNameChanged(modalName.text.trim())
        dismiss()
    }

    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = { ModalSave(enabled = visible, onClick = save) }
    ) {
        val focus = remember { FocusRequester() }
        FocusOnStart(focus)

        ModalTitle(text = stringResource(R.string.edit_name))
        IvyOutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .focusRequester(focus),
            value = modalName,
            hint = stringResource(R.string.what_is_your_name),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { save() })
        ) {
            modalName = it
        }
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        NameModal(
            visible = true,
            name = "Iliyan",
            dismiss = {}
        ) {
        }
    }
}
