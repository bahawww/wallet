@file:Suppress(
    "DEPRECATION",
    "MagicNumber",
    "DataClassDefaultValues",
    "LongParameterList",
    "CompositionLocalAllowlist",
    "ArgumentListWrapping",
    "ParameterListWrapping",
)

package com.ivy.ui.testing.kit

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Insets
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowInsets
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRatio
import com.android.resources.ScreenSize
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.IvyMaterial3Theme
import com.ivy.ui.kit.frame.KitAdd
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.kit.frame.KitPreview
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.KitWindow
import com.ivy.ui.kit.frame.LocalKitNow
import com.ivy.ui.kit.frame.LocalKitPreview
import com.ivy.ui.kit.frame.rememberKitWindowState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.ContinuationInterceptor
import kotlin.math.roundToInt

/** What a picture of the spec is made on. The name of the picture ends with [suffix]. Sizes in dp. */
enum class KitFrame(
    val suffix: String, val width: Int, val height: Int, val fontScale: Float = 1f, val isDark: Boolean = false,
) {
    L("l", 412, 892),
    D("d", 412, 892, isDark = true),
    K("k", 360, 780, fontScale = 1.3f),
    T("t", 800, 1280),
}

/**
 * What a picture shows open. A sheet or a popup needs nothing here: compose it after the screen, or give the screen the state with it.
 * [held] = title of the row whose HoldMenu is open, or the description of the BarIcon that shows its name.
 */
data class KitOpen(
    val scroll: Int = 0,
    val held: String? = null,
    val toast: KitToast? = null,
    val isMenu: Boolean = false,
    val swipe: KitAdd? = null,
    val hidesAmounts: Boolean = false,
    val hidesIncome: Boolean = false,
)

/** Dock and add button of a tab, or of a page below one ([dock] AddOnly). Templates are there, like in the pictures. */
fun floatingOn(tab: KitTab, dock: KitDock = KitDock.Tabs): KitFloating = KitFloating(dock, tab, hasTemplates = true)

/**
 * Snapshots with the size, the pixels, the insets, the clock and the language of the pictures in `gambar/`.
 * Not a subclass of PaparazziScreenshotTest: its rule draws system bars and shrinks every image to 1000 px.
 */
open class KitShot {
    private val zone: TimeZone = TimeZone.getDefault()

    // The rule below reads the locale before any @Before runs
    init {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
    }

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = device(KitFrame.L.width, KitFrame.L.height, fontScale = 1f, isDark = false),
        showSystemUi = false,
        maxPercentDifference = 0.005,
        useDeviceResolution = true,
    )

    /**
     * A test between two classes of pictures leaves work on the dispatcher of Compose that nothing ever runs. Then the
     * insets of the bars never reach the page.
     */
    @Before
    fun runLeftWork() {
        val left = AndroidUiDispatcher::class.java.getDeclaredField("dispatchCallback")
        left.isAccessible = true
        (left.get(AndroidUiDispatcher.Main[ContinuationInterceptor]) as Runnable).run()
    }

    @After
    fun restore() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(zone)
    }

    /**
     * [picture] is the name in `gambar/` without the suffix: `beranda` on [KitFrame.L] is laid next to `beranda-l.webp`. A picture
     * without one (`l-usap`) is found as well. [content] is drawn in the window of the app: [floating] gives dock and add button,
     * null leaves the window out (parts of the kit). [open] is what stands open without a parameter of the screen.
     * The other sizes only for a picture that has them in its query (`h=1500`, `k=1.6`, `nav=3` = 48), [language] "en" only for `lembar-jam-12`.
     */
    protected fun shot(
        picture: String,
        frame: KitFrame,
        floating: KitFloating? = KitFloating(KitDock.None, tab = null),
        open: KitOpen = KitOpen(),
        width: Int = frame.width,
        height: Int = frame.height,
        fontScale: Float = frame.fontScale,
        navigationBar: Int = GestureBar,
        language: String = "in",
        content: @Composable () -> Unit,
    ) {
        paparazzi.unsafeUpdateConfig(deviceConfig = device(width, height, fontScale, frame.isDark, language))
        if (language != "in") Locale.setDefault(Locale.forLanguageTag(language))
        val screen = ComposeView(paparazzi.context).apply {
            setContent {
                // Shows what moves in at the start in its final state. Outside of the theme, which reads it for Kit.calm
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    // 2.0 screens and Kit get the same dark. Dark is always #000.
                    IvyMaterial3Theme(dark = frame.isDark, isTrueBlack = frame.isDark) {
                        CompositionLocalProvider(
                            LocalTimeProvider provides KitClock,
                            LocalTimeConverter provides StandardTimeConverter(KitClock),
                            LocalKitNow provides { KitFixture.Now },
                            LocalKitPreview provides KitPreview(open.scroll, open.held),
                        ) {
                            if (floating == null) content() else Window(floating, open, content)
                        }
                    }
                }
            }
        }
        val phone = FakeBars(paparazzi.context, navigationBar).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            addView(screen, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        paparazzi.snapshot(view = phone, name = "$picture-${frame.suffix}")
    }

    @Composable
    private fun Window(floating: KitFloating, open: KitOpen, content: @Composable () -> Unit): Unit = KitWindow(
        floating = floating,
        state = rememberKitWindowState(isMenuOpen = open.isMenu, swipe = open.swipe, toast = open.toast),
        hideAmounts = open.hidesAmounts,
        hideIncome = open.hidesIncome,
        page = content,
    )

    private fun device(
        width: Int,
        height: Int,
        fontScale: Float,
        isDark: Boolean,
        language: String = "in",
    ): DeviceConfig {
        val isTablet = minOf(width, height) >= TabletWidth
        return DeviceConfig.PIXEL_6_PRO.copy(
            screenWidth = width.px, screenHeight = height.px, xdpi = Dpi, ydpi = Dpi, density = Density.create(Dpi),
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
            ratio = if (isTablet) ScreenRatio.NOTLONG else ScreenRatio.LONG,
            size = if (isTablet) ScreenSize.LARGE else ScreenSize.NORMAL,
            nightMode = if (isDark) NightMode.NIGHT else NightMode.NOTNIGHT,
            fontScale = fontScale, softButtons = false, locale = language, // the folder is values-in
        )
    }

    /** Passes on the bars of the mockup, whatever the window says. Nothing is drawn in them. */
    @SuppressLint("ViewConstructor", "NewApi")
    private class FakeBars(context: Context, navigationBar: Int) : FrameLayout(context) {
        private val bars: WindowInsets = WindowInsets.Builder()
            .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, StatusBar.px, 0, 0))
            .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, navigationBar.px))
            .setVisible(WindowInsets.Type.statusBars(), true)
            .setVisible(WindowInsets.Type.navigationBars(), true)
            .build()

        override fun dispatchApplyWindowInsets(insets: WindowInsets): WindowInsets {
            super.dispatchApplyWindowInsets(bars)
            return insets
        }

        // The window may have nothing to pass on
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.dispatchApplyWindowInsets(bars)
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    private companion object {
        const val Dpi = 240 // 1.5 px for a dp, like the pictures
        const val PixelsPerDp = 1.5f
        const val StatusBar = 44
        const val GestureBar = 18
        const val TabletWidth = 600
        val Int.px: Int get() = (this * PixelsPerDp).roundToInt()
    }
}
