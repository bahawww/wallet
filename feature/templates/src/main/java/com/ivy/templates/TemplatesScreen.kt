package com.ivy.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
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
import com.ivy.design.system.income
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.design.system.tabularNumbers
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.TransactionIcon
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.format
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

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
                BarIconButton(
                    modifier = Modifier.testTag("reorder_button"),
                    icon = R.drawable.ic_reorder,
                    contentDescription = stringResource(R.string.reorder),
                    onClick = { onEvent(TemplatesEvent.SetReordering(true)) }
                )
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
                        PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = GroupedListArrangement
            ) {
                if (templates.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyState(
                            icon = R.drawable.ic_line_bookmark,
                            title = stringResource(R.string.no_templates),
                            text = stringResource(R.string.no_templates_text)
                        )
                    }
                }

                itemsIndexed(
                    items = templates,
                    key = { _, item -> item.template.entity.id },
                    contentType = { _, _ -> "template" }
                ) { index, item ->
                    TemplateRow(
                        modifier = Modifier.animateItem(),
                        index = index,
                        count = templates.size,
                        template = item.template,
                        baseCurrency = state.baseCurrency,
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
            style = MaterialTheme.typography.rowTitle,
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

@Composable
private fun TemplateRow(
    index: Int,
    count: Int,
    template: Template,
    baseCurrency: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = { TransactionIcon(type = template.entity.type, category = template.category) },
        trailing = {
            // The button has its own room around the icon
            IconButton(
                modifier = Modifier.offset(x = EditButtonOverhang),
                onClick = onEdit
            ) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_pencil),
                    contentDescription = stringResource(R.string.edit_template)
                )
            }
        },
        supporting = {
            Text(
                text = template.accountNames(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    ) {
        // An amount that does not fit next to the name goes below it
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = template.displayName(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            TemplateAmount(
                template = template,
                baseCurrency = baseCurrency,
                modifier = Modifier
                    .weight(1f)
                    .width(IntrinsicSize.Max)
            )
        }
    }
}

/** What is recorded, and below it what arrives when that is another currency. */
@Composable
private fun TemplateAmount(
    template: Template,
    baseCurrency: String,
    modifier: Modifier = Modifier,
) {
    val entity = template.entity
    val currency = template.account?.asset?.code ?: baseCurrency
    val toCurrency = template.toAccount?.asset?.code ?: baseCurrency
    // The code is only news when it is not the currency of the screen
    val code = if (currency == baseCurrency) "" else " $currency"
    val sign = when (entity.type) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> Minus
        TransactionType.TRANSFER -> ""
    }
    val received = entity.toAmount?.takeIf { template.toAccount != null && toCurrency != currency }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = sign + entity.amount.format(currency) + code,
            style = MaterialTheme.typography.rowAmount.tabularNumbers(),
            color = if (entity.type == TransactionType.INCOME) {
                MaterialTheme.colorScheme.income
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        received?.let {
            Text(
                text = "\u2192 ${it.format(toCurrency)} $toCurrency",
                style = MaterialTheme.typography.rowDetail
            )
        }
    }
}

private val EditButtonOverhang = 12.dp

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
    val bank = previewAccount("BCA", "IDR")
    val wise = previewAccount("Wise", "USD")
    fun category(name: String, icon: String) = Category(
        id = CategoryId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = IconAsset.unsafe(icon),
        orderNum = 0.0,
    )
    val food = category("Food", "restaurant")
    listOf(
        previewTemplate("Kopi Kenangan", 24_000.0, goPay, category = food),
        previewTemplate("Warung Bu Sri", 28_000.0, goPay, category = food),
        previewTemplate("Gaji", 10_000_000.0, bank, TransactionType.INCOME),
        previewTemplate("Isi saldo GoPay", 500_000.0, bank, TransactionType.TRANSFER, toAccount = goPay),
        previewTemplate(
            title = "Kirim untuk keluarga di luar negeri",
            amount = 1_000_000.0,
            account = bank,
            type = TransactionType.TRANSFER,
            toAccount = wise,
            toAmount = 61.0
        ),
        previewTemplate("Dompet lama", 5_000.0, account = null),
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
