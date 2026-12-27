plugins {
    id("ivy.feature")
}

android {
    namespace = "com.ivy.disclaimer"
}

dependencies {
    implementation(projects.shared.data.core)
    implementation(projects.shared.ui.core)
    implementation(projects.shared.ui.navigation)
    implementation(projects.temp.legacyCode)

    testImplementation(projects.shared.ui.testing)
}
