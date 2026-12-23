package com.ivy.domain.features

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IvyFeatures @Inject constructor() : Features {

    override val sortCategoriesAscending = BoolFeature(
        key = "sort_categories_ascending",
        group = FeatureGroup.Category,
        defaultValue = false
    )

    override val compactAccountsMode = BoolFeature(
        key = "compact_account_ui",
        group = FeatureGroup.Account,
        defaultValue = false
    )

    override val compactCategoriesMode = BoolFeature(
        key = "compact_category_ui",
        group = FeatureGroup.Category,
        defaultValue = false
    )

    override val showTitleSuggestions = BoolFeature(
        key = "show_title_suggestions",
        group = FeatureGroup.Other,
        defaultValue = true
    )

    override val showCategorySearchBar = BoolFeature(
        key = "search_categories",
        group = FeatureGroup.Category,
        defaultValue = true
    )

    override val hideTotalBalance = BoolFeature(
        key = "hide_total_balance",
        group = FeatureGroup.Account,
        defaultValue = false
    )

    override val showDecimalNumber = BoolFeature(
        key = "show_decimal_number",
        group = FeatureGroup.Other,
        defaultValue = true
    )

    override val standardKeypadLayout = BoolFeature(
        key = "enable_standard_keypad_layout",
        group = FeatureGroup.Other,
        defaultValue = true
    )

    override val showAccountColorsInTransactions = BoolFeature(
        key = "show_account_color",
        group = FeatureGroup.Other,
        defaultValue = false
    )

    override val hideZeroDecimalsOfIdr = BoolFeature(
        key = "hide_zero_decimals_of_idr",
        group = FeatureGroup.Other,
        defaultValue = false
    )

    override val allFeatures: List<BoolFeature>
        get() = listOf(
            sortCategoriesAscending,
            compactAccountsMode,
            compactCategoriesMode,
            showTitleSuggestions,
            showCategorySearchBar,
            hideTotalBalance,
            standardKeypadLayout,
            showAccountColorsInTransactions,
            hideZeroDecimalsOfIdr
            /* will be uncommented when this functionality
             * will be available across the application in up-coming PRs
            showDecimalNumber
             */
        )
}
