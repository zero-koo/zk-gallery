plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.android.lint.plugin)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(libs.konsist)
    testImplementation(libs.junit)
    testImplementation(libs.kotest.assertions.core)
}

// Konsist 는 소스를 파일로 읽는다. 입력으로 알리지 않으면 앱 코드가 바뀌어도 UP-TO-DATE 로 건너뛴다.
tasks.test {
    inputs
        .files(rootProject.fileTree("app/src/main/kotlin"), rootProject.fileTree("app/src/test/kotlin"))
        .withPropertyName("appSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
