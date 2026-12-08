plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    android {
        namespace = "code.xyrus.ytpluckerrebuild.core.ui"
        compileSdk = 37
        minSdk = 26
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
        androidResources { enable = true }
        withHostTest {}
    }

    sourceSets {
        commonMain {
            kotlin.srcDir("src/main/kotlin")
            dependencies {
                api(project(":core:domain"))
                api(libs.compose.runtime)
                api(libs.compose.foundation)
                api(libs.compose.ui)
                api(libs.compose.material3)
                api(libs.compose.components.resources)
                implementation(libs.compose.material.icons.extended)
                implementation(libs.compose.ui.tooling.preview)
                implementation(libs.markdown.renderer)
                implementation(libs.markdown.renderer.m3)
                implementation(libs.markdown.renderer.code)
                implementation(libs.kotlinx.datetime)
                implementation(libs.highlights)
                implementation(libs.latex.renderer)
                implementation(libs.latex.fonts.katex)
                implementation(libs.coil.compose)
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.biometric)
            implementation(libs.coil.network.okhttp)
        }
        commonTest {
            kotlin.srcDir("src/test/kotlin")
            dependencies {
                implementation(libs.kotlin.test)
            }
        }
        getByName("androidHostTest") {
            dependencies {
                implementation(project(":core:testing"))
                implementation(libs.junit)
            }
        }
    }
}

compose.resources {
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = provider { layout.projectDirectory.dir("src/main/composeResources") },
    )
    packageOfResClass = "code.xyrus.ytpluckerrebuild.core.ui.resources"
    publicResClass = true
    generateResClass = always
}
