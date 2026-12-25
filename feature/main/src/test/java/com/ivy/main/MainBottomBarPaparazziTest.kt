package com.ivy.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.MainTab
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class MainBottomBarPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    @Test
    fun home() = dock(MainTab.HOME)

    @Test
    fun analysis() = dock(MainTab.ANALYSIS)

    @Test
    fun more() = dock(MainTab.MORE)

    @Test
    fun `open menu`() = dock(MainTab.HOME, menuExpanded = true)

    @Test
    fun `open menu with templates`() =
        dock(MainTab.HOME, menuExpanded = true, hasTemplates = true)

    @Test
    fun `narrow screen with large font`() =
        dock(MainTab.ANALYSIS, width = 360.dp, fontScale = 1.3f)

    @Test
    fun `only the add button`() = dock(MainTab.HOME, floating = Floating.AddButton())

    @Test
    fun `nothing floats`() = dock(MainTab.HOME, floating = Floating.Nothing)

    private fun dock(
        tab: MainTab,
        floating: Floating = Floating.Tabs,
        menuExpanded: Boolean = false,
        hasTemplates: Boolean = false,
        width: Dp = Dp.Unspecified,
        fontScale: Float = 1f,
    ) = snapshot(theme) {
        IvyWalletPreview(theme = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Box(Modifier.width(width).fillMaxSize()) {
                    val backdrop = rememberBackdrop()
                    val addMenu = remember { AddMenuState().apply { expanded = menuExpanded } }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .backdropSource(backdrop)
                            .behindAddMenu(addMenu)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(ContentRows) {
                            Text(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(8.dp),
                                text = "Content $it",
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    BottomBar(
                        floating = floating,
                        tab = tab,
                        backdrop = backdrop,
                        addMenu = addMenu,
                        // Must not be seen while the menu is closed
                        menuPrepared = true,
                        selectTab = {},
                        addActions = AddActions({}, {}, {}, {}, {}.takeIf { hasTemplates })
                    )
                }
            }
        }
    }
}

private const val ContentRows = 16
