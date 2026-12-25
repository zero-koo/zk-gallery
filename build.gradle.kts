import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.Lint
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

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

// 모든 모듈의 모든 소스 폴더에서 경고를 오류로 본다. 빌드 스크립트의 경고는 gradle.properties 가 맡는다.
allprojects {
    tasks.withType<KotlinCompilationTask<*>>().configureEach { compilerOptions.allWarningsAsErrors = true }
    plugins.withId("com.android.application") { configure<ApplicationExtension> { lint.beStrict() } }
    plugins.withId("com.android.lint") { configure<Lint> { beStrict() } }
}

// 이 셋은 lint.xml 에 적으면 Gradle 의 기본값에 덮인다. 끄는 규칙은 lint.xml 에 있다.
fun Lint.beStrict() {
    checkAllWarnings = true
    warningsAsErrors = true
    checkTestSources = true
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
