package com.ivy.wallet.ui.theme.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.IntervalType
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.forDisplay
import com.ivy.legacy.utils.capitalizeLocal
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R

private const val RepeatIntervalCharLimit = 5

@OptIn(ExperimentalMaterial3Api::class)
@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun IntervalPickerRow(
    intervalN: Int,
    intervalType: IntervalType,
    @StringRes label: Int? = R.string.every,

    onSetIntervalN: (Int) -> Unit,
    onSetIntervalType: (IntervalType) -> Unit
) {
    var interNTextFieldValue by remember(intervalN) {
        mutableStateOf(selectEndTextFieldValue(intervalN.toString()))
    }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.width(120.dp),
            value = interNTextFieldValue,
            onValueChange = {
                val filteredText = it.text.take(RepeatIntervalCharLimit)
                if (it.text != interNTextFieldValue.text) {
                    try {
                        onSetIntervalN(filteredText.toInt())
                    } catch (e: Exception) {
                    }
                }
                interNTextFieldValue = it.copy(text = filteredText)
            },
            label = label?.let { { Text(text = stringResource(it)) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        ExposedDropdownMenuBox(
            modifier = Modifier.weight(1f),
            expanded = typeMenuExpanded,
            onExpandedChange = { typeMenuExpanded = it }
        ) {
            OutlinedTextField(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                value = intervalType.forDisplay(intervalN).capitalizeLocal(),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(text = stringResource(R.string.interval_unit)) },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuExpanded)
                }
            )

            ExposedDropdownMenu(
                expanded = typeMenuExpanded,
                onDismissRequest = { typeMenuExpanded = false }
            ) {
                IntervalType.entries.forEach { type ->
                    DropdownMenuItem(
                        text = {
                            Text(text = type.forDisplay(intervalN).capitalizeLocal())
                        },
                        onClick = {
                            typeMenuExpanded = false
                            onSetIntervalType(type)
                        }
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        IntervalPickerRow(
            intervalN = 1,
            intervalType = IntervalType.WEEK,
            onSetIntervalN = {},
            onSetIntervalType = {}
        )
    }
}
