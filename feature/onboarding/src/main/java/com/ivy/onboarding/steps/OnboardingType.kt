package com.ivy.onboarding.steps

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.OnboardingFrame
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle

@Composable
fun OnboardingType(
    onStartImport: () -> Unit,
    onStartFresh: () -> Unit,
) {
    val nav = navigation()
    OnboardingFrame(
        title = stringResource(R.string.how_to_start),
        step = 1,
        onBack = { nav.onBackPressed() }
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            PathRow(
                index = 0,
                title = stringResource(R.string.start_fresh),
                text = stringResource(R.string.start_fresh_description),
                icon = R.drawable.ic_custom_star,
                onClick = onStartFresh
            )
            PathRow(
                index = 1,
                title = stringResource(R.string.restore_or_import),
                text = stringResource(R.string.restore_or_import_description),
                icon = R.drawable.ic_upload,
                onClick = onStartImport
            )
        }
    }
}

@Composable
private fun PathRow(
    index: Int,
    title: String,
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    GroupedListItem(
        index = index,
        count = 2,
        onClick = onClick,
        leading = { IconCircle(icon = icon) },
        supporting = { Text(text = text) }
    ) {
        Text(text = title)
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        OnboardingType(
            onStartImport = {},
            onStartFresh = {}
        )
    }
}
