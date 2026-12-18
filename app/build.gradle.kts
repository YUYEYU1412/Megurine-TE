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

android {
    namespace = "moe.megurine.music"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "moe.megurine.music"
        minSdk = 33
        targetSdk = 37
        versionCode = (findProperty("appVersionCode") as String?)?.toInt() ?: 71
        versionName = (findProperty("appVersionName") as String?) ?: "2.5.1"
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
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
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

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

    implementation(libs.reorderable)

    implementation(libs.focus.api)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    compileOnly(project(":hidden-api"))

    debugImplementation(libs.androidx.compose.ui.tooling)
}
