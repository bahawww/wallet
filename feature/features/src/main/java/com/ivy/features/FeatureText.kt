package com.ivy.features

import androidx.annotation.StringRes
import com.ivy.ui.R

data class FeatureText(
    @StringRes val name: Int,
    @StringRes val description: Int,
)

/** What a feature is called, by its preference key. */
internal val featureTexts: Map<String, FeatureText> = mapOf(
    "sort_categories_ascending" to FeatureText(
        R.string.feature_sort_categories,
        R.string.feature_sort_categories_description
    ),
    "compact_account_ui" to FeatureText(
        R.string.feature_compact_accounts,
        R.string.feature_compact_accounts_description
    ),
    "compact_category_ui" to FeatureText(
        R.string.feature_compact_categories,
        R.string.feature_compact_categories_description
    ),
    "show_title_suggestions" to FeatureText(
        R.string.feature_title_suggestions,
        R.string.feature_title_suggestions_description
    ),
    "search_categories" to FeatureText(
        R.string.feature_category_search,
        R.string.feature_category_search_description
    ),
    "hide_total_balance" to FeatureText(
        R.string.feature_hide_total_balance,
        R.string.feature_hide_total_balance_description
    ),
    "show_decimal_number" to FeatureText(
        R.string.feature_decimals,
        R.string.feature_decimals_description
    ),
    "enable_standard_keypad_layout" to FeatureText(
        R.string.feature_keypad,
        R.string.feature_keypad_description
    ),
    "show_account_color" to FeatureText(
        R.string.feature_account_colors,
        R.string.feature_account_colors_description
    ),
    "hide_zero_decimals_of_idr" to FeatureText(
        R.string.feature_hide_idr_decimals,
        R.string.feature_hide_idr_decimals_description
    ),
)
