package com.ivy.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ivy.base.legacy.Theme
import com.ivy.domain.RootScreen
import com.ivy.home.HomeEvent
import com.ivy.home.HomeState
import com.ivy.home.HomeUi
import com.ivy.home.HomeViewModel
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.rootScreen
import com.ivy.legacy.ui.kit.notificationsAllowed
import com.ivy.legacy.ui.kit.toKit
import com.ivy.navigation.AboutScreen
import com.ivy.navigation.AppLockScreen
import com.ivy.navigation.AutoBackupScreen
import com.ivy.navigation.FeaturesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.IntroStart
import com.ivy.navigation.NotificationsScreen
import com.ivy.navigation.OnboardingScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.MiniScreen
import com.ivy.ui.kit.benda.ThemeMinis
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.KitWindow
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.kitDay

private val RowMinHeight = 56.dp
private val AfterThemes = 6.dp

/** What the rows need from outside of the page. */
class SettingsActions(
    val onOpen: (Screen) -> Unit,
    val onBack: () -> Unit,
    val root: () -> RootScreen,
)

@Composable
fun SettingsScreen() {
    val viewModel: SettingsViewModel = screenScopedViewModel()
    // One for both miniatures
    val home: HomeViewModel = screenScopedViewModel()
    val nav = navigation()
    val rootScreen = rootScreen()
    val ivyContext = ivyWalletCtx()
    val context = LocalContext.current
    val state = viewModel.uiState()

    // Read again when the page comes back, also from the settings of the phone
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        resumes++
        viewModel.onEvent(SettingsEvent.Refresh)
    }
    val isNotifying = remember(state.notifyingKinds, resumes) {
        state.notifyingKinds?.any { notificationsAllowed(context, it) }
    }
    LaunchedEffect(state.currencyCode, state.startDay) {
        val startDay = state.startDay
        if (state.currencyCode != null && startDay != null) {
            home.onEvent(HomeEvent.SetPeriod(ivyContext.selectedPeriod.toKit(startDay)))
        }
    }
    val openedAt = kitNow()
    val clock = kitTime(remember { openedAt.toLocalTime() })

    SettingsUi(
        state = state,
        home = home.uiState(),
        clock = clock,
        isNotifying = isNotifying,
        onEvent = { event ->
            if (event is SettingsEvent.SetHideCurrentBalance) {
                home.onEvent(HomeEvent.SetHideBalance(event.hideCurrentBalance))
            }
            viewModel.onEvent(event)
        },
        actions = SettingsActions(
            onOpen = nav::navigateTo,
            onBack = { nav.back() },
            root = { rootScreen },
        ),
    )
}

@Composable
fun SettingsUi(
    state: SettingsState,
    home: HomeState,
    clock: String,
    isNotifying: Boolean?,
    onEvent: (SettingsEvent) -> Unit,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    start: SettingsSheet = SettingsSheet.None,
) {
    var sheet by rememberSaveable { mutableStateOf(start) }

    Box(modifier.fillMaxSize()) {
        KitPage(
            bar = { KitBar(title = stringResource(R.string.k3_common_settings), onBack = actions.onBack) }
        ) {
            item(key = "themes") {
                Themes(state, home, clock, onEvent)
                Spacer(Modifier.height(AfterThemes))
            }
            item(key = "general") {
                GeneralRows(state, isNotifying, onEvent, actions.onOpen) { sheet = it }
            }
            item(key = "privacy") { PrivacyRows(state, onEvent, actions.onOpen) }
            item(key = "data") { DataRows(state, onEvent, actions) }
            item(key = "app") { AppRows(actions.onOpen) }
        }
        if (state.isDeleting) TouchShield()
    }
    SettingsSheets(state, onEvent, actions.root, sheet) { sheet = SettingsSheet.None }
}

/** Nothing can be tapped while the data is deleted. */
@Composable
private fun TouchShield() {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
    )
}

