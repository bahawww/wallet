package com.ivy.ui.kit

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ivy.ui.R
import com.ivy.ui.logo.R as LogoR

/** On = tint with Kit.colors.on. WhiteInDark = own color in light, white in dark. */
enum class KitLogoTint { Original, WhiteInDark, On }

/** [part] = side of the logo as a part of the tile side (fit inside a square). */
data class KitLogo(
    @DrawableRes val res: Int,
    val tint: KitLogoTint,
    val part: Float,
    @DrawableRes val darkRes: Int? = null,
)

private val ByStart = listOf(
    "netflix" to KitLogo(R.drawable.kit_brand_netflix, KitLogoTint.Original, 0.58f),
    "spotify" to KitLogo(R.drawable.kit_brand_spotify, KitLogoTint.Original, 0.58f),
    "youtube" to KitLogo(R.drawable.kit_brand_youtube, KitLogoTint.Original, 0.58f),
    "youtube music" to KitLogo(R.drawable.kit_brand_youtube_music, KitLogoTint.Original, 0.58f),
    "icloud" to KitLogo(R.drawable.kit_brand_icloud, KitLogoTint.Original, 0.58f),
    "apple" to KitLogo(R.drawable.kit_brand_apple, KitLogoTint.WhiteInDark, 0.58f),
    "apple music" to KitLogo(R.drawable.kit_brand_apple_music, KitLogoTint.Original, 0.58f),
    "apple tv" to KitLogo(R.drawable.kit_brand_apple_tv, KitLogoTint.WhiteInDark, 0.58f),
    "hostinger" to KitLogo(R.drawable.kit_brand_hostinger, KitLogoTint.Original, 0.58f),
    "cloudflare" to KitLogo(R.drawable.kit_brand_cloudflare, KitLogoTint.Original, 0.58f),
    "namecheap" to KitLogo(R.drawable.kit_brand_namecheap, KitLogoTint.Original, 0.58f),
    "godaddy" to KitLogo(R.drawable.kit_brand_godaddy, KitLogoTint.Original, 0.58f),
    "claude" to KitLogo(R.drawable.kit_brand_claude, KitLogoTint.Original, 0.58f),
    "figma" to KitLogo(R.drawable.kit_brand_figma, KitLogoTint.Original, 0.58f),
    "github" to KitLogo(R.drawable.kit_brand_github, KitLogoTint.WhiteInDark, 0.58f),
    "notion" to KitLogo(R.drawable.kit_brand_notion, KitLogoTint.WhiteInDark, 0.58f),
    "google drive" to KitLogo(R.drawable.kit_brand_google_drive, KitLogoTint.Original, 0.58f),
    "google" to KitLogo(R.drawable.kit_brand_google, KitLogoTint.Original, 0.58f),
    "dropbox" to KitLogo(R.drawable.kit_brand_dropbox, KitLogoTint.Original, 0.58f),
    "duolingo" to KitLogo(R.drawable.kit_brand_duolingo, KitLogoTint.Original, 0.58f),
    "cursor" to KitLogo(R.drawable.kit_brand_cursor, KitLogoTint.WhiteInDark, 0.58f),
    "perplexity" to KitLogo(R.drawable.kit_brand_perplexity, KitLogoTint.Original, 0.58f),
    "playstation" to KitLogo(R.drawable.kit_brand_playstation, KitLogoTint.Original, 0.58f),
    "steam" to KitLogo(R.drawable.kit_brand_steam, KitLogoTint.WhiteInDark, 0.58f),
    "strava" to KitLogo(R.drawable.kit_brand_strava, KitLogoTint.Original, 0.58f),
    "zoom" to KitLogo(R.drawable.kit_brand_zoom, KitLogoTint.Original, 0.58f),
    "1password" to KitLogo(R.drawable.kit_brand_n1password, KitLogoTint.Original, 0.58f),
    "hbo max" to KitLogo(R.drawable.kit_brand_hbo_max, KitLogoTint.WhiteInDark, 0.58f),
    "crunchyroll" to KitLogo(R.drawable.kit_brand_crunchyroll, KitLogoTint.Original, 0.58f),
    "linear" to KitLogo(R.drawable.kit_brand_linear, KitLogoTint.Original, 0.58f),
    "vercel" to KitLogo(R.drawable.kit_brand_vercel, KitLogoTint.WhiteInDark, 0.58f),
    "digitalocean" to KitLogo(R.drawable.kit_brand_digitalocean, KitLogoTint.Original, 0.58f),
    "nordvpn" to KitLogo(R.drawable.kit_brand_nordvpn, KitLogoTint.Original, 0.58f),
    "medium" to KitLogo(R.drawable.kit_brand_medium, KitLogoTint.WhiteInDark, 0.58f),
    "patreon" to KitLogo(R.drawable.kit_brand_patreon, KitLogoTint.WhiteInDark, 0.58f),
    "twitch" to KitLogo(R.drawable.kit_brand_twitch, KitLogoTint.Original, 0.58f),
    "canva" to KitLogo(R.drawable.kit_brand_canva, KitLogoTint.Original, 0.58f),
    "chatgpt" to KitLogo(R.drawable.kit_brand_chatgpt, KitLogoTint.WhiteInDark, 0.58f),
    "openai" to KitLogo(R.drawable.kit_brand_chatgpt, KitLogoTint.WhiteInDark, 0.58f),
    "disney+" to KitLogo(LogoR.drawable.kit_nc_disney, KitLogoTint.Original, 0.78f, LogoR.drawable.kit_nc_disney_dark),
    "disney plus" to KitLogo(LogoR.drawable.kit_nc_disney, KitLogoTint.Original, 0.78f, LogoR.drawable.kit_nc_disney_dark),
    "prime video" to KitLogo(LogoR.drawable.kit_nc_prime_video, KitLogoTint.Original, 0.78f, LogoR.drawable.kit_nc_prime_video_dark),
).sortedByDescending { it.first.length }

