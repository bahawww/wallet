package com.ivy.disclaimer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem

@Composable
fun DisclaimerScreenImpl() {
    val viewModel: DisclaimerViewModel = screenScopedViewModel()
    val viewState = viewModel.uiState()

    // Back must leave the app: the screen below is only for people who agreed
    val activity = LocalActivity.current
    BackHandler { activity?.moveTaskToBack(true) }

    DisclaimerScreenUi(viewState = viewState, onEvent = viewModel::onEvent)
}

@Composable
fun DisclaimerScreenUi(
    viewState: DisclaimerViewState,
    onEvent: (DisclaimerViewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        bottomBar = {
            AgreeBar(
                enabled = viewState.agreeButtonEnabled,
                onClick = { onEvent(DisclaimerViewEvent.OnAgreeClick) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = innerPadding + PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            item {
                Header()
            }
            itemsIndexed(items = viewState.checkboxes) { index, item ->
                AgreementRow(
                    index = index,
                    count = viewState.checkboxes.size,
                    viewState = item,
                    onClick = {
                        onEvent(DisclaimerViewEvent.OnCheckboxClick(index))
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header() {
    Column(
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(R.string.important_user_agreement),
            style = MaterialTheme.typography.headlineLargeEmphasized
        )
        Text(
            text = stringResource(R.string.agreement_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AgreementRow(
    index: Int,
    count: Int,
    viewState: CheckboxViewState,
    onClick: () -> Unit,
) {
    GroupedListItem(
        modifier = Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(viewState.checked)
        },
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            Checkbox(checked = viewState.checked, onCheckedChange = null)
        }
    ) {
        Text(
            text = viewState.textWithKeyPhrase(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CheckboxViewState.textWithKeyPhrase(): AnnotatedString {
    val keyStyle = SpanStyle(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = MaterialTheme.typography.titleMediumEmphasized.fontWeight
    )
    return buildAnnotatedString {
        append(text)
        val start = text.indexOf(keyPhrase)
        if (start >= 0) addStyle(keyStyle, start, start + keyPhrase.length)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AgreeBar(
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            enabled = enabled,
            onClick = onClick,
            shapes = ButtonDefaults.shapes()
        ) {
            Text(
                text = stringResource(R.string.accept_and_agree),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
