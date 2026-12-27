import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.DetektCreateBaselineTask
import io.gitlab.arturbosch.detekt.extensions.DetektExtension

plugins {
    id("io.gitlab.arturbosch.detekt")
}

configure<DetektExtension> {
    source.setFrom(projectDir)
    config.setFrom("$rootDir/config/detekt/config.yml")
    baseline = file("$rootDir/config/detekt/baseline.yml")
}

tasks.register<Detekt>("detektFormat") {
    autoCorrect = true
}

tasks.withType<Detekt> {
    // Disable task caching
    outputs.upToDateWhen { false }

    val filesToCheck: List<String>? = System.getProperty("detekt.filesToCheck")
        ?.split(",")
        ?.filter { it.isNotBlank() }
    setSource(filesToCheck ?: projectDir)

    reports {
        html.required.set(true)
        sarif.required.set(false)
        md.required.set(false)
        xml.required.set(false)
        txt.required.set(false)
    }

    include("**/*.kt", "**/*.kts")
    exclude("**/resources/**", "**/build/**", "docs/**")
    // Drawings and tables that come from the design as they are
    exclude("**/ui/kit/benda/**", "**/ui/kit/KitIcons.kt", "**/ui/kit/KitLogos.kt")

    parallel = true

    buildUponDefaultConfig = true

    allRules = true

    // Target version of the generated JVM bytecode. It is used for type resolution.
    jvmTarget = catalog.version("jvm-target")
}

// The same files and rules as the `detekt` task
tasks.withType<DetektCreateBaselineTask> {
    include("**/*.kt", "**/*.kts")
    exclude("**/resources/**", "**/build/**", "docs/**")
    buildUponDefaultConfig.set(true)
    allRules.set(true)
}

dependencies {
    detektPlugins(libs.detekt.ruleset.compiler)
    detektPlugins(libs.detekt.ruleset.ktlint)
    detektPlugins(libs.detekt.ruleset.compose)
    detektPlugins(libs.detekt.ruleset.ivy.explicit)
}
