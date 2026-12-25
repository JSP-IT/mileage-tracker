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

    sourceSets {
        named("main") { assets.srcDir(rootProject.file("notices")) }
    }

    // The release workflow gives the key. Without one, the APK of a release build is not signed.
    signingConfigs {
        val keystore = providers.environmentVariable("MILEAGE_TRACKER_KEYSTORE").orNull
        if (!keystore.isNullOrBlank()) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("MILEAGE_TRACKER_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("MILEAGE_TRACKER_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("MILEAGE_TRACKER_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release { signingConfig = signingConfigs.findByName("release") }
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
