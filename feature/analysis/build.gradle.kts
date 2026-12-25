plugins {
    id("ivy.feature")
}

android {
    namespace = "com.ivy.analysis"
}

dependencies {
    implementation(projects.feature.piechart)
    implementation(projects.feature.reports)
    implementation(projects.feature.trends)
    implementation(projects.shared.base)
    implementation(projects.shared.data.core)
    implementation(projects.shared.domain)
    implementation(projects.shared.ui.core)
    implementation(projects.shared.ui.navigation)
    implementation(projects.temp.legacyCode)
    implementation(projects.temp.oldDesign)

    testImplementation(projects.shared.ui.testing)
}
