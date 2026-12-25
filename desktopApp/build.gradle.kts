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
sourceSets.main { resources.srcDir(files(versionFile).builtBy(writeVersion)) }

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
    }
}

extra["licencesOf"] = "runtimeClasspath"
apply(from = rootProject.file("gradle/licences.gradle.kts"))
