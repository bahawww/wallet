package com.ivy.templates

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.transaction.TransactionIcon
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.formatAmounts
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

@Composable
fun BoxWithConstraintsScope.TemplatesScreenImpl() {
    val viewModel: TemplatesViewModel = screenScopedViewModel()

    UI(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent
    )
}

@Composable
internal fun Template.displayName(): String = name ?: stringResource(entity.type.label())

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: TemplatesState,
    onEvent: (TemplatesEvent) -> Unit,
) {
    val nav = navigation()
    // Kept while loading, so a rotation does not lose the place in the list
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val templates = state.templates

    WalletScaffold(
        title = stringResource(R.string.templates),
        onBack = { nav.back() },
        actions = {
            if (templates != null && templates.size > 1) {
                IconButton(
                    modifier = Modifier.testTag("reorder_button"),
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onEvent(TemplatesEvent.SetReordering(true)) }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_reorder),
                        contentDescription = stringResource(R.string.reorder)
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        if (templates == null) {
            LoadingState(Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                // Room for the snackbar below the last row.
                contentPadding = innerPadding +
                        PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = GroupedListArrangement
            ) {
                if (templates.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyState(
                            icon = R.drawable.ic_vue_edu_bookmark,
                            title = stringResource(R.string.no_templates),
                            text = stringResource(R.string.no_templates_text)
                        )
                    }
                }

                itemsIndexed(templates, key = { _, item -> item.template.entity.id }) { index, item ->
                    TemplateRow(
                        modifier = Modifier.animateItem(),
                        index = index,
                        count = templates.size,
                        template = item.template,
                        onClick = { onEvent(TemplatesEvent.Record(item.template)) },
                        onEdit = { onEvent(TemplatesEvent.Edit(item.template)) }
                    )
                }
            }
        }
    }

    Message(state.message, snackbar, onEvent)

    TemplateModal(state = state, onEvent = onEvent)

    ReorderModalSingleType(
        visible = state.reordering,
        initialItems = templates.orEmpty(),
        dismiss = { onEvent(TemplatesEvent.SetReordering(false)) },
        onReordered = { onEvent(TemplatesEvent.Reorder(it)) }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            text = item.template.displayName(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Message(
    message: TemplatesMessage?,
    snackbar: SnackbarHostState,
    onEvent: (TemplatesEvent) -> Unit,
) {
    val text = when (message) {
        is TemplatesMessage.Recorded ->
            stringResource(R.string.template_recorded, message.template.displayName())

        is TemplatesMessage.NotRecorded ->
            stringResource(R.string.template_not_recorded, message.template.displayName())

        TemplatesMessage.UndoFailed -> stringResource(R.string.template_undo_failed)
        null -> return
    }
    val undo = stringResource(R.string.undo)
    val latestOnEvent by rememberUpdatedState(onEvent)
    // A newer message replaces the one that is shown
    LaunchedEffect(message) {
        val entry = (message as? TemplatesMessage.Recorded)?.id
        val result = snackbar.showSnackbar(
            message = text,
            actionLabel = undo.takeIf { entry != null },
            duration = SnackbarDuration.Long
        )
        latestOnEvent(TemplatesEvent.MessageShown(message))
        if (entry != null && result == SnackbarResult.ActionPerformed) {
            latestOnEvent(TemplatesEvent.Undo(entry))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TemplateRow(
    index: Int,
    count: Int,
    template: Template,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entity = template.entity
    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = { TransactionIcon(type = entity.type, category = template.category) },
        trailing = {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onEdit) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit_template)
                )
            }
        },
        supporting = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = template.accountNames(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val isIncome = entity.type == TransactionType.INCOME
                FitAmountText(
                    text = (if (isIncome) "+" else "") + template.formatAmounts(),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = if (isIncome) {
                        MaterialTheme.colorScheme.income
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    ) {
        Text(
            text = template.displayName(),
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Template.accountNames(): String {
    val deleted = stringResource(R.string.deleted)
    val from = account?.name?.value ?: deleted
    return if (entity.type == TransactionType.TRANSFER) {
        "$from \u2192 ${toAccount?.name?.value ?: deleted}"
    } else {
        from
    }
}

private fun previewAccount(name: String, currency: String): Account = Account(
    id = AccountId(UUID.randomUUID()),
    name = NotBlankTrimmedString.unsafe(name),
    asset = AssetCode.unsafe(currency),
    color = ColorInt(0),
    icon = null,
    includeInBalance = true,
    orderNum = 0.0,
)

private fun previewTemplate(
    title: String?,
    amount: Double,
    account: Account?,
    type: TransactionType = TransactionType.EXPENSE,
    category: Category? = null,
    toAccount: Account? = null,
    toAmount: Double? = null,
): TemplateItem = TemplateItem(
    Template(
        entity = TransactionTemplateEntity(
            title = title,
            type = type,
            amount = amount,
            accountId = account?.id?.value ?: UUID.randomUUID(),
            toAccountId = toAccount?.id?.value,
            toAmount = toAmount,
            id = UUID.randomUUID(),
        ),
        account = account,
        toAccount = toAccount,
        category = category,
    )
)

private val PreviewTemplates: ImmutableList<TemplateItem> = run {
    val goPay = previewAccount("GoPay", "IDR")
    val bank = previewAccount("Bank Central Asia savings account", "IDR")
    val wise = previewAccount("Wise", "USD")
    val food = Category(
        id = CategoryId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Food"),
        color = ColorInt(0xFFFF7043.toInt()),
        icon = IconAsset.unsafe("restaurant"),
        orderNum = 0.0,
    )
    listOf(
        previewTemplate("Coffee", 18_000.0, goPay, category = food),
        previewTemplate(null, 45_000.0, bank, category = food),
        previewTemplate("Pocket money", 1_500_000.0, bank, TransactionType.INCOME),
        previewTemplate("Top up", 100_000.0, bank, TransactionType.TRANSFER, toAccount = goPay),
        previewTemplate(
            title = "Money for the family that lives on the other side of the world",
            amount = 9_999_999_999.0,
            account = bank,
            type = TransactionType.TRANSFER,
            toAccount = wise,
            toAmount = 612_345.67
        ),
        previewTemplate("Old wallet", 5_000.0, account = null),
    ).toImmutableList()
}

@Composable
private fun TemplatesPreview(theme: Theme, templates: ImmutableList<TemplateItem>) {
    IvyWalletPreview(theme) {
        UI(
            state = TemplatesState(
                templates = templates,
                accounts = persistentListOf(),
                categories = persistentListOf(),
                baseCurrency = "IDR",
                reordering = false,
                editing = null,
                message = null,
            ),
            onEvent = {}
        )
    }
}

@Preview
@Composable
private fun Preview() {
    TemplatesPreview(Theme.LIGHT, PreviewTemplates)
}

/** For screenshot testing */
@Composable
fun TemplatesScreenUiTest(isDark: Boolean, empty: Boolean = false) {
    TemplatesPreview(
        theme = if (isDark) Theme.DARK else Theme.LIGHT,
        templates = if (empty) persistentListOf() else PreviewTemplates
    )
}
