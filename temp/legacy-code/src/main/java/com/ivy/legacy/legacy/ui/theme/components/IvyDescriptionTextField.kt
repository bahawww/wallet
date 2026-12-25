package com.ivy.wallet.ui.theme.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.hideKeyboard

@Suppress("ParameterNaming")
@Composable
fun IvyDescriptionTextField(
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    testTag: String = "desc_input",
    value: TextFieldValue,
    hint: String?,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions? = KeyboardOptions.Default,
    keyboardActions: KeyboardActions? = KeyboardActions.Default,
    onValueChanged: (TextFieldValue) -> Unit
) {
    val view = LocalView.current
    OutlinedTextField(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .then(textModifier)
            .testTag(testTag),
        value = value,
        onValueChange = onValueChanged,
        label = hint?.takeIf { it.isNotBlank() }?.let { text -> { Text(text) } },
        textStyle = MaterialTheme.typography.bodyLarge,
        singleLine = false,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions ?: KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            autoCorrect = true,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done
        ),
        keyboardActions = keyboardActions ?: KeyboardActions(
            onDone = {
                hideKeyboard(view)
            }
        )
    )
}

@Preview
@Composable
private fun PreviewIvyTextField() {
    IvyWalletComponentPreview {
        IvyDescriptionTextField(
            modifier = Modifier.padding(horizontal = 24.dp),
            value = TextFieldValue(),
            hint = "Hint",
            onValueChanged = {}
        )
    }
}

@Preview
@Composable
private fun PreviewIvyTextField_longText() {
    IvyWalletComponentPreview {
        IvyDescriptionTextField(
            modifier = Modifier.padding(horizontal = 24.dp),
            value = TextFieldValue(
                "Cur habitio favere? Sunt navises promissio grandis, primus accolaes. Yes, there is chaos, it contacts with light."
            ),
            hint = "Hint",
            onValueChanged = {}
        )
    }
}
