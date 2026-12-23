import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingProperty(name: String): String? =
    (findProperty(name) as String?) ?: System.getenv(name) ?: localProperties.getProperty(name)

val releaseStoreFile = rootProject.file(signingProperty("megurine.storeFile") ?: "signing/megurine-release.jks")
val releaseStorePassword = signingProperty("megurine.storePassword")
val releaseKeyAlias = signingProperty("megurine.keyAlias")
val releaseKeyPassword = signingProperty("megurine.keyPassword")
val hasReleaseSigning = releaseStoreFile.isFile &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

// 诊断构建：-Pdiag=true 时另起包名、开启 Compose 重组追踪、关闭混淆，
// 便于抓取设置页返回等操作的重组 trace；不改变正式版配置。
val isDiagBuild = (findProperty("diag") as String?) == "true"

android {
    namespace = "moe.megurine.music"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = if (isDiagBuild) "moe.megurine.music.diag" else "moe.megurine.music.te"
        minSdk = 33
        targetSdk = 37
        versionCode = (findProperty("appVersionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("appVersionName") as String?) ?: "1.0.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    androidResources {
        localeFilters += listOf("zh-rCN")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = false
                enableV4Signing = false
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // 诊断版关闭混淆/压缩，保留 Composable 函数名便于分析 trace。
            isMinifyEnabled = !isDiagBuild
            isShrinkResources = !isDiagBuild
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    packaging {
        //  dex 压缩：AGP 9 默认 STORE 不压缩；启用 legacy 后 deflate 压缩，
        //  安装包更小（约省 2MB），适合 GitHub 直接分发。仅影响下载体积，不影响功能。
        dex {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/NOTICE.md"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"

            excludes += "META-INF/**/LICENSE"
            excludes += "META-INF/**/LICENSE.txt"
            excludes += "META-INF/**/NOTICE"
            excludes += "META-INF/**/NOTICE.txt"

            excludes += "**/*.kotlin_builtins"

            excludes += "DebugProbesKt.bin"

            excludes += "META-INF/**/*.version"
            excludes += "META-INF/*.version"
            excludes += "META-INF/com/android/build/gradle/**"
            excludes += "META-INF/version-control-info.textproto"
            excludes += "kotlin-tooling-metadata.json"

            excludes += "META-INF/services/d8"
            excludes += "META-INF/services/t80"

            excludes += "okhttp3/internal/publicsuffix/**"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)

            allWarningsAsErrors.set(true)
            suppressWarnings.set(false)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = false
        aidl = true
    }
}

composeCompiler {
    stabilityConfigurationFiles.set(listOf(project.layout.projectDirectory.file("compose-stability.conf")))
    // 诊断版开启重组追踪标记，atrace 里能看到每个 Composable 的重组段。
    includeTraceMarkers.set(isDiagBuild)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    // 诊断版：Compose 重组追踪标记需要 runtime-tracing 才能写入 atrace。
    if (isDiagBuild) {
        implementation("androidx.compose.runtime:runtime-tracing")
    }

    implementation(libs.androidx.activity.compose)

    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.foundation:foundation-layout:1.13.0")
    implementation("androidx.compose.animation:animation:1.13.0")
    implementation("androidx.compose.animation:animation-core:1.13.0")
    implementation("androidx.compose.ui:ui:1.13.0")
    implementation("androidx.compose.ui:ui-graphics:1.13.0")
    implementation("androidx.compose.ui:ui-text:1.13.0")
    implementation("androidx.compose.ui:ui-unit:1.13.0")
    implementation("androidx.compose.ui:ui-geometry:1.13.0")
    implementation("androidx.compose.ui:ui-util:1.13.0")

    implementation(libs.androidx.core.ktx)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)

    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.miuix.ui)
    implementation(libs.miuix.material)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.squircle)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.nav)

    implementation(libs.navigationevent.compose)

    implementation("androidx.media3:media3-exoplayer:1.11.0")

    implementation("androidx.media3:media3-session:1.11.0")

    implementation("androidx.media3:media3-datasource:1.11.0")

    implementation("androidx.media3:media3-database:1.11.0")

    implementation("androidx.documentfile:documentfile:1.0.1")

    implementation(libs.okhttp3)
    implementation("net.jthink:jaudiotagger:3.0.1")

    implementation(libs.kuromoji.ipadic)

    implementation(libs.reorderable)

    implementation(libs.focus.api)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    compileOnly(project(":hidden-api"))

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
