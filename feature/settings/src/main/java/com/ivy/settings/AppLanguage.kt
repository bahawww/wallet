package com.ivy.settings

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ivy.ui.R
import java.util.Locale

/** [ownName] is never translated. */
internal enum class AppLanguage(val tag: String, @StringRes val label: Int, val ownName: String) {
    Indonesian("id", R.string.k3_language_id, "Bahasa Indonesia"),
    English("en", R.string.k3_language_en, "English"),
    Arabic("ar", R.string.k3_language_ar, "العربية"),
    Bulgarian("bg", R.string.k3_language_bg, "Български"),
    ChineseSimplified("zh-CN", R.string.k3_language_zh_cn, "简体中文"),
    ChineseTraditional("zh-TW", R.string.k3_language_zh_tw, "繁體中文"),
    Galician("gl", R.string.k3_language_gl, "Galego"),
    Hindi("hi", R.string.k3_language_hi, "हिन्दी"),
    Italian("it", R.string.k3_language_it, "Italiano"),
    German("de", R.string.k3_language_de, "Deutsch"),
    Kannada("kn", R.string.k3_language_kn, "ಕನ್ನಡ"),
    Mongolian("mn", R.string.k3_language_mn, "Монгол"),
    Polish("pl", R.string.k3_language_pl, "Polski"),
    Portuguese("pt-BR", R.string.k3_language_pt_br, "Português"),
    Russian("ru", R.string.k3_language_ru, "Русский"),
    Spanish("es", R.string.k3_language_es, "Español"),
    Vietnamese("vi", R.string.k3_language_vi, "Tiếng Việt");

    companion object {
        private val TraditionalRegions = setOf("TW", "HK")

        /** The one in use, or null for a language that is not in the list. */
        fun of(locale: Locale): AppLanguage? {
            val code = when (val language = locale.language) {
                // Java still gives the old code
                "in" -> "id"
                "zh" -> if (locale.script == "Hant" || locale.country in TraditionalRegions) "zh-TW" else "zh-CN"
                "pt" -> "pt-BR"
                else -> language
            }
            return entries.firstOrNull { it.tag == code }
        }
    }

    fun apply() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }
}
