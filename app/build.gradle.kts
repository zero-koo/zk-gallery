import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import com.android.build.api.variant.HostTestBuilder
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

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

/**
 * 테스트가 쓰는 안드로이드 30, 33, 34, 36. Robolectric 에 맡기면 테스트가 도는 중에 Maven Central 에서 직접 내려받다가 429 로 실패한다.
 * 뒤의 `-i7` 은 Robolectric 의 버전에 딸린 것이다. 모두 625MB 라 폴더로 복사하지 않고 Gradle 캐시의 자리를 적어 준다.
 */
val robolectricAndroid =
    listOf(
        "11-robolectric-6757853-i7",
        "13-robolectric-9030017-i7",
        "14-robolectric-10818077-i7",
        "16-robolectric-13921718-i7",
    ).map { "org.robolectric:android-all-instrumented:$it" }

abstract class RobolectricAndroidTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    abstract val jars: ConfigurableFileCollection

    @get:OutputFile
    abstract val list: RegularFileProperty

    @TaskAction
    fun write() =
        list.get().asFile.writeText(
            jars.files.joinToString("\n") { jar ->
                val version = jar.name.removePrefix("android-all-instrumented-").removeSuffix(".jar")
                "org.robolectric\\:android-all-instrumented\\:$version=${jar.invariantSeparatorsPath}"
            },
        )
}

// 한 묶음에 넣으면 버전이 하나로 합쳐진다.
val listRobolectricAndroid =
    tasks.register<RobolectricAndroidTask>("listRobolectricAndroid") {
        robolectricAndroid.forEach { jars.from(configurations.detachedConfiguration(dependencies.create(it))) }
        list.set(layout.buildDirectory.file("robolectric/android.properties"))
    }

/**
 * mockk 는 처음 쓰일 때 이 JVM 에 SIGQUIT 을 보내 에이전트를 붙인다. 맥에서는 Robolectric 의 SQLite 로 수천 줄을 읽은 JVM 이
 * 그 신호를 받지 못해 10초 뒤에 실패한다. 켤 때 실으면 신호를 쓰지 않는다.
 */
class TestJvmFiles(
    @get:Classpath val mockkAgent: FileCollection,
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) val robolectricAndroid: Provider<RegularFile>,
) : CommandLineArgumentProvider {
    override fun asArguments() =
        listOf(
            "-javaagent:${mockkAgent.singleFile}",
            "-Drobolectric-deps.properties=${robolectricAndroid.get().asFile}",
        )
}

val mockkAgent =
    configurations.detachedConfiguration(
        dependencies.create(
            libs.byte.buddy.agent
                .get(),
        ),
    )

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
        // 성능을 재는 앱. 줄인 릴리스와 같고 추적만 할 수 있다. 이름이 달라 쓰던 앱의 앨범과 즐겨찾기를 건드리지 않는다.
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".benchmark"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // 안드로이드 13 부터 있는 「앱별 언어」의 목록을 values-* 폴더에서 만든다. values 의 언어는 res/resources.properties 에 있다.
    androidResources {
        generateLocaleConfig = true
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
        // 유리의 세기를 움직여 보는 화면. 다듬는 디버그와 속도를 재는 앱에만 있고 릴리스에는 없다.
        listOf("debug", "benchmark").forEach { name ->
            getByName(name) {
                kotlin.srcDir("src/tuning/kotlin")
                res.srcDir("src/tuning/res")
            }
        }
    }

    room {
        schemaDirectory("$projectDir/schemas")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
        unitTests.all {
            // GC 뒤에도 Robolectric 과 화면 시험이 400MB 쯤을 쓴다. 처음 값인 512MB 로는 큰 그림을 여럿 그리는 시험이 가끔 모자란다.
            it.maxHeapSize = "1g"
            it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            it.systemProperties["roborazzi.test.record"] =
                (project.findProperty("roborazzi.test.record") ?: "false").toString()
            it.jvmArgumentProviders += TestJvmFiles(mockkAgent, listRobolectricAndroid.flatMap(RobolectricAndroidTask::list))
        }
        animationsDisabled = true
    }
}

