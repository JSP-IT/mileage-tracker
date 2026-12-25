import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.ktlint)
}

val withAndroid = !providers.gradleProperty("desktopOnly").isPresent
if (withAndroid) apply(plugin = "com.android.kotlin.multiplatform.library")

// The interface, the same for the desktop and Android.
kotlin {
    jvmToolchain(21)
    jvm("desktop")
    if (withAndroid) {
        targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
            namespace = "fi.jspit.mileagetracker.ui"
            compileSdk {
                version = release(37) { minorApiLevel = 2 }
            }
            minSdk = 26
            compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            api(libs.compose.foundation)
            api(libs.compose.material3)
            implementation(libs.compose.material.icons.core)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
