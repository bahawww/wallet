package com.ivy.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.data.backup.AutoBackupResult
import com.ivy.design.system.divider
import com.ivy.design.system.rowDetail
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.legacy.rootScreen
import com.ivy.legacy.ui.component.ThemePicker
import com.ivy.navigation.AttributionsScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.FeaturesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.GroupedSwitchItem
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.cardBackground
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.modal.ChooseStartDateOfMonthModal
import com.ivy.wallet.ui.theme.modal.CurrencyModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.NameModal
import com.ivy.wallet.ui.theme.modal.ProgressModal

/** Settings rows are a bit taller than rows of data. */
internal val SettingsRowHeight = 70.dp

private val ValueMaxWidth = 160.dp

/** The rows of the data group without the automatic backup. */
private const val OtherDataRows = 4

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.SettingsScreen() {
    val viewModel: SettingsViewModel = screenScopedViewModel()
    val rootScreen = rootScreen()

    UI(
        state = viewModel.uiState(),
        version = "${rootScreen.buildVersionName} (${rootScreen.buildVersionCode})",
        onBackupData = { viewModel.onEvent(SettingsEvent.BackupData(rootScreen)) },
        onExportToCsv = { viewModel.onEvent(SettingsEvent.ExportToCsv(rootScreen)) },
        onPickAutoBackupFolder = rememberAutoBackupFolderPicker(viewModel::onEvent),
        onEvent = viewModel::onEvent,
    )
}

