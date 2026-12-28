package com.ivy.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.IconSheet
import com.ivy.ui.kit.input.QuickNames
import com.ivy.ui.kit.kitIconFor
import com.ivy.ui.kit.kitIconOf

private const val NameMax = 20
private const val DefaultIcon = "kit_cat_tag"
private val FieldShape = RoundedCornerShape(18.dp)

/** What is open above the page. [EditCategory.key] null = a new one. */
sealed interface IntroSheet {
    data class Balance(val key: String) : IntroSheet
    data class EditCategory(val key: String?) : IntroSheet
}

@Composable
internal fun IntroSheets(
    sheet: IntroSheet?,
    state: IntroState,
    onEvent: (OnboardingEvent) -> Unit,
    onSheet: (IntroSheet?) -> Unit,
) {
    when (sheet) {
        null -> Unit
        is IntroSheet.Balance -> state.accounts.firstOrNull { it.key == sheet.key }?.let { account ->
            val entry = rememberKitEntry(
                account.key,
                value = account.amount,
                currency = account.currency,
                replaces = true,
                allowsMinus = true,
            )
            AmountSheet(
                title = stringResource(R.string.k3_common_balance_of, account.name),
                entry = entry,
                onSave = {
                    onEvent(OnboardingEvent.SetBalance(account.key, it))
                    onSheet(null)
                },
                onDismiss = { onSheet(null) },
                allowsZero = true,
                allowsMinus = true,
            )
        }

        is IntroSheet.EditCategory -> CategoryForm(
            old = state.categories.firstOrNull { it.key == sheet.key },
            onSave = { name, icon ->
                onEvent(OnboardingEvent.SaveCategory(sheet.key, name, icon))
                onSheet(null)
            },
            onDismiss = { onSheet(null) },
        )
    }
}

@Composable
private fun CategoryForm(
    old: IntroCategory?,
    onSave: (name: String, icon: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var picked by rememberSaveable { mutableStateOf(old?.let { it.icon ?: DefaultIcon }) }
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val icon = picked ?: if (name.isBlank()) DefaultIcon else kitIconFor(name, context::getString).id

    if (isPicking) {
        IconSheet(
            selected = icon,
            onPick = {
                picked = it.id
                isPicking = false
            },
            onDismiss = { isPicking = false },
        )
    } else {
        val title = if (old == null) R.string.k3_common_new_category else R.string.k3_common_edit_category
        KitSheet(
            title = stringResource(title),
            onDismiss = onDismiss,
            button = {
                KitButton(
                    text = stringResource(R.string.k3_common_save),
                    onClick = { onSave(name, icon) },
                    enabled = name.isNotBlank(),
                )
            },
        ) {
            if (old == null) {
                QuickNames(
                    names = stringArrayResource(R.array.k3_input_quick_category_expense).toList(),
                    onPick = { name = it.take(NameMax) },
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            CategoryFields(
                name = name,
                icon = icon,
                isNew = old == null,
                onName = { name = it.take(NameMax) },
                onIcon = { isPicking = true },
            )
        }
    }
}

@Composable
private fun CategoryFields(
    name: String,
    icon: String,
    isNew: Boolean,
    onName: (String) -> Unit,
    onIcon: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    // A new category starts with its name
    LaunchedEffect(Unit) { if (isNew) focus.requestFocus() }
    val colors = Kit.colors
    val change = stringResource(R.string.k3_common_a11y_change_icon)
    val label = stringResource(R.string.k3_common_name)
    val interaction = remember { MutableInteractionSource() }
    val hasFocus by interaction.collectIsFocusedAsState()
    // A still picture shows the field as it opens
    val isFocused = hasFocus || isNew && LocalInspectionMode.current
    val style = Kit.type.field.copy(color = colors.on)
    Row(Modifier.padding(top = 11.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(56.dp)
                .background(colors.tb, FieldShape)
                .clickable(role = Role.Button, onClick = onIcon)
                .semantics { contentDescription = change },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(kitIconOf(icon)?.res ?: R.drawable.kit_cat_tag),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colors.on),
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = name,
            onValueChange = onName,
            textStyle = style,
            singleLine = true,
            cursorBrush = SolidColor(colors.on),
            interactionSource = interaction,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .semantics { contentDescription = label },
            decorationBox = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(colors.sf, FieldShape)
                        .then(if (isFocused) Modifier.border(1.5.dp, colors.on3, FieldShape) else Modifier)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (name.isEmpty()) BasicText(label, style = style.copy(color = colors.on3))
                    field()
                }
            },
        )
    }
}
