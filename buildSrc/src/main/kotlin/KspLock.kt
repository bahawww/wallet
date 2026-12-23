import org.gradle.api.Project
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.kotlin.dsl.registerIfAbsent

abstract class KspLock : BuildService<BuildServiceParameters.None>

/**
 * Hilt 2.61's processor deadlocks in static initialization (XTypeName <-> XClassName)
 * when parallel KSP tasks share a Gradle daemon, so only one KSP task may run at a time.
 */
fun Project.runKspTasksOneAtATime() {
    val lock = gradle.sharedServices.registerIfAbsent("kspLock", KspLock::class) {
        maxParallelUsages.set(1)
    }
    tasks.matching { it.name.startsWith("ksp") }.configureEach { usesService(lock) }
}
