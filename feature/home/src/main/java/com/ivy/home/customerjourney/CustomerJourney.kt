package com.ivy.home.customerjourney

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.domain.RootScreen
import com.ivy.navigation.IvyPreview
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle

/** A tip looks like every other row, because it is not more important than the transactions. */
@Composable
fun CustomerJourneyCard(
    card: CustomerJourneyCardModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = navigation()
    // Previews and screenshot tests have another context
    val rootScreen = LocalContext.current as? RootScreen
    GroupedListItem(
        modifier = modifier.testTag("cta_prompt_${card.id}"),
        index = 0,
        count = 1,
        onClick = { rootScreen?.let { card.onAction(nav, it) } },
        leading = { IconCircle(icon = card.icon) },
        trailing = {
            BarIconButton(
                icon = R.drawable.ic_close,
                contentDescription = stringResource(R.string.close),
                onClick = onDismiss
            )
        }
    ) {
        Text(stringResource(card.title))
    }
}

@Preview
@Composable
private fun PreviewCard() {
    IvyPreview {
        CustomerJourneyCard(
            card = CustomerJourneyCardsProvider.PlannedPaymentCard,
            onDismiss = {}
        )
    }
}
