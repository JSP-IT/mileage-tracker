import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.ktlint)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":ui"))
    // With the graphics library (Skiko) of the operating system that builds the application.
    @Suppress("DEPRECATION")
    implementation(compose.desktop.currentOs)
    implementation(libs.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.swing)

    testImplementation(kotlin("test"))
    testImplementation(libs.compose.ui.test)
}

// The version of the whole project is in gradle.properties.
val appVersion = version.toString()
val versionFile = layout.buildDirectory.dir("version")
val writeVersion =
    tasks.register<WriteProperties>("writeVersion") {
        destinationFile.set(versionFile.map { it.file("version.properties") })
        property("version", appVersion)
    }
sourceSets.main {
    resources.srcDir(files(versionFile).builtBy(writeVersion))
    resources.srcDir(rootProject.file("notices"))
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

/** Draws the README pictures from the real interface and invented journeys. */
tasks.register<JavaExec>("screenshots") {
    group = "documentation"
    description = "Draws the README pictures into docs/screenshots, and the Finnish ones into docs/screenshots/fi."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("fi.jspit.mileagetracker.desktop.ScreenshotsKt")
    args(
        rootProject.layout.projectDirectory
            .dir("docs/screenshots")
            .asFile.absolutePath,
    )
    systemProperty("java.awt.headless", "true")
}

compose.desktop {
    application {
        mainClass = "fi.jspit.mileagetracker.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "JSP-MileageTracker"
            packageVersion = appVersion
            description = "Mileage log"
            vendor = "JSP-IT Solutions"
            copyright = "Copyright (c) 2026 JSP-IT Solutions. MIT License."
            licenseFile.set(rootProject.file("LICENSE"))
            // The second one is for screen readers on Windows.
            modules("jdk.unsupported", "jdk.accessibility")

            windows { iconFile.set(rootProject.file("packaging/icon.ico")) }
            macOS {
                bundleID = "fi.jspit.mileagetracker"
                iconFile.set(rootProject.file("packaging/icon.icns"))
                // A macOS bundle cannot have a version that begins with 0, so 0.1.0 is 1.1.0 there. The application shows the real one.
                val (major, minor, patch) = appVersion.split(".").map(String::toInt)
                packageVersion = "${major + 1}.$minor.$patch"
            }
            linux {
                packageName = "mileage-tracker"
                menuGroup = "Office"
                iconFile.set(rootProject.file("packaging/icon.png"))
            }
        }
    }
}

extra["licencesOf"] = "runtimeClasspath"
apply(from = rootProject.file("gradle/licences.gradle.kts"))
