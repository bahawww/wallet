package com.ivy.features

import androidx.annotation.StringRes
import com.ivy.domain.features.BoolFeature
import com.ivy.domain.features.Features
import com.ivy.ui.R

/** The groups of the page, in its order (setting.md). */
enum class FeatureSection(@StringRes val title: Int) {
    Account(R.string.k3_common_accounts),
    Category(R.string.k3_common_categories),
    Input(R.string.k3_features_input),
    Math(R.string.k3_common_math),
}

/** The switches of the page, in its order. [feature] null = [CountTransfers], which lives in SharedPrefs. */
enum class FeatureSwitch(
    val section: FeatureSection,
    @StringRes val label: Int,
    val feature: (Features.() -> BoolFeature)?,
) {
    CompactAccounts(FeatureSection.Account, R.string.k3_features_account_compact, { compactAccountsMode }),
    AccountColors(FeatureSection.Account, R.string.k3_features_account_color, { showAccountColorsInTransactions }),
    CompactCategories(FeatureSection.Category, R.string.k3_features_category_compact, { compactCategoriesMode }),
    CategorySearch(FeatureSection.Category, R.string.k3_features_category_search, { showCategorySearchBar }),
    NameSuggestions(FeatureSection.Input, R.string.k3_features_name_suggestions, { showTitleSuggestions }),
    PhoneKeypad(FeatureSection.Input, R.string.k3_features_phone_keypad, { standardKeypadLayout }),
    CountTransfers(FeatureSection.Math, R.string.k3_features_transfers_count, null),
}
