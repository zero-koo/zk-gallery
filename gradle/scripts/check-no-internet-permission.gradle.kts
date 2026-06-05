// gradle/scripts/check-no-internet-permission.gradle.kts
//
// Applied via `apply(from = ...)` in app/build.gradle.kts. Registers a check task
// per variant that fails the build if the merged manifest contains INTERNET.

import org.gradle.api.tasks.TaskAction
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.PathSensitive

abstract class CheckNoInternetPermissionTask : DefaultTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val mergedManifest: RegularFileProperty

    @TaskAction
    fun check() {
        val xml = mergedManifest.get().asFile.readText()
        // Look for the INTERNET permission declaration explicitly — must be a top-level
        // <uses-permission> with the exact name. Substring match is intentional and
        // sufficient here because the merger output is normalized.
        val internetPattern = Regex(
            """<uses-permission[^>]*android:name\s*=\s*"android\.permission\.INTERNET"[^>]*/?>""",
        )
        check(!internetPattern.containsMatchIn(xml)) {
            "Merged manifest contains INTERNET permission. This violates zk-gallery's " +
                "no-network privacy guarantee. File: ${mergedManifest.get().asFile.path}"
        }
        logger.lifecycle("✓ ${mergedManifest.get().asFile.parentFile.name}: no INTERNET permission")
    }
}

// Wire one task per variant. AGP's variant API gives us the merged-manifest path per variant.
plugins.withId("com.android.application") {
    val androidComponents = extensions.getByType(
        com.android.build.api.variant.ApplicationAndroidComponentsExtension::class.java,
    )
    androidComponents.onVariants { variant ->
        val taskName = "check${variant.name.replaceFirstChar { it.uppercaseChar() }}NoInternetPermission"
        val task = tasks.register(taskName, CheckNoInternetPermissionTask::class.java) {
            mergedManifest.set(
                variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.MERGED_MANIFEST),
            )
        }
        // Run as part of `check` (the standard Gradle verification lifecycle task).
        tasks.named("check").configure { dependsOn(task) }
    }
}
