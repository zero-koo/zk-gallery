import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.Lint
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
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
    alias(libs.plugins.detekt) apply false
}

// 모든 모듈의 모든 소스 폴더에서 경고를 오류로 본다. 빌드 스크립트의 경고는 gradle.properties 가 맡는다.
allprojects {
    tasks.withType<KotlinCompilationTask<*>>().configureEach { compilerOptions.allWarningsAsErrors = true }
    plugins.withId("com.android.application") { configure<ApplicationExtension> { lint.beStrict() } }
    plugins.withId("com.android.lint") { configure<Lint> { beStrict() } }
}

// detekt 는 두 번 본다. 플러그인은 빌드 변형의 소스 폴더만 알아서, 아무 변형에도 없는 폴더와 빌드 스크립트를 말없이 빠뜨린다.
// 그래서 detekt 작업은 폴더를 가리지 않고 모든 파일을 보고, 타입을 알아야 하는 규칙은 변형마다 있는 작업이 본다.
allprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")
    configure<DetektExtension> {
        source.setFrom(fileTree(projectDir) { include("*.kts", "src/**/*.kt") })
        config.setFrom(rootProject.file("detekt.yml"))
        buildUponDefaultConfig = true
    }
    dependencies { "detektPlugins"(rootProject.libs.compose.rules.detekt) }
    // 앱의 디버그 변형이 릴리스와 벤치마크의 소스를 모두 품는다.
    val typed = setOf("detektMain", "detektTest", "detektDebug", "detektDebugUnitTest", "detektDebugAndroidTest")
    // dependsOn 으로 이으면 한쪽이 실패할 때 다른 쪽의 위반이 보이지 않는다.
    tasks.named("detekt") {
        finalizedBy(tasks.withType<Detekt>().matching { it.name in typed || it.path == ":benchmark:detektBenchmark" })
    }
}

// 기기를 고르지 않으면 AGP 는 연결된 모든 기기에서 돌리고, 끝나면 그 기기의 앱과 앱 데이터를 지운다.
val deviceSerial = providers.environmentVariable("ANDROID_SERIAL")
subprojects {
    tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }.configureEach {
        val serial = deviceSerial
        doFirst {
            check(serial.isPresent) { "기기 테스트를 돌릴 기기를 ANDROID_SERIAL 로 고른다. 예: ANDROID_SERIAL=emulator-5554" }
        }
    }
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
