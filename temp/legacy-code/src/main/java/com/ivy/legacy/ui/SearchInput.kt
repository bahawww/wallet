package com.ivy.legacy.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ivy.design.system.chip
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R

@Composable
fun SearchInput(
    searchQueryTextFieldValue: TextFieldValue,
    hint: String,
    focus: Boolean = true,
    showClearIcon: Boolean = true,
    onSetSearchQueryTextField: (TextFieldValue) -> Unit
) {
    val searchFocus = remember { FocusRequester() }

    if (focus) {
        FocusOnStart(searchFocus)
    }

    val view = LocalView.current
    val surface = MaterialTheme.colorScheme.chip
    val clearIcon: (@Composable () -> Unit)? =
        if (showClearIcon && searchQueryTextFieldValue.text.isNotEmpty()) {
            {
                IconButton(
                    onClick = {
                        onSetSearchQueryTextField(selectEndTextFieldValue(""))
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.clear)
                    )
                }
            }
        } else {
            null
        }

    TextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .focusRequester(searchFocus)
            .testTag("search_input"),
        value = searchQueryTextFieldValue,
        onValueChange = onSetSearchQueryTextField,
        placeholder = { Text(hint) },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_search_line),
                contentDescription = null
            )
        },
        trailingIcon = clearIcon,
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = surface,
            unfocusedContainerColor = surface,
            disabledContainerColor = surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
            onDone = {
                hideKeyboard(view)
            }
        )
    )
}
