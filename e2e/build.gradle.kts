plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.zerokoo.gallery.e2e"
    compileSdk = 36
    targetProjectPath = ":app"
    // 앱의 프로세스 밖에서 돌아야 테스트마다 앱의 자료와 권한을 지울 수 있다. 앱 안에서는 허용한 권한을 되돌리면 테스트도 죽는다.
    experimentalProperties["android.experimental.self-instrumenting"] = true

    defaultConfig {
        minSdk = 30
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets {
        // 시험 사진을 넣고 지우는 도구는 앱의 기기 테스트와 함께 쓴다.
        getByName("main").kotlin.srcDirs("src/main/kotlin", "../app/src/androidTest/kotlin/com/zerokoo/gallery/support")
    }

    testOptions {
        // 자리를 바꾸는 동안에는 사라지는 화면이 위에 남아, 새 화면을 눌러도 그쪽이 받는다.
        animationsDisabled = true
    }
}

androidComponents {
    beforeVariants { it.enable = it.buildType == "debug" }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.uiautomator)
    // 함께 쓰는 support 가 쓴다.
    implementation(libs.kotest.assertions.core)
}

// 이 모듈에는 다른 테스트도 린트도 없어 check 가 컴파일도 하지 않는다. 컴파일러의 경고를 여기서 잡는다.
tasks.named("check").configure { dependsOn("compileDebugKotlin") }

// 둘 다 같은 이름의 앱을 깔고 지운다.
tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach { mustRunAfter(":app:connectedDebugAndroidTest") }
