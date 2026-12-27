@file:Suppress("MagicNumber", "NoImplicitFunctionReturnType", "ArgumentListWrapping")

package com.ivy.ui.testing.kit.benda

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitBanks
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.benda.AccountCard
import com.ivy.ui.kit.benda.AccountStack
import com.ivy.ui.kit.benda.CardKind
import com.ivy.ui.kit.benda.CardStat
import com.ivy.ui.kit.benda.CoinDent
import com.ivy.ui.kit.benda.CoinStack
import com.ivy.ui.kit.benda.PocketText
import com.ivy.ui.kit.benda.ThemeMinis
import com.ivy.ui.kit.benda.WalletIconBlack
import com.ivy.ui.kit.benda.WalletObject
import com.ivy.ui.kit.benda.coinCount
import com.ivy.ui.kit.benda.coinUnit
import com.ivy.ui.kit.benda.rememberCardMetrics
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.kitLogoOf
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** Pictures of the wallet, the account cards, the coins and the small objects: `gambar/benda-*`, `aset-logo`. */
@RunWith(TestParameterInjector::class)
class BendaDompetShot(@param:TestParameter("L", "D") private val frame: KitFrame) : KitShot() {

    @Test
    fun dompet() = shot("uji-benda-dompet", frame, floating = null, height = 360) { Wallet() }

    @Test
    fun dompetKecil() = shot(
        "uji-benda-dompet-360", frame, floating = null, width = 360, height = 330, fontScale = 1.3f
    ) { Wallet(window = 780.dp) }

    /** Android 14 scales 16 sp only 1.75 times at font 2x, so this wallet is lower than the 514 of the mockup. */
    @Test
    fun dompetSusun() = shot("uji-benda-dompet-susun", frame, floating = null, height = 570, fontScale = 2f) {
        Wallet()
    }

    @Test
    fun dompetKosong() = shot("uji-benda-dompet-kosong", frame, floating = null, height = 250) {
        BendaPage {
            val m = rememberCardMetrics(412.dp, 892.dp)
            WalletObject(
                cards = emptyList(), left = null, right = null, m = m, dark = Kit.colors.isDark, font = Kit.type.font,
                onCard = null, addLabel = "Akun", addIcon = painterResource(R.drawable.kit_plus),
            )
        }
    }

    /** The wallet of `beranda-kosong`: no balance yet, the slot "Akun" behind Tunai, one pocket text. */
    @Test
    fun dompetPertama() = shot("uji-benda-dompet-pertama", frame, floating = null, height = 280) {
        BendaPage {
            WalletObject(
                cards = listOf(face("Tunai", null, 0xFFDE8C00)),
                left = null,
                right = PocketText("Pemasukan", "0"),
                m = rememberCardMetrics(412.dp, 892.dp),
                dark = Kit.colors.isDark,
                font = Kit.type.font,
                onCard = {},
                addLabel = "Akun",
                addIcon = painterResource(R.drawable.kit_plus),
            )
        }
    }

    /** dropShadow and innerShadow of KitShape: the objects bake their own shadows, pages and dock use these. */
    @Test
    fun bayangan() = shot("uji-benda-bayangan", frame, floating = null, height = 520) {
        BendaPage(gap = 40.dp) {
            val s = Kit.shadow
            listOf(s.card, s.lift, s.soft, s.menu, s.popup).forEach { shadow ->
                Box(
                    Modifier.fillMaxWidth().height(56.dp).kitDrops(shadow, KitRadius.Row)
                        .background(Kit.colors.bg, KitRadius.Row).kitInners(shadow, KitRadius.Row),
                )
            }
        }
    }

    @Composable
    private fun Wallet(window: Dp = 892.dp) = BendaPage {
        val m = rememberCardMetrics(Kit.window.size.width, window)
        WalletObject(
            cards = mockupFaces(),
            left = PocketText("Pengeluaran", "4.260.000"),
            right = PocketText("Sisa budget", "490.000"),
            m = m,
            dark = Kit.colors.isDark,
            font = Kit.type.font,
            onCard = {},
        )
    }

    @Test
    fun akun() = shot("uji-benda-akun", frame, floating = null, height = 420) {
        BendaPage {
            val m = rememberCardMetrics(412.dp, 892.dp)
            AccountStack(mockupFaces(), m, Kit.colors.isDark, Kit.type.font, onCard = {})
        }
    }

    @Test
    fun akunHalaman() = shot("uji-benda-akun-halaman", frame, floating = null, height = 410) {
        BendaPage {
            val m = rememberCardMetrics(412.dp, 892.dp)
            val bca = face("BCA", null, 0xFF0060AF)
            AccountCard(
                bca, m, CardKind.Page, Kit.colors.isDark, Kit.type.font,
                stats = listOf(
                    CardStat("Masuk", "10.000.000", "Masuk 10.000.000, buka Insight") {},
                    CardStat("Keluar", "5.398.500", "Keluar 5.398.500, buka Insight") {},
                ),
            )
            // ConfirmPopup turns it by -4 degrees
            AccountCard(
                face("BCA", null, 0xFF0060AF), m, CardKind.Popup, Kit.colors.isDark, Kit.type.font,
                Modifier.align(Alignment.CenterHorizontally).size(168.dp, 104.dp).rotate(-4f),
            )
        }
    }

