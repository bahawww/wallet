package com.ivy.home

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.clickableNoIndication
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberInteractionSource
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.BalanceRowMini

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeHeader(
    expanded: Boolean,
    name: String,
    period: TimePeriod,
    currency: String,
    balance: Double,
    hideBalance: Boolean,
    onShowMonthModal: () -> Unit,
    onBalanceClick: () -> Unit,
    onHiddenBalanceClick: () -> Unit,
    onSelectNextMonth: () -> Unit,
    onSelectPreviousMonth: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 24.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Crossfade(
            modifier = Modifier.weight(1f),
            targetState = expanded,
            label = "Greeting or balance"
        ) { showGreeting ->
            if (showGreeting) {
                Text(
                    modifier = Modifier.testTag("home_greeting_text"),
                    text = if (name.isNotBlank()) {
                        stringResource(R.string.hi_name, name)
                    } else {
                        stringResource(R.string.hi)
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
            } else {
                BalanceRowMini(
                    modifier = Modifier.clickableNoIndication(rememberInteractionSource()) {
                        if (hideBalance) onHiddenBalanceClick() else onBalanceClick()
                    },
                    currency = currency,
                    balance = balance,
                    shortenBigNumbers = true,
                    hiddenMode = hideBalance,
                )
            }
        }

        PeriodButton(
            period = period,
            onClick = onShowMonthModal,
            onSelectNextMonth = onSelectNextMonth,
            onSelectPreviousMonth = onSelectPreviousMonth
        )

        IconButton(
            shapes = IconButtonDefaults.shapes(),
            onClick = onSearch
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = stringResource(R.string.search_transactions)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeriodButton(
    period: TimePeriod,
    onClick: () -> Unit,
    onSelectNextMonth: () -> Unit,
    onSelectPreviousMonth: () -> Unit,
) {
    FilledTonalButton(
        modifier = Modifier.horizontalSwipeListener(
            sensitivity = 75,
            state = rememberSwipeListenerState(),
            onSwipeLeft = onSelectNextMonth,
            onSwipeRight = onSelectPreviousMonth,
        ),
        shapes = ButtonDefaults.shapes(),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        onClick = onClick
    ) {
        Icon(
            modifier = Modifier.size(ButtonDefaults.IconSize),
            painter = painterResource(R.drawable.ic_calendar),
            contentDescription = null
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(
            text = period.toDisplayShort(
                startDateOfMonth = ivyWalletCtx().startDayOfMonth,
                timeConverter = LocalTimeConverter.current,
                timeProvider = LocalTimeProvider.current,
                timeFormatter = LocalTimeFormatter.current,
            )
        )
    }
}
