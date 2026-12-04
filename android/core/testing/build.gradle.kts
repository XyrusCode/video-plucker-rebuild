plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "code.xyrus.ytpluckerrebuild.core.testing"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
}
