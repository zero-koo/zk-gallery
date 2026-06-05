plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.android.lint.plugin)
}

dependencies {
    compileOnly(libs.android.lint.api)
    compileOnly(libs.android.lint.checks)
    testImplementation(libs.android.lint.tests)
    testImplementation(libs.android.lint.api)
    testImplementation(libs.junit)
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
