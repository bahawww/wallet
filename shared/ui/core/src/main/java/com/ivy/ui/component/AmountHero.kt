package com.ivy.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.hero
import com.ivy.design.system.onHero

/**
 * The brand block with the one number that a screen is about. It is smaller than the one of the home
 * tab, which stays the most prominent of the app.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AmountHero(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(text = label, style = MaterialTheme.typography.titleSmall)
            FitAmountText(
                modifier = Modifier.fillMaxWidth(),
                text = amount,
                style = MaterialTheme.typography.headlineLargeEmphasized
            )
            content()
        }
    }
}