@Composable
private fun Themes(
    state: SettingsState,
    home: HomeState,
    clock: String,
    onEvent: (SettingsEvent) -> Unit,
) {
    ThemeMinis(
        dark = Kit.colors.isDark,
        lightLabel = stringResource(R.string.k3_settings_theme_light),
        darkLabel = stringResource(R.string.k3_settings_theme_dark),
        font = Kit.type.font,
        k = Kit.type.k,
        onPick = { isDark -> onEvent(SettingsEvent.SetTheme(if (isDark) Theme.DARK else Theme.LIGHT)) },
    ) { isDark ->
        MiniScreen(isDark, clock) {
            KitWindow(
                floating = KitFloating(KitDock.Tabs, KitTab.Home, hasTemplates = true),
                hideAmounts = home.hideBalance,
                baseCurrency = state.currencyCode ?: "IDR",
            ) {
                HomeUi(
                    home.copy(
                        hideTotalBalance = state.hideTotalBalance,
                        hideAccountBalances = state.hideAccountBalances,
                    ),
                    onEvent = {},
                )
            }
        }
    }
}

@Composable
private fun GeneralRows(
    state: SettingsState,
    isNotifying: Boolean?,
    onEvent: (SettingsEvent) -> Unit,
    onOpen: (Screen) -> Unit,
    onSheet: (SettingsSheet) -> Unit,
) {
    val isDark = Kit.colors.isDark
    SwitchRow(
        title = stringResource(R.string.k3_settings_theme_system),
        checked = state.theme == Theme.AUTO,
        onChange = { follows ->
            val shown = if (isDark) Theme.DARK else Theme.LIGHT
            onEvent(SettingsEvent.SetTheme(if (follows) Theme.AUTO else shown))
        },
        minHeight = RowMinHeight,
    )
    val emptyName = stringResource(R.string.k3_settings_name_empty)
    ValueRow(
        title = R.string.k3_common_name,
        value = state.name?.ifBlank { emptyName },
    ) { onSheet(SettingsSheet.Name) }
    val locale = kitLocale()
    val language = AppLanguage.of(locale)
    ValueRow(
        title = R.string.k3_settings_language,
        value = language?.let { stringResource(it.label) }
            ?: locale.getDisplayLanguage(locale).replaceFirstChar { it.uppercase(locale) },
    ) { onSheet(SettingsSheet.Language) }
    ValueRow(
        title = R.string.k3_common_currency,
        value = state.currencyCode,
    ) { onSheet(SettingsSheet.Currency) }
    ValueRow(
        title = R.string.k3_settings_month_start,
        value = state.startDay?.let {
            if (it == 1) {
                stringResource(R.string.k3_settings_month_first)
            } else {
                stringResource(R.string.k3_settings_month_payday_value, it)
            }
        },
    ) { onSheet(SettingsSheet.StartDay) }
    ValueRow(
        title = R.string.k3_common_notifications,
        value = isNotifying?.let { onOff(it) },
    ) { onOpen(NotificationsScreen) }
}

@Composable
private fun PrivacyRows(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    onOpen: (Screen) -> Unit,
) {
    DayHeader(stringResource(R.string.k3_settings_privacy))
    ValueRow(
        title = R.string.k3_common_app_lock,
        value = state.lockApp?.let { onOff(it) },
    ) { onOpen(AppLockScreen()) }
    SwitchRow(
        title = stringResource(R.string.k3_common_hide_balance),
        checked = state.hideBalance,
        onChange = { onEvent(SettingsEvent.SetHideCurrentBalance(it)) },
        minHeight = RowMinHeight,
    )
    SwitchRow(
        title = stringResource(R.string.k3_settings_hide_total_balance),
        checked = state.hideTotalBalance,
        onChange = { onEvent(SettingsEvent.SetHideTotalBalance(it)) },
        minHeight = RowMinHeight,
    )
    SwitchRow(
        title = stringResource(R.string.k3_settings_hide_account_balances),
        checked = state.hideAccountBalances,
        onChange = { onEvent(SettingsEvent.SetHideAccountBalances(it)) },
        minHeight = RowMinHeight,
    )
}