private val ByName = mapOf(
    "Iuran RT" to KitLogo(R.drawable.kit_svc_rumah, KitLogoTint.On, 0.55f),
    "IndiHome" to KitLogo(R.drawable.kit_cat_wifi_high, KitLogoTint.On, 0.55f),
    "Listrik PLN" to KitLogo(R.drawable.kit_cat_lightning, KitLogoTint.On, 0.55f),
    "Telkomsel" to KitLogo(R.drawable.kit_cat_device_mobile, KitLogoTint.On, 0.55f),
    "Hosting" to KitLogo(R.drawable.kit_cat_hard_drives, KitLogoTint.On, 0.55f),
    "Domain" to KitLogo(R.drawable.kit_svc_domain, KitLogoTint.On, 0.55f),
    "Gym" to KitLogo(R.drawable.kit_cat_barbell, KitLogoTint.On, 0.55f),
    "BPJS" to KitLogo(R.drawable.kit_cat_heartbeat, KitLogoTint.On, 0.55f),
    "Motor" to KitLogo(R.drawable.kit_cat_moped, KitLogoTint.On, 0.55f),
    "Mobil" to KitLogo(R.drawable.kit_cat_car, KitLogoTint.On, 0.55f),
    "Air" to KitLogo(R.drawable.kit_cat_drop, KitLogoTint.On, 0.55f),
    "Sekolah" to KitLogo(R.drawable.kit_cat_graduation_cap, KitLogoTint.On, 0.55f),
)

