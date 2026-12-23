package com.ivy.onboarding.steps

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.design.system.hero
import com.ivy.design.system.onHero
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.OnboardingFrame
import com.ivy.ui.R
import com.ivy.ui.component.ShapedIcon

private val MaxCardHeight = 260.dp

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
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            val cardHeight = ((maxHeight - 24.dp) / 2).coerceAtMost(MaxCardHeight)
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PathCard(
                    title = stringResource(R.string.start_fresh),
                    text = stringResource(R.string.start_fresh_description),
                    icon = R.drawable.ic_custom_star_s,
                    minHeight = cardHeight,
                    containerColor = MaterialTheme.colorScheme.hero,
                    contentColor = MaterialTheme.colorScheme.onHero,
                    onClick = onStartFresh
                )
                PathCard(
                    title = stringResource(R.string.restore_or_import),
                    text = stringResource(R.string.restore_or_import_description),
                    icon = R.drawable.ic_upload,
                    minHeight = cardHeight,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onStartImport
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PathCard(
    title: String,
    text: String,
    @DrawableRes icon: Int,
    minHeight: Dp,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = containerColor,
        contentColor = contentColor,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = minHeight)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            ShapedIcon(icon = icon, size = 56.dp)
            Column(
                modifier = Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmallEmphasized
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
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
