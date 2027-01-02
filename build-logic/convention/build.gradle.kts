// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

import java.time.Duration

plugins {
    `kotlin-dsl`
}

group = "dev.vlamikx.anikanso.buildlogic"

dependencies {
    implementation(appLibs.gradlePlugin.aboutLibraries)
    implementation(libs.apollo.ast)
    implementation(libs.gradlePlugin.android)
    implementation(libs.gradlePlugin.apollo)
    implementation(libs.gradlePlugin.baselineProfile)
    implementation(libs.gradlePlugin.compose)
    implementation(libs.gradlePlugin.composeCompiler)
    implementation(libs.gradlePlugin.cyclonedx)
    implementation(libs.gradlePlugin.kotlin)
    implementation(libs.gradlePlugin.kotlinSerialization)
    implementation(libs.gradlePlugin.ksp)
    implementation(libs.gradlePlugin.metro)
    implementation(libs.gradlePlugin.roborazzi)
    implementation(libs.gradlePlugin.room3)
    implementation(libs.gradlePlugin.dependencyAnalysis)
    implementation(libs.gradlePlugin.detekt)
    implementation(libs.gradlePlugin.kover)
    implementation(libs.gradlePlugin.moduleGraphAssert)
    implementation(libs.gradlePlugin.spotless)

    // The custom checks' tests: plain unit tests, and TestKit builds of a throwaway project for the tasks.
    testImplementation(kotlin("test-junit"))
    testImplementation(gradleTestKit())
}

tasks.test {
    useJUnit()
    // As TestJvmConventionPlugin does for every other module: this build can't apply its own plugins.
    val crashReports = providers.environmentVariable("ANIKANSO_CRASH_REPORTS")
        .orElse(layout.settingsDirectory.dir("../build/reports/crashes").asFile.path)
    jvmArgumentProviders += CrashReportArguments(crashReports)
    timeout = providers.environmentVariable("CI").filter(String::toBoolean).map { Duration.ofMinutes(10) }
    doFirst { File(crashReports.get()).mkdirs() }
    // The throwaway projects of the TestKit builds read the real catalog, as the root project does.
    val catalog = layout.settingsDirectory.file("../gradle/libs.versions.toml").asFile
    inputs.file(catalog).withPropertyName("versionCatalog").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("anikanso.versionCatalog", catalog.absolutePath)
    // The AniList clients' IDs, which AppLinksTest expects in the apps.
    val gradleProperties = layout.settingsDirectory.file("../gradle.properties").asFile
    inputs.file(gradleProperties).withPropertyName("gradleProperties").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("anikanso.gradleProperties", gradleProperties.absolutePath)
    // The scripts that the tests run, and the flow that android-smoke.sh reads the app's ID from.
    val repository = layout.settingsDirectory.dir("..")
    inputs.files(
        repository.dir("scripts/ci").asFileTree,
        repository.file("scripts/measure-startup.sh"),
        repository.file(".maestro/smoke.yaml"),
    )
        .withPropertyName("ciScripts").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("anikanso.ciScripts", repository.dir("scripts/ci").asFile.absolutePath)
}

/** Where a crashed test JVM writes its report. No input, so a checkout elsewhere can reuse the tests' result. */
class CrashReportArguments(@get:Internal val folder: Provider<String>) : CommandLineArgumentProvider {
    override fun asArguments() =
        listOf("-XX:ErrorFile=${folder.get()}/hs_err_build-logic.test_%p.log", "-XX:-CreateCoredumpOnCrash")
}

gradlePlugin {
    plugins {
        fun convention(id: String, implementation: String) = register(id) {
            this.id = id
            implementationClass = "dev.vlamikx.anikanso.buildlogic.$implementation"
        }

        convention("anikanso.kmp.library", "KmpLibraryConventionPlugin")
        convention("anikanso.kmp.compose", "KmpComposeConventionPlugin")
        convention("anikanso.android.hosttest", "AndroidHostTestConventionPlugin")
        convention("anikanso.screenshots", "ScreenshotTestConventionPlugin")
        convention("anikanso.metro", "MetroConventionPlugin")
        convention("anikanso.apollo", "ApolloConventionPlugin")
        convention("anikanso.apollo.animethemes", "ApolloAnimeThemesConventionPlugin")
        convention("anikanso.apollo.schema", "ApolloSchemaConventionPlugin")
        convention("anikanso.serialization", "SerializationConventionPlugin")
        convention("anikanso.room", "RoomConventionPlugin")
        convention("anikanso.feature.api", "FeatureApiConventionPlugin")
        convention("anikanso.feature.domain", "FeatureDomainConventionPlugin")
        convention("anikanso.feature.data", "FeatureDataConventionPlugin")
        convention("anikanso.feature.presentation", "FeaturePresentationConventionPlugin")
        convention("anikanso.feature.testing", "FeatureTestingConventionPlugin")
        convention("anikanso.android.application", "AndroidApplicationConventionPlugin")
        convention("anikanso.baselineprofile", "BaselineProfileConventionPlugin")
        convention("anikanso.desktop.application", "DesktopApplicationConventionPlugin")
        convention("anikanso.desktop.keyring", "DesktopKeyringConventionPlugin")
        convention("anikanso.bugreport.form", "BugReportFormConventionPlugin")
        convention("anikanso.licences", "LicencesConventionPlugin")
        convention("anikanso.quality", "QualityConventionPlugin")
        convention("anikanso.test.jvm", "TestJvmConventionPlugin")
        convention("anikanso.architecture.tests", "ArchitectureTestsConventionPlugin")
    }
}
