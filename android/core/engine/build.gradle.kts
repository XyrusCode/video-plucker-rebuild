plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.yausername.youtubedl_android"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // Same dependency versions the upstream youtubedl-android 0.18.1 AAR shipped with.
    implementation("commons-io:commons-io:2.5")
    implementation("org.apache.commons:commons-compress:1.12")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.11.1")
    implementation("com.fasterxml.jackson.core:jackson-annotations:2.11.1")

    // PayloadExtractionTest unpacks the real shipped payload and checks its symlinks.
    // No Robolectric: android.system.Os is injected via ZipUtils' Symlink seam.
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test.junit)
}