    @Test
    fun merek() = shot("uji-benda-merek", frame, floating = null, width = 504, height = 720) {
        BendaPage(gap = 8.dp, side = 8.dp) {
            val m = rememberCardMetrics(412.dp, 892.dp)
            KitBanks.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { bank ->
                        AccountCard(
                            face(bank.name, "8.465.500", 0), m, CardKind.Front, Kit.colors.isDark, Kit.type.font,
                            Modifier.width(240.dp).height(80.dp),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun layanan() = shot("uji-benda-layanan", frame, floating = null, height = 560) {
        BendaPage(gap = 8.dp) {
            Services.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { Service(it) }
                }
            }
        }
    }

    @Composable
    private fun Service(name: String) = Box(
        Modifier.size(46.dp).background(Kit.colors.tb, RoundedCornerShape(12.dp)),
        Alignment.Center,
    ) {
        val logo = checkNotNull(kitLogoOf(name)) { "no logo for $name" }
        val dark = Kit.colors.isDark
        val res = logo.darkRes?.takeIf { dark } ?: logo.res
        val tint = when {
            logo.tint == KitLogoTint.On -> Kit.colors.on
            logo.tint == KitLogoTint.WhiteInDark && dark -> Kit.colors.on
            else -> null
        }
        Image(
            painterResource(res), name, Modifier.size(46.dp * logo.part),
            colorFilter = tint?.let { ColorFilter.tint(it) },
        )
    }

    @Test
    fun koin() = shot("uji-benda-koin", frame, floating = null, height = 230) {
        BendaPage { Coins() }
    }

    @Test
    fun koinJatuh() = shot("uji-benda-koin-jatuh", frame, floating = null, height = 850) {
        BendaPage(gap = 8.dp) {
            listOf(60f, 140f, 220f, 320f).forEach { ms -> Coins(ms) }
        }
    }

    @Test
    fun koinKosong() = shot("uji-benda-koin-kosong", frame, floating = null, height = 90) {
        BendaPage {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                repeat(5) { CoinDent(Kit.colors.isDark) }
            }
        }
    }

    @Composable
    private fun Coins(ms: Float? = null) {
        val spent = listOf("makan", "belanja", "tagihan", "transport", "hiburan")
            .map { KitFixture.spent(KitFixture.dec(1), KitFixture.Today, it).toDouble() }
            .sortedDescending()
        val unit = coinUnit(spent.first())
        Row(Modifier.fillMaxWidth()) {
            spent.forEachIndexed { index, value ->
                Box(Modifier.weight(1f), Alignment.TopCenter) {
                    if (ms == null) {
                        CoinStack(coinCount(value, unit), index, Kit.colors.isDark, Modifier.width(64.dp))
                    } else {
                        CoinStack(coinCount(value, unit), index, Kit.colors.isDark, Modifier.width(64.dp)) { ms }
                    }
                }
            }
        }
    }

    @Test
    fun dompetHitam() = shot("uji-benda-dompet-hitam", frame, floating = null, height = 160) {
        BendaPage {
            Box(Modifier.fillMaxWidth(), Alignment.Center) { WalletIconBlack(Kit.colors.isDark) }
        }
    }

    /** The frame only: the pictures inside come with Setting. */
    @Test
    fun tema() = shot("uji-benda-tema", frame, floating = null, height = 420) {
        BendaPage {
            ThemeMinis(Kit.colors.isDark, "Terang", "Gelap", Kit.type.font, Kit.type.k, onPick = {}) {
                Box(Modifier.fillMaxSize().background(Kit.colors.bg))
            }
        }
    }

    private companion object {
        val Services = listOf(
            "Netflix", "Spotify", "YouTube", "YouTube Music", "iCloud", "Apple", "Apple Music",
            "Apple TV", "Hostinger", "Cloudflare", "Namecheap", "GoDaddy", "Claude", "Figma",
            "GitHub", "Notion", "Google Drive", "Google", "Dropbox", "Duolingo", "Cursor",
            "Perplexity", "PlayStation", "Steam", "Strava", "Zoom", "1Password", "HBO Max",
            "Crunchyroll", "Linear", "Vercel", "DigitalOcean", "NordVPN", "Medium", "Patreon",
            "Twitch", "Canva", "ChatGPT", "Disney+", "Prime Video", "Iuran RT", "IndiHome",
            "Listrik PLN", "Telkomsel", "Hosting", "Domain", "Gym", "BPJS", "Motor", "Mobil",
            "Air", "Sekolah",
        )
    }
}
