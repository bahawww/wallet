plugins {
    id("ivy.feature")
}

android {
    namespace = "com.ivy.main"
}

dependencies {
    implementation(projects.feature.analysis)
    implementation(projects.feature.home)
    implementation(projects.feature.settings)
    implementation(projects.shared.base)
    implementation(projects.shared.data.core)
    implementation(projects.shared.domain)
    implementation(projects.shared.ui.core)
    implementation(projects.shared.ui.navigation)
    implementation(projects.temp.legacyCode)
    implementation(projects.temp.oldDesign)

    testImplementation(projects.feature.accounts)
    testImplementation(projects.feature.attributions)
    testImplementation(projects.feature.budgets)
    testImplementation(projects.feature.categories)
    testImplementation(projects.feature.disclaimer)
    testImplementation(projects.feature.editTransaction)
    testImplementation(projects.feature.exchangeRates)
    testImplementation(projects.feature.features)
    testImplementation(projects.feature.importData)
    testImplementation(projects.feature.loans)
    testImplementation(projects.feature.onboarding)
    testImplementation(projects.feature.piechart)
    testImplementation(projects.feature.plannedPayments)
    testImplementation(projects.feature.reports)
    testImplementation(projects.feature.savingsGoals)
    testImplementation(projects.feature.search)
    testImplementation(projects.feature.templates)
    testImplementation(projects.feature.transactions)
    testImplementation(projects.feature.trends)
    testImplementation(projects.shared.ui.testing)
}
