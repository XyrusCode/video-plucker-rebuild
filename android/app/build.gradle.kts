import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** `version.txt` at the repository root is bumped by release-please; `-PversionName` overrides it. */
val appVersionName = (project.findProperty("versionName") as String?)
    ?: rootProject.file("../version.txt").takeIf { it.exists() }?.readText()?.trim()
    ?: "dev"

/** 1.2.3 -> 1002003 (up to 999 minor and patch versions), always higher than the release before. */
val appVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
    ?: appVersionName.split(".").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }
        ?.let { (major, minor, patch) -> major * 1_000_000 + minor * 1_000 + patch }
        ?.coerceAtLeast(1)
    ?: 1

/**
 * Release signing from `OCM_KEYSTORE_*` environment variables (CI) or a gitignored
 * `android/keystore.properties` (storeFile, storePassword, keyAlias, keyPassword).
 * Without either, release builds fall back to the debug key and are only for local testing.
 */
val releaseSigning: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    val values = mapOf(
        "storeFile" to (System.getenv("OCM_KEYSTORE_FILE") ?: props.getProperty("storeFile")),
        "storePassword" to (System.getenv("OCM_KEYSTORE_PASSWORD") ?: props.getProperty("storePassword")),
        "keyAlias" to (System.getenv("OCM_KEY_ALIAS") ?: props.getProperty("keyAlias")),
        "keyPassword" to (System.getenv("OCM_KEY_PASSWORD") ?: props.getProperty("keyPassword")),
    )
    if (values.values.all { !it.isNullOrBlank() }) values.mapValues { it.value!! } else null
}

// In CI a release build must never fall back to the public debug key: users could not update
// from such an APK to properly signed ones.
if (System.getenv("CI") != null && releaseSigning == null &&
    gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
) {
    error("Release signing is incomplete: set all OCM_KEYSTORE_* / OCM_KEY_* variables.")
}

android {
    namespace = "code.xyrus.ytpluckerrebuild"
    compileSdk = 37

    defaultConfig {
        applicationId = "code.xyrus.ytpluckerrebuild"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (releaseSigning != null) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getValue("storeFile"))
                storePassword = releaseSigning.getValue("storePassword")
                keyAlias = releaseSigning.getValue("keyAlias")
                keyPassword = releaseSigning.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            buildConfigField("boolean", "USE_FAKE_DATA", "false")
            resValue("string", "app_name", "Video Plucker Rebuild Dev")
        }
        release {
            signingConfig = signingConfigs.getByName(if (releaseSigning != null) "release" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("boolean", "USE_FAKE_DATA", "false")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            resValue("string", "app_name", "Video Plucker Rebuild")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    // Split by ABI so a device installs only its native slice. youtubedl-android
    // bundles a Python runtime + yt-dlp + ffmpeg per ABI, so a universal APK is large.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true // also emit a universal APK for convenience
        }
    }

    // Only the loader stubs (~1.4 MB total: libpython/ffmpeg/qjs/fprobe) ship as native
    // libs. They are exec'd ELF binaries that must land in nativeLibraryDir (SELinux
    // blocks exec from app data), so extractNativeLibs=true is required.
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Keep native libs uncompressed in the APK — with extractNativeLibs=true AGP
    // would otherwise deflate them. STORED also lets the linker map them directly.
    androidResources {
        noCompress.add("so")
    }
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":core:mvi"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:engine"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:pluck"))
    implementation(project(":feature:cookies"))
    implementation(project(":feature:history"))
    implementation(project(":feature:browser"))
    implementation(project(":feature:anime"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.compose.components.resources)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