// 앱 안의 오픈소스 라이선스 화면이 읽는 목록을 실제 의존성의 POM 에서 만든다.
// 새 라이선스를 허락하려면 그 전문도 res/raw 에 넣고 화면에 보인다.
licensee {
    allow("Apache-2.0")
    // 구글 지도와 거기 딸린 구글 플레이 서비스. 품고 있는 오픈소스의 전문은 assets/licenses/google-play-services.txt 에 있다.
    allowUrl("https://developer.android.com/studio/terms.html")
    // 광고 SDK 가 받는 checker-qual 과 cronet. 전문은 assets/licenses 에 있다.
    allow("MIT")
    allowUrl("https://chromium.googlesource.com/chromium/src/+/refs/heads/main/LICENSE")
    bundleAndroidAsset = true
}

dependencies {
    lintChecks(project(":app:lint"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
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
    implementation(libs.play.services.maps)
    implementation(libs.ads.mobile.sdk)
    implementation(libs.play.billing)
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

// 다른 변형의 단위 테스트는 디버그와 소스가 같고, Compose 테스트용 액티비티가 없어 화면 테스트가 돌지 않는다.
androidComponents {
    beforeVariants {
        it.hostTests.getValue(HostTestBuilder.UNIT_TEST_TYPE).enable = it.buildType == "debug"
    }
}

// 코루틴 테스트의 디스패처와 시간 함수는 아직 실험으로 표시되어 있다. 테스트에서만 허락한다.
tasks.withType<KotlinCompile>().matching { it.name.contains("Test") }.configureEach {
    compilerOptions.optIn.add("kotlinx.coroutines.ExperimentalCoroutinesApi")
}

tasks.named("check").configure { dependsOn("verifyRoborazziDebug") }

// 테스트의 린트는 본 소스를 받지 않는다. 그러면 린트는 이 폴더 전체를 소스로 보고 build 안의 코드까지 읽는다.
// 읽는 동안 다른 변형의 KSP 가 그 파일을 지우면 실패하므로, 코드를 만드는 작업이 모두 끝난 뒤에 돌린다.
val writesCode = Regex("ksp.*Kotlin|hiltAggregateDeps.*|hiltJavaCompile.*|generate.*BuildConfig")
tasks.matching { it.name.startsWith("lintAnalyze") && it.name.endsWith("Test") }.configureEach {
    mustRunAfter(tasks.matching { it.name.matches(writesCode) })
}

// ── 권한은 허락한 것뿐이다 (docs/adr/0002, 0024, 0034) ──
// 라이브러리가 권한을 하나 더 끌어오거나 우리가 하나를 빠뜨리면 빌드에서 멈춘다.

abstract class CheckPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val allowed: SetProperty<String>

    @TaskAction
    fun check() {
        val xml = mergedManifest.get().asFile.readText()
        val declared =
            Regex("""<uses-permission[^>]*?android:name\s*=\s*"([^"]+)"""").findAll(xml).map { it.groupValues[1] }.toSet()
        val extra = declared - allowed.get()
        val missing = allowed.get() - declared
        check(extra.isEmpty() && missing.isEmpty()) {
            "합친 매니페스트의 권한이 허락한 것과 다르다. 더 있는 것: $extra, 없는 것: $missing. 까닭은 docs/adr/0002, 0024, 0034 를 본다."
        }
    }
}

val allowedPermissions =
    listOf(
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.ACCESS_MEDIA_LOCATION",
        // 구글 지도의 그림과 광고를 받는다.
        "android.permission.INTERNET",
        // 「광고 없애기」를 산다. 구글 플레이의 결제 라이브러리가 더한다.
        "com.android.vending.BILLING",
        // 구글 지도와 광고 SDK, WorkManager 가 더한다.
        "android.permission.ACCESS_NETWORK_STATE",
        // WorkManager 가 쓴다. RECEIVE_BOOT_COMPLETED 는 광고 SDK 가 지워서 앱의 매니페스트에 적는다.
        "android.permission.WAKE_LOCK",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.FOREGROUND_SERVICE",
    )

// 구글 지도의 키. 레포 밖의 파일에서 읽고, 파일이 없으면 비워 둔다. 그때 지도 화면은 안내를 보인다.
// provider 로 넘겨야 설정 캐시에 값이 남지 않는다.
val mapsApiKey: Provider<String> =
    providers
        .fileContents(
            layout.projectDirectory.file(
                providers.systemProperty("user.home").map { "$it/.config/zk-gallery/maps-api-key" },
            ),
        ).asText
        .map { it.trim() }
        .orElse("")

// 광고의 번호. 첫 줄은 앱, 둘째 줄은 배너다. 번호가 없는 앱에는 광고도 「광고 없애기」도 없다.
// 진짜는 레포 밖의 파일에서 읽어 릴리스에만 넣는다. 다른 앱은 -Pads=test 를 줄 때만 구글이 공개한 시험용 번호를 쓴다.
// 개발하다 진짜 광고를 부르면 계정이 막힐 수 있고, 릴리스에 시험 광고가 들어가면 그대로 깔릴 수 있어 서로 섞지 않는다.
val noAds = listOf("", "")
val testAdsIfAsked: Provider<List<String>> =
    providers
        .gradleProperty("ads")
        .map {
            check(it == "test") { "-Pads 에는 test 만 줄 수 있다. 진짜 광고는 번호 파일이 있는 릴리스에만 나온다." }
            listOf("ca-app-pub-3940256099942544~3347511713", "ca-app-pub-3940256099942544/6300978111")
        }.orElse(noAds)
val realAds: Provider<List<String>> =
    providers
        .fileContents(
            layout.projectDirectory.file(
                providers.systemProperty("user.home").map { "$it/.config/zk-gallery/admob-ids" },
            ),
        ).asText
        .map { text ->
            text.trim().lines().map(String::trim).also {
                check(it.size == 2 && it[0].matches(Regex("""ca-app-pub-\d+~\d+""")) && it[1].matches(Regex("""ca-app-pub-\d+/\d+"""))) {
                    "~/.config/zk-gallery/admob-ids 의 첫 줄에는 앱 ID, 둘째 줄에는 배너의 광고 단위 ID 가 있어야 한다."
                }
                check("3940256099942544" !in text) {
                    "~/.config/zk-gallery/admob-ids 에 구글의 시험용 번호가 있다. 릴리스에는 진짜 번호만 넣는다."
                }
            }
        }

// ── 번호 파일이 없는 릴리스에는 광고가 없다 (docs/adr/0034) ──
// 단위 테스트는 디버그에서만 돌아 릴리스에 들어가는 값을 보지 못한다.

abstract class CheckReleaseAdsTask : DefaultTask() {
    @get:Input
    abstract val hasIds: Property<Boolean>

    @get:Input
    abstract val buildConfig: MapProperty<String, String>

    @TaskAction
    fun check() {
        val built = buildConfig.get()
        check(built.getValue("HAS_ADS") == "${hasIds.get()}") { "릴리스의 광고는 번호 파일이 있을 때만 켜져야 한다. 까닭은 docs/adr/0034 를 본다." }
        check(built.values.none { "3940256099942544" in it }) { "릴리스에 구글의 시험 광고가 들어 있다. 까닭은 docs/adr/0034 를 본다." }
    }
}

extensions.getByType<ApplicationAndroidComponentsExtension>().onVariants { variant ->
    val ads = if (variant.name == "release") realAds.orElse(noAds) else testAdsIfAsked
    listOf("ADS_APP_ID", "ADS_BANNER_ID").forEachIndexed { line, name ->
        variant.buildConfigFields?.put(name, ads.map { BuildConfigField("String", "\"${it[line]}\"", null) })
    }
    variant.buildConfigFields?.put("HAS_ADS", ads.map { BuildConfigField("boolean", "${it[0].isNotEmpty()}", null) })
    variant.manifestPlaceholders.put("mapsApiKey", mapsApiKey)
    val task =
        tasks.register<CheckPermissionsTask>("check${variant.name.replaceFirstChar { it.uppercaseChar() }}Permissions") {
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            allowed.set(
                variant.applicationId.map { id ->
                    // androidx.core 가 앱 이름으로 만든다. 앱 안에서만 쓰는 수신기를 다른 앱에게서 지킨다.
                    val own = setOf("$id.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
                    // LeakCanary 가 디버그 앱에만 더한다.
                    val debug = if (variant.name == "debug") setOf("android.permission.POST_NOTIFICATIONS") else emptySet()
                    allowedPermissions + own + debug
                },
            )
        }
    // Run as part of `check` (the standard Gradle verification lifecycle task).
    tasks.named("check").configure { dependsOn(task) }
    if (variant.name == "release") {
        val adsTask =
            tasks.register<CheckReleaseAdsTask>("checkReleaseAds") {
                hasIds.set(realAds.map { true }.orElse(false))
                variant.buildConfigFields?.let { fields -> buildConfig.set(fields.map { all -> all.mapValues { "${it.value.value}" } }) }
            }
        // 릴리스를 만들 때마다 돌아, 잘못 켜진 릴리스는 만들어지지 않는다.
        tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(adsTask) }
    }
}
