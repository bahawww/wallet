package com.ivy.wallet

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.Toast // kit-ok: outside of the composition
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.design.api.LocalTimeConverter
import com.ivy.legacy.LocalWalletCtx
import androidx.compose.foundation.layout.BoxWithConstraints
import com.ivy.IvyNavGraph
import com.ivy.base.legacy.Theme
import com.ivy.base.time.TimeConverter
import com.ivy.design.system.IvyMaterial3Theme // kit-ok: the frame around the kit
import com.ivy.domain.RootScreen
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.utils.activityForResultLauncher
import com.ivy.legacy.utils.simpleActivityForResultLauncher
import com.ivy.main.WalletFrame
import com.ivy.main.kitPlace
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.R
import com.ivy.ui.component.LocalStatusBarGround // kit-ok: the frame around the kit
import com.ivy.ui.component.StatusBarGround // kit-ok: the frame around the kit
import com.ivy.ui.component.SystemBarIcons // kit-ok: the frame around the kit
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.benda.PaperCache
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.kitFade
import com.ivy.wallet.ui.applocked.Cover
import com.ivy.wallet.ui.applocked.LockLayer
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import com.ivy.widget.templates.TemplatesWidgetReceiver
import com.ivy.widget.transaction.AddTransactionWidget
import com.ivy.widget.transaction.AddTransactionWidgetCompact
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

private const val RevealMillis = 300
private const val RevealDelay = 80
private const val SplashTimeoutMillis = 1_000L
private const val OutX1 = 0f
private const val OutY1 = 0f
private const val OutX2 = 0.58f
private const val OutY2 = 1f

@AndroidEntryPoint
@Suppress("TooManyFunctions")
class RootActivity : AppCompatActivity(), RootScreen {
    @Inject
    lateinit var ivyContext: IvyWalletCtx

    @Inject
    lateinit var navigation: Navigation

    @Inject
    lateinit var timeConverter: TimeConverter

    private lateinit var openFileLauncher: ActivityResultLauncher<Unit>

    /** Name and MIME type of the new file. */
    private lateinit var createDocumentLauncher: ActivityResultLauncher<Pair<String, String>>

    private val viewModel: RootViewModel by viewModels()

    @Volatile
    private var isLockReady = false
    private var isSplashHeld = false
    private var splashListener: ViewTreeObserver.OnPreDrawListener? = null
    private var splashRelease: Runnable? = null