@Suppress("LongMethod")
@ExperimentalFoundationApi
@Composable
private fun BoxWithConstraintsScope.UI(
    state: SettingsState,
    version: String,
    onBackupData: () -> Unit,
    onExportToCsv: () -> Unit,
    onPickAutoBackupFolder: () -> Unit,
    onEvent: (SettingsEvent) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    var currencyModalVisible by rememberSaveable { mutableStateOf(false) }
    var nameModalVisible by rememberSaveable { mutableStateOf(false) }
    var startDateModalVisible by rememberSaveable { mutableStateOf(false) }
    var deleteModalVisible by rememberSaveable { mutableStateOf(false) }
    var deleteFinalModalVisible by rememberSaveable { mutableStateOf(false) }
    val nav = navigation()

    WalletScaffold(
        title = stringResource(R.string.settings),
        onBack = { nav.onBackPressed() }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_lazy_column"),
            state = listState,
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item(key = "appearance") {
                val count = if (state.languageOptionVisible) 2 else 1
                Column {
                    GroupTitle(
                        text = stringResource(R.string.appearance),
                        modifier = Modifier.firstGroupTitle(),
                    )
                    ThemeCard(state = state, count = count, onEvent = onEvent)
                    if (state.languageOptionVisible) {
                        SettingsRow(
                            index = 1,
                            count = count,
                            icon = R.drawable.ic_globe,
                            title = stringResource(R.string.language),
                            value = languageName(),
                            onClick = { onEvent(SettingsEvent.SwitchLanguage) },
                        )
                    }
                }
            }

            item(key = "profile") {
                Group(title = stringResource(R.string.account)) {
                    SettingsRow(
                        index = 0,
                        count = 2,
                        icon = R.drawable.ic_user,
                        title = stringResource(R.string.your_name),
                        value = state.name.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.anonymous),
                        valueTag = "local_account_name",
                        modifier = Modifier.testTag("settings_profile_card"),
                        onClick = { nameModalVisible = true },
                    )
                    SettingsRow(
                        index = 1,
                        count = 2,
                        icon = R.drawable.ic_currency,
                        title = stringResource(R.string.currency),
                        value = state.currencyCode,
                        onClick = { currencyModalVisible = true },
                    )
                }
            }

            item(key = "security") {
                Group(title = stringResource(R.string.security_privacy)) {
                    SettingsSwitchRow(
                        index = 0,
                        count = 3,
                        icon = R.drawable.ic_shield,
                        title = stringResource(R.string.lock_app),
                        checked = state.lockApp,
                        onCheckedChange = { onEvent(SettingsEvent.SetLockApp(it)) },
                    )
                    SettingsSwitchRow(
                        index = 1,
                        count = 3,
                        icon = R.drawable.ic_eye_off,
                        title = stringResource(R.string.hide_balance),
                        checked = state.hideCurrentBalance,
                        onCheckedChange = { onEvent(SettingsEvent.SetHideCurrentBalance(it)) },
                    )
                    SettingsSwitchRow(
                        index = 2,
                        count = 3,
                        icon = R.drawable.ic_income,
                        title = stringResource(R.string.hide_income),
                        checked = state.hideIncome,
                        onCheckedChange = { onEvent(SettingsEvent.SetHideIncome(it)) },
                    )
                }
            }

            item(key = "data") {
                val autoBackupRows = autoBackupRowCount(state.autoBackup)
                val count = OtherDataRows + autoBackupRows
                Group(title = stringResource(R.string.import_export)) {
                    SettingsRow(
                        index = 0,
                        count = count,
                        icon = R.drawable.ic_line_shield,
                        title = stringResource(R.string.backup_data),
                        onClick = onBackupData,
                    )
                    AutoBackupRows(
                        state = state.autoBackup,
                        firstIndex = 1,
                        count = count,
                        onPickFolder = onPickAutoBackupFolder,
                        onEvent = onEvent,
                    )
                    SettingsRow(
                        index = 1 + autoBackupRows,
                        count = count,
                        icon = R.drawable.ic_upload,
                        title = stringResource(R.string.restore_wallet_backup),
                        onClick = {
                            nav.navigateTo(
                                ImportScreen(launchedFromOnboarding = false, restoreBackup = true)
                            )
                        },
                    )
                    SettingsRow(
                        index = 2 + autoBackupRows,
                        count = count,
                        icon = R.drawable.ic_import,
                        title = stringResource(R.string.import_data),
                        onClick = {
                            nav.navigateTo(ImportScreen(launchedFromOnboarding = false))
                        },
                    )
                    SettingsRow(
                        index = 3 + autoBackupRows,
                        count = count,
                        icon = R.drawable.ic_export_csv,
                        title = stringResource(R.string.export_to_csv),
                        description = stringResource(R.string.do_not_use_for_backup_purposes),
                        onClick = onExportToCsv,
                    )
                }
            }

            item(key = "app") {
                Group(title = stringResource(R.string.app_settings)) {
                    SettingsSwitchRow(
                        index = 0,
                        count = 5,
                        icon = R.drawable.ic_line_notification,
                        title = stringResource(R.string.show_notifications),
                        checked = state.showNotifications,
                        onCheckedChange = { onEvent(SettingsEvent.SetShowNotifications(it)) },
                    )
                    SettingsRow(
                        index = 1,
                        count = 5,
                        icon = R.drawable.ic_custom_calendar,
                        title = stringResource(R.string.start_date_of_month),
                        value = state.startDateOfMonth,
                        onClick = { startDateModalVisible = true },
                    )
                    SettingsSwitchRow(
                        index = 2,
                        count = 5,
                        icon = R.drawable.ic_transfer,
                        title = stringResource(R.string.transfers_as_income_expense),
                        checked = state.treatTransfersAsIncomeExpense,
                        onCheckedChange = {
                            onEvent(SettingsEvent.SetTransfersAsIncomeExpense(it))
                        },
                    )
                    SettingsRow(
                        index = 3,
                        count = 5,
                        icon = R.drawable.ic_currency,
                        title = stringResource(R.string.exchange_rates),
                        onClick = { nav.navigateTo(ExchangeRatesScreen) },
                    )
                    SettingsRow(
                        index = 4,
                        count = 5,
                        icon = R.drawable.ic_custom_programming,
                        title = stringResource(R.string.advanced_features),
                        onClick = { nav.navigateTo(FeaturesScreen) },
                    )
                }
            }

            item(key = "other") {
                Group(title = stringResource(R.string.other)) {
                    SettingsRow(
                        index = 0,
                        count = 1,
                        icon = R.drawable.ic_line_globe,
                        title = stringResource(R.string.attributions),
                        onClick = { nav.navigateTo(AttributionsScreen) },
                    )
                }
            }

            item(key = "danger") {
                Group(
                    title = stringResource(R.string.danger_zone),
                    titleColor = MaterialTheme.colorScheme.error,
                ) {
                    GroupedListItem(
                        index = 0,
                        count = 1,
                        onClick = { deleteModalVisible = true },
                        modifier = Modifier.heightIn(min = SettingsRowHeight),
                        leading = {
                            MenuIcon(
                                icon = R.drawable.ic_delete,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.delete_all_user_data),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            item(key = "version") {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    text = version,
                    style = MaterialTheme.typography.rowDetail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    CurrencyModal(
        title = stringResource(R.string.set_currency),
        initialCurrency = IvyCurrency.fromCode(state.currencyCode),
        visible = currencyModalVisible,
        dismiss = { currencyModalVisible = false }
    ) {
        onEvent(SettingsEvent.SetCurrency(it))
    }

    NameModal(
        visible = nameModalVisible,
        name = state.name,
        dismiss = { nameModalVisible = false }
    ) {
        onEvent(SettingsEvent.SetName(it))
    }

    ChooseStartDateOfMonthModal(
        visible = startDateModalVisible,
        selectedStartDateOfMonth = state.startDateOfMonth.toInt(),
        dismiss = { startDateModalVisible = false }
    ) {
        onEvent(SettingsEvent.SetStartDateOfMonth(it))
    }

    DeleteModal(
        title = stringResource(R.string.delete_all_user_data_question),
        description = stringResource(
            R.string.delete_all_user_data_warning,
            stringResource(R.string.your_account)
        ),
        visible = deleteModalVisible,
        dismiss = { deleteModalVisible = false },
        onDelete = {
            deleteModalVisible = false
            deleteFinalModalVisible = true
        }
    )

    DeleteModal(
        title = stringResource(
            R.string.confirm_all_userd_data_deletion,
            stringResource(R.string.all_of_your_data)
        ),
        description = stringResource(R.string.final_deletion_warning),
        visible = deleteFinalModalVisible,
        dismiss = { deleteFinalModalVisible = false },
        onDelete = { onEvent(SettingsEvent.DeleteAllUserData) }
    )

    ProgressModal(
        title = stringResource(R.string.exporting_data),
        description = stringResource(R.string.exporting_data_description),
        visible = state.progressState
    )
}

/** The two themes and whether dark means pure black. The first part of a card of [count] parts. */
@Composable
private fun ThemeCard(state: SettingsState, count: Int, onEvent: (SettingsEvent) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackground(index = 0, count = count)
    ) {
        ThemePicker(
            modifier = Modifier.padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 10.dp),
            theme = state.currentTheme,
            amoledDark = state.amoledDark,
            onSelect = { onEvent(SettingsEvent.SetTheme(it)) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.divider,
        )
        // Inside the card already, so a row without a background of its own, placed like the others
        GroupedSwitchItem(
            index = 0,
            count = 1,
            checked = state.amoledDark,
            onCheckedChange = { onEvent(SettingsEvent.SetAmoledDark(it)) },
            modifier = Modifier
                .padding(start = 6.dp, end = 8.dp)
                .heightIn(min = SettingsRowHeight),
            leading = { MenuIcon(R.drawable.ic_amoled) },
            onSheet = true,
        ) {
            Text(text = stringResource(R.string.use_amoled_dark_mode))
        }
    }
}

@Composable
private fun languageName(): String {
    val locale = LocalConfiguration.current.locales[0]
    return locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
}

@Composable
private fun Group(
    title: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = GroupedListArrangement) {
        GroupTitle(text = title, color = titleColor)
        content()
    }
}

@Composable
private fun SettingsRow(
    index: Int,
    count: Int,
    @DrawableRes icon: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    valueTag: String = "",
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        modifier = modifier.heightIn(min = SettingsRowHeight),
        leading = { MenuIcon(icon) },
        supporting = description?.let { { Text(text = it) } },
        trailing = value?.let {
            {
                Text(
                    modifier = Modifier
                        .widthIn(max = ValueMaxWidth)
                        .testTag(valueTag),
                    text = it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(text = title)
    }
}

@Composable
private fun SettingsSwitchRow(
    index: Int,
    count: Int,
    @DrawableRes icon: Int,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    GroupedSwitchItem(
        index = index,
        count = count,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.heightIn(min = SettingsRowHeight),
        leading = { MenuIcon(icon) },
    ) {
        Text(text = title)
    }
}

@ExperimentalFoundationApi
@Preview
@Composable
private fun Preview(
    theme: Theme = Theme.LIGHT,
    amoledDark: Boolean = false,
    firstVisibleItem: Int = 0,
    name: String = "Bahar",
    lockApp: Boolean = true,
) {
    IvyWalletPreview(theme, amoledDark) {
        UI(
            state = SettingsState(
                currencyCode = "IDR",
                name = name,
                currentTheme = theme,
                amoledDark = amoledDark,
                lockApp = lockApp,
                showNotifications = true,
                hideCurrentBalance = false,
                hideIncome = false,
                treatTransfersAsIncomeExpense = false,
                startDateOfMonth = "1",
                progressState = false,
                languageOptionVisible = true,
                autoBackup = AutoBackupState(
                    folderName = "Backups",
                    frequency = AutoBackupFrequency.DAILY,
                    lastBackup = "Today, Dec 24 09:24",
                    lastResult = AutoBackupResult.SAVED,
                    progress = null,
                ),
            ),
            version = "2026.12.23 (207)",
            onBackupData = {},
            onExportToCsv = {},
            onPickAutoBackupFolder = {},
            onEvent = {},
            listState = rememberLazyListState(firstVisibleItem),
        )
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsUiTest(
    isDark: Boolean,
    amoledDark: Boolean = false,
    firstVisibleItem: Int = 0,
    name: String = "Bahar",
) {
    Preview(if (isDark) Theme.DARK else Theme.LIGHT, amoledDark, firstVisibleItem, name)
}
