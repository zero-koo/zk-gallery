plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.zerokoo.gallery.measure"
    compileSdk = 36
    targetProjectPath = ":app"
    // 앱의 프로세스 밖에서 돌아야 앱을 껐다 켜며 잴 수 있다.
    experimentalProperties["android.experimental.self-instrumenting"] = true

    defaultConfig {
        minSdk = 30
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets {
        getByName("main").kotlin.srcDir("src/main/kotlin")
    }
}

androidComponents {
    beforeVariants { it.enable = it.buildType == "benchmark" }
}

dependencies {
    implementation(libs.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.uiautomator)
}

// 사진을 만들고 잴 차례를 정하는 것은 measure.sh 다. 이대로 돌리면 사진이 없는 앱을 잰다.
tasks.matching { it.name.startsWith("connected") }.configureEach { enabled = false }

// 이 모듈에는 테스트도 린트도 없어 check 가 컴파일도 하지 않는다. 컴파일러의 경고를 여기서 잡는다.
tasks.named("check").configure { dependsOn("compileBenchmarkKotlin") }