    /** Off on a clean Beranda, so that the system shows where back goes before the finger lets go. */
    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            val handledInApp = !viewModel.isAppLocked() && navigation.onBackPressed()
            if (!handledInApp) {
                delegateBackToSystem()
            }
        }

        private fun delegateBackToSystem() {
            isEnabled = false
            onBackPressedDispatcher.onBackPressed()
            isEnabled = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        // The pages go under the navigation bar as they are, also with three buttons
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        if (finishIfLauncherStartAboveAnother()) return
        val isRecreated = savedInstanceState != null
        setupApp(isRecreated = isRecreated)
        val isSpecialStart = viewModel.hasSpecialStart(intent)
        val initialSystemDark =
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        viewModel.start(initialSystemDark, intent)
        if (!isRecreated) {
            ivyContext.isHomeReady = false
            holdSplash(isSpecialStart)
        }
        setContent {
            val viewModel: RootViewModel = viewModel()
            val isSystemInDarkTheme = isSystemInDarkTheme()

            LaunchedEffect(isSystemInDarkTheme) { viewModel.start(isSystemInDarkTheme, intent) }

            val appLocked by viewModel.appLocked.collectAsState()
            val statusBarGround = remember { StatusBarGround() }
            CompositionLocalProvider(LocalStatusBarGround provides statusBarGround) {
                IvyMaterial3Theme(
                    dark = isDarkThemeEnabled(systemDarkTheme = isSystemInDarkTheme),
                ) {
                    SystemBarIcons(statusBarGround)
                    BackAtRest(isLocked = appLocked)
                    AppContent(appLocked, viewModel)
                }
            }
        }
    }

    /**
     * Nothing while it is not known whether the app is locked. A locked app composes its pages only after the
     * first unlock; later they stay below the lock, unseen and unreadable, so that drafts survive.
     */
    // The lock needs the one model of the activity
    @Suppress("FunctionNaming", "ViewModelForwarding")
    @OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
    @Composable
    private fun AppContent(isLocked: Boolean?, viewModel: RootViewModel) {
        if (isLocked == null) return
        CompositionLocalProvider(
            LocalWalletCtx provides ivyContext,
            LocalTimeConverter provides timeConverter,
        ) {
            val alpha by animateFloatAsState(
                targetValue = if (isLocked) 0f else 1f,
                animationSpec = if (isLocked) snap() else kitFade(RevealMillis, RevealDelay),
                label = "unlock",
            )
            if (!isLocked || viewModel.wasUnlocked) {
                val hidden = if (isLocked) Modifier.clearAndSetSemantics {} else Modifier
                Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.then(hidden)) {
                    WalletFrame(navigation) {
                        PinChangedToast(viewModel.isPinChanged) { viewModel.isPinChanged = false }
                        NavigationRoot(navigation, place = { kitPlace(it, ivyContext) }) { screen ->
                            // Each screen covers the one below it
                            BoxWithConstraints(Modifier.fillMaxSize().background(Kit.colors.bg)) { IvyNavGraph(screen) }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().background(Kit.colors.bg))
            }
            LockLayer(
                root = viewModel,
                isLocked = isLocked,
                onLeave = { moveTaskToBack(true) },
                onReady = {
                    isLockReady = true
                    if (isSplashHeld) findViewById<View>(android.R.id.content)?.invalidate()
                },
            )
            if (viewModel.isCovered) Cover()
        }
    }

    @Suppress("FunctionNaming")
    @Composable
    private fun PinChangedToast(isChanged: Boolean, onShow: () -> Unit) {
        val show by rememberUpdatedState(onShow)
        val overlay = LocalKitOverlay.current
        val text = stringResource(R.string.k3_lock_pin_changed)
        LaunchedEffect(isChanged) {
            if (isChanged) {
                show()
                overlay.show(KitToast(text))
            }
        }
    }

    /** Nothing to close in the app: back belongs to the system. */
    @Suppress("FunctionNaming")
    @Composable
    private fun BackAtRest(isLocked: Boolean?) {
        val isAtRest = isLocked == true || navigation.isAtRoot &&
            navigation.currentScreen == MainScreen && ivyContext.mainTab == MainTab.HOME
        SideEffect { backCallback.isEnabled = !isAtRest }
    }

    private fun finishIfLauncherStartAboveAnother(): Boolean =
        intent.isLauncherStartAboveAnother(isTaskRoot).also { if (it) finish() }

    /** The task keeps the intent, but only a new tap on a widget or notification opens its screen. */
    private fun dropUsedWidgetRequest(isRecreated: Boolean) {
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (isRecreated || fromHistory) {
            intent.removeExtra(RootViewModel.EXTRA_ADD_TRANSACTION_TYPE)
            intent.removeExtra(RootViewModel.EXTRA_TRANSACTION_ID)
            intent.removeExtra(RootViewModel.EXTRA_OPEN_BUDGETS)
            intent.removeExtra(RootViewModel.EXTRA_OPEN_TEMPLATES)
            intent.removeExtra(RootViewModel.EXTRA_OPEN_AUTO_BACKUP)
            intent.removeExtra(RootViewModel.EXTRA_OPEN_PLANNED)
        }
    }

    private fun setupApp(isRecreated: Boolean) {
        dropUsedWidgetRequest(isRecreated)
        setupActivityForResultLaunchers()
        setupBackNavigation()
        watchPermissionRequests()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        requestHighestRefreshRate()
        window.decorView.post {
            lifecycleScope.launch(Dispatchers.Default) {
                AddTransactionWidget.updateBroadcast(this@RootActivity)
                AddTransactionWidgetCompact.updateBroadcast(this@RootActivity)
                WalletBalanceWidgetReceiver.updateBroadcast(this@RootActivity)
                TemplatesWidgetReceiver.updateBroadcast(this@RootActivity)
            }
        }
    }

    /** Keeps the system splash until the first themed screen (with Home data when opening Home) is ready. */
    private fun holdSplash(isSpecialStart: Boolean) {
        val content = findViewById<View>(android.R.id.content) ?: return
        val deadline = SystemClock.uptimeMillis() + SplashTimeoutMillis
        var timedOut = false
        isSplashHeld = true
        val release = Runnable {
            timedOut = true
            clearSplashHold(content)
            content.invalidate()
        }
        splashRelease = release
        val listener = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!timedOut && SystemClock.uptimeMillis() < deadline && !isColdStartReady(isSpecialStart)) {
                    return false
                }
                clearSplashHold(content)
                return true
            }
        }
        splashListener = listener
        content.viewTreeObserver.addOnPreDrawListener(listener)
        content.postDelayed(release, SplashTimeoutMillis)
        installSplashExit(isSpecialStart)
    }

    private fun isColdStartReady(isSpecialStart: Boolean): Boolean {
        val locked = viewModel.appLocked.value
        return when {
            locked == null -> false
            locked -> isLockReady
            isSpecialStart -> true
            else ->
                navigation.currentScreen != MainScreen ||
                    ivyContext.mainTab != MainTab.HOME ||
                    ivyContext.isHomeReady
        }
    }

    private fun clearSplashHold(content: View) {
        if (!isSplashHeld) return
        isSplashHeld = false
        splashRelease?.let(content::removeCallbacks)
        splashRelease = null
        val listener = splashListener ?: return
        splashListener = null
        if (content.viewTreeObserver.isAlive) content.viewTreeObserver.removeOnPreDrawListener(listener)
    }

    private fun installSplashExit(isSpecialStart: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        splashScreen.setOnExitAnimationListener { splashView ->
            val calm = Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
            if (isSpecialStart || calm || viewModel.isAppLocked()) {
                splashView.remove()
                return@setOnExitAnimationListener
            }
            splashView.animate()
                .alpha(0f)
                .setDuration(KitTime.Fade.toLong())
                .setInterpolator(PathInterpolator(OutX1, OutY1, OutX2, OutY2))
                .setListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator): Unit = splashView.remove()
                        override fun onAnimationCancel(animation: Animator): Unit = splashView.remove()
                    }
                )
                .start()
        }
    }

    /** Many phones run an app at 60 Hz until its window asks for more. */
    private fun requestHighestRefreshRate() {
        val display = ContextCompat.getDisplayOrDefault(this)
        val fastest = fastestMode(display.mode, display.supportedModes.asList())
        window.attributes = window.attributes.apply { preferredDisplayModeId = fastest.modeId }
    }

    // Since targetSdk 36 the system no longer calls Activity.onBackPressed(),
    // so back must go through the OnBackPressedDispatcher.
    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, backCallback)
    }

    private fun isDarkThemeEnabled(systemDarkTheme: Boolean): Boolean {
        return when (ivyContext.theme) {
            Theme.LIGHT -> false
            Theme.DARK, Theme.AMOLED_DARK -> true
            else -> systemDarkTheme
        }
    }

    private fun setupActivityForResultLaunchers() {
        openFileLauncher()

        createDocumentLauncher()
    }

    private fun createDocumentLauncher() {
        createDocumentLauncher = activityForResultLauncher(
            createIntent = { _, (name, mime) ->
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = mime
                    putExtra(Intent.EXTRA_TITLE, name)
                }
            }
        ) { _, intent ->
            viewModel.onDocumentCreated?.invoke(intent?.data)
        }
    }

    override fun createDocument(name: String, mime: String, onResult: (Uri?) -> Unit) {
        viewModel.onDocumentCreated = onResult
        createDocumentLauncher.launch(name to mime)
    }

    private fun openFileLauncher() {
        openFileLauncher = simpleActivityForResultLauncher(
            intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
        ) { _, intent ->
            intent?.data?.also {
                viewModel.onFileOpened?.invoke(it)
            }
        }

        ivyContext.openFile = { onFileOpenedCallback ->
            viewModel.onFileOpened = onFileOpenedCallback

            openFileLauncher.launch(Unit)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Drawn again when a page needs it
        PaperCache.clear()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        secureWindow(viewModel.isAppLockEnabled() && !hasFocus)
    }

    private fun secureWindow(isSecure: Boolean) {
        if (isSecure) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncExchangeRatesOnResume()
        viewModel.resumed()
    }

    override fun onPause() {
        super.onPause()
        if (viewModel.isAppLockEnabled()) secureWindow(true)
        viewModel.paused(isRecreating = isChangingConfigurations)
    }

    override fun onDestroy() {
        findViewById<View>(android.R.id.content)?.let(::clearSplashHold)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) splashScreen.clearOnExitAnimationListener()
        ActivityCompat.setPermissionCompatDelegate(null)
        super.onDestroy()
    }

    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        super.startActivityForResult(intent, requestCode, options)
        viewModel.leaveByWallet()
    }

    fun leaveByWallet() {
        viewModel.leaveByWallet()
    }

    fun cameBack() {
        viewModel.cameBack()
    }

    /** Asking for a permission also opens a screen of Android; Android still handles it. */
    private fun watchPermissionRequests() {
        ActivityCompat.setPermissionCompatDelegate(object : ActivityCompat.PermissionCompatDelegate {
            override fun requestPermissions(
                activity: Activity,
                permissions: Array<out String>,
                requestCode: Int
            ): Boolean {
                viewModel.leaveByWallet()
                return false
            }

            override fun onActivityResult(
                activity: Activity,
                requestCode: Int,
                resultCode: Int,
                data: Intent?
            ): Boolean = false
        })
    }

    override fun onStop() {
        super.onStop()
        // These widgets only reload when asked to
        WalletBalanceWidgetReceiver.updateBroadcast(this)
        TemplatesWidgetReceiver.updateBroadcast(this)
    }

    @Suppress("TooGenericExceptionCaught")
    override fun openUrlInBrowser(url: String) {
        try {
            val browserIntent = Intent(Intent.ACTION_VIEW)
            browserIntent.data = Uri.parse(url)
            startActivity(browserIntent)
        } catch (e: Exception) {
            Timber.e(e, "Cannot open URL in browser, intent not supported.")
            Toast.makeText( // kit-ok: outside of the composition
                this,
                "No browser app found. Visit manually: $url",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Suppress("SwallowedException")
    override fun openGooglePlayAppPage(appId: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$appId")))
        } catch (e: ActivityNotFoundException) {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$appId")
                )
            )
        }
    }

    override fun shareFile(uri: Uri, mime: String) {
        val intent = Intent.createChooser(
            Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                type = mime
            },
            null
        )
        startActivity(intent)
    }

    override val isDebug: Boolean
        get() = BuildConfig.DEBUG
    override val buildVersionName: String
        get() = BuildConfig.VERSION_NAME
    override val buildVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    override fun <T> pinWidget(widget: Class<T>) {
        val appWidgetManager: AppWidgetManager = this.getSystemService(AppWidgetManager::class.java)
        val addTransactionWidget = ComponentName(this, widget)
        appWidgetManager.requestPinAppWidget(addTransactionWidget, null, null)
    }
}

/**
 * A task that a widget or a notification started gets a second activity from the launcher,
 * which would take over the navigation and the file pickers of the one below.
 */
internal fun Intent.isLauncherStartAboveAnother(isTaskRoot: Boolean): Boolean =
    !isTaskRoot && action == Intent.ACTION_MAIN && hasCategory(Intent.CATEGORY_LAUNCHER)

/** Never another resolution: that would restart the display and scale the app. */
internal fun fastestMode(current: Display.Mode, supported: List<Display.Mode>): Display.Mode =
    (supported + current)
        .filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        .maxBy { it.refreshRate }