@Composable
private fun DataRows(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    actions: SettingsActions,
) {
    DayHeader(stringResource(R.string.k3_settings_data))
    ValueRow(
        title = R.string.k3_settings_backup,
        value = backupText(state.backup),
    ) { onEvent(SettingsEvent.BackupData(actions.root())) }
    ValueRow(
        title = R.string.k3_common_auto_backup,
        value = stringResource(autoBackupText(state.autoBackup)),
        isStrong = state.autoBackup == AutoBackupValue.Failed ||
            state.autoBackup == AutoBackupValue.FolderLost,
    ) { actions.onOpen(AutoBackupScreen) }
    ValueRow(title = R.string.k3_common_restore_backup) {
        actions.onOpen(ImportScreen(launchedFromOnboarding = false, restoreBackup = true))
    }
    val overlay = LocalKitOverlay.current
    val noTransactions = stringResource(R.string.k3_common_no_transactions)
    ValueRow(title = R.string.k3_settings_export_csv) {
        onEvent(
            SettingsEvent.ExportToCsv(actions.root()) { overlay.show(KitToast(noTransactions)) }
        )
    }
    ValueRow(title = R.string.k3_settings_delete_all) { onEvent(SettingsEvent.AskDelete) }
}

@Composable
private fun AppRows(onOpen: (Screen) -> Unit) {
    DayHeader(stringResource(R.string.k3_common_app))
    ValueRow(title = R.string.k3_settings_features) { onOpen(FeaturesScreen) }
    ValueRow(title = R.string.k3_common_about) { onOpen(AboutScreen) }
    ValueRow(title = R.string.k3_settings_intro) { onOpen(OnboardingScreen(IntroStart.ViewOnly)) }
}

@Composable
private fun ValueRow(
    title: Int,
    value: String? = null,
    isStrong: Boolean = false,
    onClick: () -> Unit,
) {
    KitRow(
        title = stringResource(title),
        value = value,
        minHeight = RowMinHeight,
        isValueQuiet = true,
        isValueStrong = isStrong,
        selected = isPaneSelected { screen ->
            when (title) {
                R.string.k3_settings_features -> screen == FeaturesScreen
                R.string.k3_common_about -> screen == AboutScreen
                R.string.k3_common_notifications -> screen == NotificationsScreen
                R.string.k3_common_app_lock -> screen is AppLockScreen
                R.string.k3_common_auto_backup -> screen == AutoBackupScreen
                R.string.k3_settings_intro -> screen is OnboardingScreen
                R.string.k3_common_restore_backup -> screen is ImportScreen
                else -> false
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun onOff(isOn: Boolean): String =
    stringResource(if (isOn) R.string.k3_settings_on else R.string.k3_settings_off)

/** Null = no value: not read yet, or a backup of 2.0 without its time. */
@Composable
private fun backupText(backup: BackupValue?): String? = when (backup) {
    null, BackupValue.NoTime -> null
    BackupValue.Never -> stringResource(R.string.k3_settings_never)
    is BackupValue.At -> kitDay(
        date = backup.date,
        now = kitNow().toLocalDate(),
        locale = kitLocale(),
        today = stringResource(R.string.k3_common_today),
        yesterday = stringResource(R.string.k3_common_yesterday),
    )
}

private fun autoBackupText(value: AutoBackupValue): Int = when (value) {
    AutoBackupValue.Off -> R.string.k3_settings_off
    AutoBackupValue.Daily -> R.string.k3_autobackup_daily
    AutoBackupValue.Weekly -> R.string.k3_common_weekly
    AutoBackupValue.Failed -> R.string.k3_autobackup_failed
    AutoBackupValue.FolderLost -> R.string.k3_autobackup_folder_lost
}
