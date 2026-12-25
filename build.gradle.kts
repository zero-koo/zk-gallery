// Plugins applied per-module; declare them here so version catalog resolves.
plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.android.lint.plugin) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.licensee) apply false
}

val ktlint =
    configurations.create("ktlint") {
        attributes {
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
            attribute(TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE, objects.named(TargetJvmEnvironment.STANDARD_JVM))
        }
    }

dependencies { ktlint(libs.ktlint.cli) }

// ktlint-gradle 플러그인은 나중에 더한 소스 폴더(app/src/tuning)를 알리지 않고 빠뜨린다. 그래서 레포의 파일을 이름으로 찾아 본다.
fun registerKtlint(
    name: String,
    about: String,
    vararg options: String,
) = tasks.register<JavaExec>(name) {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = about
    classpath = ktlint
    mainClass = "io.github.ktlint.core.Main"
    args(*options, "--relative", "**/*.kt", "**/*.kts", "!**/build/**")
}

val ktlintFormat = registerKtlint("ktlintFormat", "모든 .kt 와 .kts 의 모양을 고친다", "--format")
val ktlintCheck = registerKtlint("ktlintCheck", "모든 .kt 와 .kts 의 모양을 본다")

ktlintCheck { mustRunAfter(ktlintFormat) }
tasks.check { dependsOn(ktlintCheck) }