private val ByWord = listOf(
    Regex("""listrik|\bpln\b""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_lightning, KitLogoTint.On, 0.55f),
    Regex("""pulsa|kuota|telkomsel|indosat|smartfren|\bxl\b""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_device_mobile, KitLogoTint.On, 0.55f),
    Regex("""wi-?fi|internet|indihome|biznet""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_wifi_high, KitLogoTint.On, 0.55f),
    Regex("""bpjs|asuransi""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_heartbeat, KitLogoTint.On, 0.55f),
    Regex("""motor""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_moped, KitLogoTint.On, 0.55f),
    Regex("""mobil""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_car, KitLogoTint.On, 0.55f),
    Regex("""\bpdam\b|\bair\b""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_drop, KitLogoTint.On, 0.55f),
    Regex("""\b(les|kursus|spp|sekolah|kuliah|ukt)\b""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_graduation_cap, KitLogoTint.On, 0.55f),
    Regex("""\b(kos|kost|kontrakan|kpr|iuran)\b""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_svc_rumah, KitLogoTint.On, 0.55f),
    Regex("""\b(gym|fitness)\b""", RegexOption.IGNORE_CASE) to KitLogo(R.drawable.kit_cat_barbell, KitLogoTint.On, 0.55f),
)

/** Logo of a subscription. Null: icon of its category. */
fun kitLogoOf(name: String): KitLogo? {
    val s = name.trim().lowercase()
    return ByStart.firstOrNull { it.first == s }?.second
        ?: ByStart.firstOrNull { s.startsWith(it.first + " ") }?.second
        ?: ByName[name.trim()]
        ?: ByWord.firstOrNull { it.first.containsMatchIn(name) }?.second
}

/**
 * A bank, an e-wallet or cash: gives the card its color, always with white ink.
 * [logo] is one color (tint): [height] dp at font scale 1, width = height * [ratio].
 */
data class KitBank(
    val name: String,
    val card: Color,
    @DrawableRes val logo: Int? = null,
    val height: Float = 0f,
    val ratio: Float = 1f,
) {
    /** True: the logo stands in the place of the icon and the name. False ("BCA 2", Tunai): the own icon of the account and its name. */
    fun showsLogo(account: String): Boolean {
        if (logo == null) return false
        val trimmed = account.trim()
        return trimmed.equals(name, ignoreCase = true) ||
            name == BluName && trimmed.equals(BluAlias, ignoreCase = true)
    }
}

private const val BluName = "blu by BCA"
private const val BluAlias = "Blu"

val KitBanks: List<KitBank> = listOf(
    KitBank("BCA", Color(0xFF0060AF), LogoR.drawable.kit_bank_bca, 20.6f, 3.077f),
    KitBank("Mandiri", Color(0xFF003A70), LogoR.drawable.kit_bank_mandiri, 21.5f, 3.2f),
    KitBank("BRI", Color(0xFF0857C3), LogoR.drawable.kit_bank_bri, 23.2f, 1.951f),
    KitBank("BNI", Color(0xFFF15A23), LogoR.drawable.kit_bank_bni, 18.1f, 3.333f),
    KitBank("BSI", Color(0xFF00A39D), LogoR.drawable.kit_bank_bsi, 20.6f, 1.633f),
    KitBank("Jago", Color(0xFFD97000), LogoR.drawable.kit_bank_jago, 18.9f, 3.077f),
    KitBank("SeaBank", Color(0xFFEA5F00), LogoR.drawable.kit_bank_seabank, 18.9f, 3.077f),
    KitBank("Jenius", Color(0xFF00A4DE), LogoR.drawable.kit_bank_jenius, 17.2f, 4.444f),
    KitBank(BluName, Color(0xFF0F9CA3), LogoR.drawable.kit_bank_blu, 22.4f, 2.222f),
    KitBank("GoPay", Color(0xFF00AED6), LogoR.drawable.kit_bank_gopay, 17.2f, 4.444f),
    KitBank("OVO", Color(0xFF5726D7), LogoR.drawable.kit_bank_ovo, 15.5f, 3.077f),
    KitBank("DANA", Color(0xFF008CEB), LogoR.drawable.kit_bank_dana, 18.1f, 3.478f),
    KitBank("ShopeePay", Color(0xFFE8451E), LogoR.drawable.kit_bank_shopeepay, 23.2f, 2.222f),
    KitBank("Tunai", Color(0xFFDE8C00)),
)

private val CopyNumber = Regex(" \\d+$")

/** The brand that gives the color: "BCA 2" is still BCA, "Cash" is Tunai, "Blu" is blu by BCA. */
fun kitBankOf(name: String): KitBank? {
    val s = name.trim().replace(CopyNumber, "").let {
        when {
            it.equals("Cash", ignoreCase = true) -> "Tunai"
            it.equals(BluAlias, ignoreCase = true) -> BluName
            else -> it
        }
    }
    return KitBanks.firstOrNull { it.name.equals(s, ignoreCase = true) }
}

/** [tile] = behind the white or black icon in lists; differs from [card] where white would be hard to read. */
data class KitCardColor(val card: Color, val tile: Color = card, val brand: Boolean = false)

/** The eight colors that a person can pick for an account, in the order of the screen. */
val KitCardColors: List<KitCardColor> = listOf(
    KitCardColor(Color(0xFFC93039)), KitCardColor(Color(0xFFF0C44F), Color(0xFFC08A12)), KitCardColor(Color(0xFF1B7F42)),
    KitCardColor(Color(0xFF0B7C88)), KitCardColor(Color(0xFF2457D6)), KitCardColor(Color(0xFF6350E0)),
    KitCardColor(Color(0xFFDCDDE2), Color(0xFF8B8D97)), KitCardColor(Color(0xFF2B2B30)),
)

/** Color of an account from its name and the saved value (`color.value` of 2.0). A picked color wins, then the brand, then the old color. */
fun kitCardColor(name: String, saved: Int): KitCardColor {
    KitCardColors.firstOrNull { it.card.toArgb() == saved }?.let { return it }
    kitBankOf(name)?.let { return KitCardColor(it.card, brand = true) }
    return KitCardColors[oldColor(saved shr 16 and 255, saved shr 8 and 255, saved and 255)]
}

private fun oldColor(r: Int, g: Int, b: Int): Int {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = (max - min).toFloat()
    if (d / 255 < .1f) return if ((max + min) / 510f > .5f) 6 else 7
    val hue = when (max) {
        r -> 60 * ((g - b) / d) + if (g < b) 360 else 0
        g -> 60 * ((b - r) / d) + 120
        else -> 60 * ((r - g) / d) + 240
    }
    return when {
        hue < 18 || hue >= 315 -> 0
        hue <= 70 -> 1
        hue < 162 -> 2
        hue < 196 -> 3
        hue < 240 -> 4
        else -> 5
    }
}
