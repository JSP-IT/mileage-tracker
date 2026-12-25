plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "fi.jspit.mileagetracker.android"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "fi.jspit.mileagetracker"
        minSdk = 26
        targetSdk = 36
        versionName = version.toString()
        // 1.2.3 is 10203.
        versionCode = version.toString().split(".").fold(0) { code, part -> code * 100 + part.toInt() }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Not minified: the code of a release is the same that the tests run.
    testOptions {
        managedDevices {
            localDevices {
                create("phone") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                    testedAbi = "x86_64"
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // The list of libraries is only for Google Play.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        // Dependabot proposes new versions.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
        }
    }
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.android)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.compose.ui.test.junit4)
}

extra["licencesOf"] = "releaseRuntimeClasspath"
apply(from = rootProject.file("gradle/licences.gradle.kts"))
