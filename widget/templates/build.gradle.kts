plugins {
    id("ivy.widget")
}

android {
    namespace = "com.ivy.widget.templates"
}

dependencies {
    implementation(projects.shared.base)
    implementation(projects.shared.data.core)
    implementation(projects.shared.domain)
    implementation(projects.shared.ui.core)

    implementation(projects.temp.legacyCode)
    implementation(projects.widget.balance)
    implementation(projects.widget.sharedBase)

    implementation(libs.androidx.core.remoteviews)
}
