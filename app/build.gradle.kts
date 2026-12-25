import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.licensee)
}


android {
    namespace = "com.zerokoo.gallery"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zerokoo.gallery"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("main").kotlin.srcDir("src/main/kotlin")
        getByName("test").kotlin.srcDir("src/test/kotlin")
        getByName("androidTest").kotlin.srcDir("src/androidTest/kotlin")
    }

    room {
        schemaDirectory("$projectDir/schemas")
    }


    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
        @Suppress("UnstableApiUsage")
        unitTests.all {
            it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            it.systemProperties["roborazzi.test.record"] =
                (project.findProperty("roborazzi.test.record") ?: "false").toString()
        }
        animationsDisabled = true
    }
}

// 앱 안의 오픈소스 라이선스 화면이 읽는 목록을 실제 의존성의 POM 에서 만든다.
// 새 라이선스를 허락하려면 그 전문도 res/raw 에 넣고 화면에 보인다.
licensee {
    allow("Apache-2.0")
    bundleAndroidAsset = true
}

dependencies {
    lintChecks(project(":app:lint"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.navigation.suite)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime.ktx)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    androidTestImplementation(libs.work.testing)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.leakcanary.android)
    // Compose 테스트가 띄우는 액티비티의 선언이다. 앱의 매니페스트에 합쳐져야 해서 testImplementation 으로는 찾지 못한다.
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotest.property)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.room.testing)
    testImplementation(libs.work.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.androidx.test.rules)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotest.assertions.core)
    androidTestImplementation(libs.room.testing)
}

// 릴리스 단위 테스트는 디버그와 소스가 같고, Compose 테스트용 액티비티가 없어 화면 테스트가 돌지 않는다.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enableUnitTest = false }
}

tasks.named("check").configure { dependsOn("verifyRoborazziDebug") }

// 기기를 고르지 않으면 AGP 는 연결된 모든 기기에서 돌리고, 끝나면 그 기기의 앱과 앱 데이터를 지운다.
val deviceSerial = providers.environmentVariable("ANDROID_SERIAL")
tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }.configureEach {
    val serial = deviceSerial
    doFirst {
        check(serial.isPresent) { "기기 테스트를 돌릴 기기를 ANDROID_SERIAL 로 고른다. 예: ANDROID_SERIAL=emulator-5554" }
    }
}

// Manifest integrity check: fail build if INTERNET permission appears in any merged manifest.
// This code is embedded directly in the build file (rather than in the gradle/scripts file)
// because AGP's variant API classes are not available in the classpath when external scripts
// are compiled.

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
@Suppress("UnstableApiUsage")
extensions.getByType<ApplicationAndroidComponentsExtension>().onVariants { variant ->
    val taskName = "check${variant.name.replaceFirstChar { it.uppercaseChar() }}NoInternetPermission"
    val task = tasks.register(taskName, CheckNoInternetPermissionTask::class.java) {
        mergedManifest.set(
            variant.artifacts.get(SingleArtifact.MERGED_MANIFEST),
        )
    }
    // Run as part of `check` (the standard Gradle verification lifecycle task).
    tasks.named("check").configure { dependsOn(task) }
}
