package com.ivy.settings.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.legacy.rootScreen
import com.ivy.navigation.AttributionsScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

private const val AppName = "Wallet"
private const val License = "GPL-3.0"
private const val Repository = "bahawww/wallet"

private val RowMinHeight = 56.dp
private val HeadTop = 34.dp
private val HeadBottom = 40.dp
private val IconSize = 84.dp
private val IconShape = RoundedCornerShape(percent = 28)
private val IconEdge = .5.dp
private val NameTop = 22.dp
private val VersionTop = 6.dp
private val IconShadow = css(10, 22, -8, Color(0xFF141418), .18f) // kit-ok: icon shadow of the spec

@Composable
fun AboutScreenImpl() {
    val nav = navigation()
    val rootScreen = rootScreen()
    val uriHandler = LocalUriHandler.current
    val overlay = LocalKitOverlay.current
    val noBrowser = stringResource(R.string.k3_about_no_browser)
    AboutUi(
        version = "${rootScreen.buildVersionName} (${rootScreen.buildVersionCode})",
        onBack = { nav.back() },
        onLicenses = { nav.navigateTo(AttributionsScreen) },
        onSource = {
            try {
                uriHandler.openUri("https://github.com/$Repository")
            } catch (_: IllegalArgumentException) {
                overlay.show(KitToast(noBrowser, isError = true))
            }
        },
    )
}

@Composable
internal fun AboutUi(
    version: String,
    onBack: () -> Unit,
    onLicenses: () -> Unit,
    onSource: () -> Unit,
) {
    KitPage(bar = { KitBar(title = stringResource(R.string.k3_common_about), onBack = onBack) }) {
        item(key = "app") { Head(version) }
        item(key = "license") {
            AboutRow(stringResource(R.string.k3_common_licenses), License, onLicenses)
        }
        item(key = "source") {
            AboutRow(stringResource(R.string.k3_about_source), Repository, onSource)
        }
    }
}

@Composable
private fun Head(version: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = HeadTop, bottom = HeadBottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.kit_app_icon),
            contentDescription = null,
            modifier = Modifier
                .size(IconSize)
                .dropShadow(IconShape, IconShadow) // kit-ok: icon shadow of the spec
                .clip(IconShape)
                .border(IconEdge, Kit.colors.edge, IconShape),
        )
        Spacer(Modifier.height(NameTop))
        BasicText(AppName, style = Kit.type.title.copy(color = Kit.colors.on))
        Spacer(Modifier.height(VersionTop))
        BasicText(version, style = Kit.type.label.copy(color = Kit.colors.on2))
    }
}

@Composable
private fun AboutRow(title: String, value: String, onClick: () -> Unit) {
    KitRow(
        title = title,
        value = value,
        minHeight = RowMinHeight,
        isValueQuiet = true,
        onClick = onClick,
    )
}
